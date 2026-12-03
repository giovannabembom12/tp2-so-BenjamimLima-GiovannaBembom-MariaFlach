package paralelo;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import comum.Corretor;
import comum.Dicionario;
import comum.ErroOrtografico;
import comum.Log;

// Uma das N threads de correção; cada uma tem sua lista de erros
public class ThreadCorretora extends Thread {
	private final List<String> linhas; // cópia, só leitura
	private final int inicio;
	private final int fim;
	private final Dicionario dicionario; // só leitura: pode ser compartilhado
	private final long atrasoPorLinhaMs;
	private final IntConsumer aoProgredir;
	private List<ErroOrtografico> erros = new ArrayList<>();

	public ThreadCorretora(String nome, List<String> linhas, int inicio, int fim, Dicionario dicionario,
			long atrasoPorLinhaMs, IntConsumer aoProgredir) {
		super(nome);
		this.linhas = linhas;
		this.inicio = inicio;
		this.fim = fim;
		this.dicionario = dicionario;
		this.atrasoPorLinhaMs = atrasoPorLinhaMs;
		this.aoProgredir = aoProgredir;
	}

	@Override
	public void run() {
		Log.registrar("iniciando: linhas " + (inicio + 1) + " a " + fim);
		try {
			erros = Corretor.corrigirTrecho(linhas, inicio, fim, dicionario, atrasoPorLinhaMs, aoProgredir);
		} catch (InterruptedException e) {
			Log.registrar("interrompida");
			return;
		}
		Log.registrar("terminou: " + erros.size() + " erro(s)");
	}

	public List<ErroOrtografico> getErros() {
		return erros;
	}
}
