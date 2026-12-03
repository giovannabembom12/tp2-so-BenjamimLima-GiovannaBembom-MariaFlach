package comum;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

// Correção usada pelas duas versões
public class Corretor {
	// Verifica as linhas [inicio, fim) e devolve os erros
	public static List<ErroOrtografico> corrigirTrecho(List<String> linhas, int inicio, int fim,
			Dicionario dicionario, long atrasoPorLinhaMs, IntConsumer aoConcluirLinha)
			throws InterruptedException {
		List<ErroOrtografico> erros = new ArrayList<>(); // lista local
		int feitas = 0;

		for (int i = inicio; i < fim; i++) {
			if (atrasoPorLinhaMs > 0) {
				Thread.sleep(atrasoPorLinhaMs);
			}
			int errosAntes = erros.size();
			for (String palavra : linhas.get(i).split("\\s+")) {
				if (!palavra.isEmpty() && !dicionario.estaCorreta(palavra)) {
					erros.add(new ErroOrtografico(i + 1, palavra));
				}
			}
			feitas++;

			int novos = erros.size() - errosAntes;
			Log.registrar("linha " + (i + 1) + " verificada" + (novos > 0 ? " -> " + novos + " erro(s)" : ""));
			if (aoConcluirLinha != null) {
				aoConcluirLinha.accept(feitas);
			}
		}
		return erros;
	}
}
