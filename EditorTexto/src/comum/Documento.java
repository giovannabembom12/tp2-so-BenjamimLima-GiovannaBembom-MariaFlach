package comum;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// Texto compartilhado entre as threads; métodos synchronized
public class Documento {
	private final List<String> linhas = new ArrayList<>();

	// Aumenta a cada alteração
	private long versao = 0;

	public synchronized void setTexto(String texto) {
		linhas.clear();
		linhas.addAll(Arrays.asList(texto.split("\n", -1)));
		versao++;
	}

	// Cópia independente do documento
	public synchronized List<String> copiaDasLinhas() {
		return new ArrayList<>(linhas);
	}

	public synchronized String getTexto() {
		return String.join("\n", linhas);
	}

	public synchronized long getVersao() {
		return versao;
	}

	public synchronized int getQuantidadeLinhas() {
		return linhas.size();
	}
}
