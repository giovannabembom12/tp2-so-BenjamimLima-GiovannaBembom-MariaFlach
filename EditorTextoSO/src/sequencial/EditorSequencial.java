package sequencial;

import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JProgressBar;
import javax.swing.SwingUtilities;

import comum.Corretor;
import comum.Dicionario;
import comum.ErroOrtografico;
import comum.GerenciadorArquivo;
import comum.JanelaEditorBase;
import comum.Log;

// Editor de texto SEM threads: tudo roda na EDT
public class EditorSequencial extends JanelaEditorBase {
	// Mesmos tempos da versão paralela
	private static final long ATRASO_POR_LINHA_MS = 200;
	private static final long ATRASO_SALVAMENTO_MS = 2000;

	private static final String ARQUIVO_SAIDA = "documento_sequencial.txt";
	private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

	// Intervalo mínimo entre correções automáticas
	private static final long INTERVALO_CORRECAO_AUTOMATICA_MS = 5000;

	private final long intervaloAutoSalvamentoMs;
	private long ultimoAutoSalvamento = System.currentTimeMillis();
	private long ultimaVersaoSalva = 0;
	private long ultimaCorrecaoAutomatica = System.currentTimeMillis();
	private long ultimaVersaoCorrigida = 0;

	private final JLabel estadoAutoSalvamento;
	private final JLabel estadoTarefa;

	public EditorSequencial(Dicionario dicionario, long intervaloSeg) {
		super("Editor de Texto - SEM threads", dicionario);
		this.intervaloAutoSalvamentoMs = intervaloSeg * 1000;

		adicionarEstado("Thread única: " + Thread.currentThread().getName() + " faz tudo");
		estadoAutoSalvamento = adicionarEstado("Autosalvamento: verificado a cada edição");
		adicionarEstado("Correção automática: no máx. a cada " + INTERVALO_CORRECAO_AUTOMATICA_MS / 1000
				+ "s, disparada por tecla");
		estadoTarefa = adicionarEstado("Tarefa atual: nenhuma");
	}

	// Só verifica quando o usuário digita (não há outra thread)
	@Override
	protected void aoEditar() {
		long agora = System.currentTimeMillis();
		if (agora - ultimoAutoSalvamento >= intervaloAutoSalvamentoMs) {
			ultimoAutoSalvamento = agora;
			if (documento.getVersao() != ultimaVersaoSalva) {
				salvarTravando("autosalvamento");
			}
		}
		agora = System.currentTimeMillis();
		if (agora - ultimaCorrecaoAutomatica >= INTERVALO_CORRECAO_AUTOMATICA_MS
				&& documento.getVersao() != ultimaVersaoCorrigida) {
			ultimaCorrecaoAutomatica = agora;
			Log.registrar("correção automática disparada por uma tecla (no meio da digitação)");
			corrigir();
			ultimaCorrecaoAutomatica = System.currentTimeMillis();
		}
	}

	@Override
	protected void salvar() {
		salvarTravando("salvamento manual");
	}

	private void salvarTravando(String motivo) {
		try {
			long versao = documento.getVersao();
			estadoTarefa.setText("Tarefa atual: " + motivo);
			Log.registrar(motivo + ": salvando versão " + versao + "... (a janela vai congelar)");
			GerenciadorArquivo.salvarArquivo(ARQUIVO_SAIDA, documento.getTexto(), ATRASO_SALVAMENTO_MS);
			ultimaVersaoSalva = versao;
			Log.registrar("versão " + versao + " salva em " + ARQUIVO_SAIDA);
			estadoAutoSalvamento.setText("Último salvamento: versão " + versao + " às " + LocalTime.now().format(HORA));
		} catch (IOException | InterruptedException e) {
			Log.registrar("erro ao salvar: " + e.getMessage());
		} finally {
			estadoTarefa.setText("Tarefa atual: nenhuma");
		}
	}

	// Ao abrir um arquivo, corrige na hora
	@Override
	protected void aoAbrirArquivo() {
		Log.registrar("arquivo aberto: correção automática disparada");
		corrigir();
		ultimaCorrecaoAutomatica = System.currentTimeMillis();
	}

	@Override
	protected void corrigir() {
		ultimaVersaoCorrigida = documento.getVersao();
		List<String> linhas = documento.copiaDasLinhas();
		String nomeThread = Thread.currentThread().getName();
		JProgressBar[] barras = prepararBarras(new String[] { nomeThread + " (única)" },
				new int[] { linhas.size() });

		estadoTarefa.setText("Tarefa atual: correção");
		Log.registrar("corrigindo " + linhas.size() + " linhas sozinha... (a janela vai congelar)");
		try {
			long inicioTempo = System.nanoTime();

			List<ErroOrtografico> erros = Corretor.corrigirTrecho(linhas, 0, linhas.size(), dicionario,
					ATRASO_POR_LINHA_MS, feitas -> barras[0].setValue(feitas));

			double tempoMs = (System.nanoTime() - inicioTempo) / 1_000_000.0;

			Log.registrar(String.format("correção concluída em %.1f ms (sequencial): %d erro(s)", tempoMs,
					erros.size()));
			for (ErroOrtografico erro : erros) {
				Log.registrar("   " + erro);
			}
			destacarErros(erros);
		} catch (InterruptedException e) {
			Log.registrar("correção interrompida");
		} finally {
			estadoTarefa.setText("Tarefa atual: nenhuma");
		}
	}

	@Override
	protected void aoFechar() {
		Log.registrar("encerrando: salvamento final");
		try {
			GerenciadorArquivo.salvarArquivo(ARQUIVO_SAIDA, documento.getTexto(), 0);
		} catch (IOException | InterruptedException e) {
			Log.registrar("erro no salvamento final: " + e.getMessage());
		}
		System.exit(0);
	}

	public static void main(String[] args) throws IOException {
		Dicionario dicionario = new Dicionario("dicionario.txt");

		String entradaIntervalo = JOptionPane.showInputDialog(null, "Intervalo do autosalvamento (segundos):", "5");
		if (entradaIntervalo == null) {
			return;
		}
		long intervalo;
		try {
			intervalo = Math.max(1, Long.parseLong(entradaIntervalo.trim()));
		} catch (NumberFormatException e) {
			JOptionPane.showMessageDialog(null, "Valor inválido.");
			return;
		}

		SwingUtilities.invokeLater(() -> new EditorSequencial(dicionario, intervalo).setVisible(true));
	}
}
