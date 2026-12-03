package comum;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class GerenciadorArquivo {
	// synchronized: um salvamento espera o outro terminar
	public static synchronized void salvarArquivo(String caminhoArquivoString, String texto, long atraso)
			throws IOException, InterruptedException {
		if (atraso > 0) {
			Thread.sleep(atraso);
		}
		Path caminhoArquivoPath = Paths.get(caminhoArquivoString);

		Files.writeString(caminhoArquivoPath, texto, StandardCharsets.UTF_8);
	}

	public static String lerArquivo(String caminhoArquivoString) throws IOException {
		Path caminhoArquivoPath = Paths.get(caminhoArquivoString);
		return Files.readString(caminhoArquivoPath, StandardCharsets.UTF_8);
	}
}
