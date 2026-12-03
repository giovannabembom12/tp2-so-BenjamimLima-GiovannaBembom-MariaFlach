package paralelo;

import java.io.IOException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

import comum.Documento;
import comum.GerenciadorArquivo;
import comum.Log;

// Salva periodicamente em segundo plano
public class AutoSalvamento extends Thread {
	private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

	private final Documento documento;
	private final String arquivo;
	private final long intervaloMs;
	private final long atrasoSalvamentoMs;
	private final Consumer<String> aoMudarEstado; // atualiza o painel

	// volatile: escrita por outra thread
	private volatile boolean rodando = true;

	private long ultimaVersaoSalva = 0; // só esta thread usa

	public AutoSalvamento(Documento documento, String arquivo, long intervaloMs, long atrasoSalvamentoMs,
			Consumer<String> aoMudarEstado) {
		super("AutoSalvamento");
		this.documento = documento;
		this.arquivo = arquivo;
		this.intervaloMs = intervaloMs;
		this.atrasoSalvamentoMs = atrasoSalvamentoMs;
		this.aoMudarEstado = aoMudarEstado;
	}

	@Override
	public void run() {
		Log.registrar("iniciada (verifica a cada " + intervaloMs / 1000 + "s)");
		while (rodando) {
			try {
				estado("dormindo");
				Thread.sleep(intervaloMs);

				// Versão antes do texto: no pior caso, salva de novo
				long versaoAtual = documento.getVersao();
				if (versaoAtual == ultimaVersaoSalva) {
					Log.registrar("sem alterações, nada a salvar");
					continue;
				}
				String texto = documento.getTexto();
				estado("salvando versão " + versaoAtual + "...");
				Log.registrar("salvando versão " + versaoAtual + "...");
				GerenciadorArquivo.salvarArquivo(arquivo, texto, atrasoSalvamentoMs);
				ultimaVersaoSalva = versaoAtual;
				Log.registrar("versão " + versaoAtual + " salva em " + arquivo);
				estado("versão " + versaoAtual + " salva às " + LocalTime.now().format(HORA));
				Thread.sleep(800); // tempo para ver o estado no painel
			} catch (InterruptedException e) {
				break; // parar() interrompe o sleep
			} catch (IOException e) {
				Log.registrar("erro ao salvar: " + e.getMessage());
			}
		}
		estado("encerrada");
		Log.registrar("encerrada");
	}

	public void parar() {
		rodando = false;
		interrupt();
	}

	private void estado(String texto) {
		if (aoMudarEstado != null) {
			aoMudarEstado.accept(texto);
		}
	}
}
