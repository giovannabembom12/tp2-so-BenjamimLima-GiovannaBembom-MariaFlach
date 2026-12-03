package comum;

/** Uma palavra não encontrada no dicionário. */
public class ErroOrtografico {

	private final int linha; // começa em 1
	private final String palavra;

	public ErroOrtografico(int linha, String palavra) {
		this.linha = linha;
		this.palavra = palavra;
	}

	public int getLinha() {
		return linha;
	}

	public String getPalavra() {
		return palavra;
	}

	@Override
	public String toString() {
		return "linha " + linha + ": \"" + palavra + "\"";
	}
}
