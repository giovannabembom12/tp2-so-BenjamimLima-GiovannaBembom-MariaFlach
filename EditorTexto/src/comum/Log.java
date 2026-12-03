package comum;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

// Imprime cada mensagem com a hora e o nome da thread
public class Log {
	private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

	// volatile: definido pela janela e lido por qualquer thread
	private static volatile Consumer<String> destino = null;

	public static void setDestino(Consumer<String> novoDestino) {
		destino = novoDestino;
	}

	public static void registrar(String mensagem) {
		String linha = "[" + LocalTime.now().format(FORMATO) + "] [" + Thread.currentThread().getName() + "] "
				+ mensagem;
		System.out.println(linha);
		Consumer<String> d = destino;
		if (d != null) {
			d.accept(linha);
		}
	}
}
