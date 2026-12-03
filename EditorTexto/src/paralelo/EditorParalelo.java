package paralelo;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;

import comum.Dicionario;
import comum.ErroOrtografico;
import comum.GerenciadorArquivo;
import comum.JanelaEditorBase;
import comum.Log;

// Editor de texto COM threads
public class EditorParalelo extends JanelaEditorBase {
	// Tempos simulados (iguais aos da versão sequencial)
	private static final long ATRASO_POR_LINHA_MS = 200; // custo da correção por linha
	private static final long ATRASO_SALVAMENTO_MS = 2000; // custo de gravar o arquivo

	// Pausa na digitação que dispara a correção
	private static final long PAUSA_PARA_CORRIGIR_MS = 1500;

	private static final String ARQUIVO_SAIDA = "documento_paralelo.txt";

	private final int numThreads;
	private final AutoSalvamento autoSalvamento;
	private final Thread correcaoAutomatica;
	private volatile boolean rodando = true;

	// Impede duas correções ao mesmo tempo
	private final AtomicBoolean correcaoEmAndamento = new AtomicBoolean(false);

	// volatile: escritos pela EDT, lidos pela CorrecaoAutomatica
	private volatile long ultimaEdicao = System.currentTimeMillis();
	private volatile long ultimaVersaoCorrigida = 0;

	private final JLabel estadoAutoSalvamento;
	private final JLabel estadoSalvamento;
	private final JLabel estadoCorrecaoAutomatica;
	private final JLabel estadoCorrecao;

	public EditorParalelo(Dicionario dicionario, int numThreads, long intervaloSeg) {
		super("Editor de Texto - COM threads (" + numThreads + " threads de correção)", dicionario);
		this.numThreads = numThreads;

		adicionarEstado("Interface: " + Thread.currentThread().getName() + " (sempre livre)");
		estadoAutoSalvamento = adicionarEstado("AutoSalvamento: iniciando");
		estadoSalvamento = adicionarEstado("Salvamento-Manual: parado");
		estadoCorrecaoAutomatica = adicionarEstado("CorrecaoAutomatica: iniciando");
		estadoCorrecao = adicionarEstado("Coordenador-Correcao: parado");

		autoSalvamento = new AutoSalvamento(documento, ARQUIVO_SAIDA, intervaloSeg * 1000, ATRASO_SALVAMENTO_MS,
				estado -> definirEstado(estadoAutoSalvamento, "AutoSalvamento: " + estado));
		autoSalvamento.start();

		correcaoAutomatica = new Thread(this::vigiarDigitacao, "CorrecaoAutomatica");
		correcaoAutomatica.start();
	}

	@Override
	protected void aoEditar() {
		ultimaEdicao = System.currentTimeMillis();
	}

	// Corrige quando o usuário para de digitar
	private void vigiarDigitacao() {
		Log.registrar("iniciada: corrige " + PAUSA_PARA_CORRIGIR_MS + " ms depois que o usuário para de digitar");
		while (rodando) {
			try {
				Thread.sleep(300);
			} catch (InterruptedException e) {
				break;
			}
			boolean textoMudou = documento.getVersao() != ultimaVersaoCorrigida;
			long parado = System.currentTimeMillis() - ultimaEdicao;

			if (correcaoEmAndamento.get()) {
				definirEstado(estadoCorrecaoAutomatica, "CorrecaoAutomatica: esperando a correção atual");
			} else if (!textoMudou) {
				definirEstado(estadoCorrecaoAutomatica, "CorrecaoAutomatica: texto já corrigido");
			} else if (parado < PAUSA_PARA_CORRIGIR_MS) {
				definirEstado(estadoCorrecaoAutomatica, "CorrecaoAutomatica: usuário digitando...");
			} else {
				Log.registrar("usuário parou de digitar há " + parado + " ms: disparando correção");
				definirEstado(estadoCorrecaoAutomatica, "CorrecaoAutomatica: disparou correção");
				SwingUtilities.invokeLater(() -> iniciarCorrecao(true));
				try {
					Thread.sleep(500); // espera a EDT iniciar a correção
				} catch (InterruptedException e) {
					break;
				}
			}
		}
		Log.registrar("encerrada");
	}

	// Quem altera o rótulo é a EDT
	private void definirEstado(JLabel rotulo, String texto) {
		SwingUtilities.invokeLater(() -> rotulo.setText(texto));
	}

	// Botão "Corrigir ortografia"
	@Override
	protected void corrigir() {
		iniciarCorrecao(false);
	}

	// Na EDT; chamado pelo botão ou pela CorrecaoAutomatica
	private void iniciarCorrecao(boolean automatica) {
		if (!correcaoEmAndamento.compareAndSet(false, true)) {
			if (!automatica) {
				Log.registrar("já existe uma correção em andamento");
			}
			return;
		}

		// Copia o documento e divide em fatias (como na questão 1)
		ultimaVersaoCorrigida = documento.getVersao();
		List<String> linhas = documento.copiaDasLinhas();
		int n = linhas.size();
		int threadsEfetivas = Math.min(numThreads, n);
		int tamanhoBase = n / threadsEfetivas;
		int resto = n % threadsEfetivas;

		int[] inicios = new int[threadsEfetivas];
		int[] fins = new int[threadsEfetivas];
		String[] nomes = new String[threadsEfetivas];
		int[] tamanhos = new int[threadsEfetivas];
		int atual = 0;
		for (int t = 0; t < threadsEfetivas; t++) {
			inicios[t] = atual;
			fins[t] = atual + tamanhoBase + (t < resto ? 1 : 0);
			tamanhos[t] = fins[t] - inicios[t];
			nomes[t] = "Corretora-" + (t + 1);
			atual = fins[t];
		}
		JProgressBar[] barras = prepararBarras(nomes, tamanhos);

		new Thread(() -> executarCorrecao(linhas, inicios, fins, nomes, barras), "Coordenador-Correcao").start();
		Log.registrar("correção " + (automatica ? "automática" : "manual")
				+ " disparada em segundo plano. A interface continua livre: pode digitar!");
	}

	// Roda na thread Coordenador-Correcao
	private void executarCorrecao(List<String> linhas, int[] inicios, int[] fins, String[] nomes,
			JProgressBar[] barras) {
		int quantidade = nomes.length;
		try {
			definirEstado(estadoCorrecao, "Coordenador-Correcao: aguardando " + quantidade + " threads");
			Log.registrar("dividindo " + linhas.size() + " linhas entre " + quantidade + " threads");

			long inicioTempo = System.nanoTime();

			ThreadCorretora[] threads = new ThreadCorretora[quantidade];
			for (int t = 0; t < quantidade; t++) {
				JProgressBar barra = barras[t];
				threads[t] = new ThreadCorretora(nomes[t], linhas, inicios[t], fins[t], dicionario,
						ATRASO_POR_LINHA_MS, feitas -> SwingUtilities.invokeLater(() -> barra.setValue(feitas)));
				threads[t].start();
			}

			List<ErroOrtografico> todosErros = new ArrayList<>();
			for (ThreadCorretora t : threads) {
				t.join();
				todosErros.addAll(t.getErros());
			}

			double tempoMs = (System.nanoTime() - inicioTempo) / 1_000_000.0;

			Log.registrar(String.format("correção concluída em %.1f ms com %d threads: %d erro(s)", tempoMs,
					quantidade, todosErros.size()));
			for (ErroOrtografico erro : todosErros) {
				Log.registrar("   " + erro);
			}
			SwingUtilities.invokeLater(() -> destacarErros(todosErros));
			definirEstado(estadoCorrecao, String.format("Coordenador-Correcao: última em %.0f ms", tempoMs));
		} catch (InterruptedException e) {
			Log.registrar("interrompida");
			definirEstado(estadoCorrecao, "Coordenador-Correcao: interrompida");
		} finally {
			correcaoEmAndamento.set(false);
		}
	}

	@Override
	protected void salvar() {
		new Thread(() -> {
			try {
				definirEstado(estadoSalvamento, "Salvamento-Manual: salvando...");
				String texto = documento.getTexto(); 
				Log.registrar("salvando...");
				GerenciadorArquivo.salvarArquivo(ARQUIVO_SAIDA, texto, ATRASO_SALVAMENTO_MS);
				Log.registrar("salvo em " + ARQUIVO_SAIDA);
				definirEstado(estadoSalvamento, "Salvamento-Manual: concluído");
			} catch (IOException | InterruptedException e) {
				Log.registrar("erro ao salvar: " + e.getMessage());
			}
		}, "Salvamento-Manual").start();
		Log.registrar("salvamento disparado em segundo plano");
	}

	@Override
	protected void aoFechar() {
		Log.registrar("encerrando: parando as threads e fazendo o salvamento final");
		rodando = false;
		correcaoAutomatica.interrupt();
		autoSalvamento.parar();
		try {
			autoSalvamento.join();
			GerenciadorArquivo.salvarArquivo(ARQUIVO_SAIDA, documento.getTexto(), 0);
		} catch (IOException | InterruptedException e) {
			Log.registrar("erro no salvamento final: " + e.getMessage());
		}
		System.exit(0); // encerra correções em andamento
	}

	public static void main(String[] args) throws IOException {
		Dicionario dicionario = new Dicionario("dicionario.txt");

		String entradaThreads = JOptionPane.showInputDialog(null, "Quantidade de threads para a correção:", "4");
		if (entradaThreads == null) {
			return;
		}
		String entradaIntervalo = JOptionPane.showInputDialog(null, "Intervalo do autosalvamento (segundos):", "5");
		if (entradaIntervalo == null) {
			return;
		}

		int numThreads;
		long intervalo;
		try {
			numThreads = Math.max(1, Integer.parseInt(entradaThreads.trim()));
			intervalo = Math.max(1, Long.parseLong(entradaIntervalo.trim()));
		} catch (NumberFormatException e) {
			JOptionPane.showMessageDialog(null, "Valor inválido.");
			return;
		}

		// Cria a janela na EDT
		SwingUtilities.invokeLater(() -> new EditorParalelo(dicionario, numThreads, intervalo).setVisible(true));
	}
}
