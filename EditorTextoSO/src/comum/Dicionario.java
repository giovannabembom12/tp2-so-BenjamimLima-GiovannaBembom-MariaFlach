package comum;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

public class Dicionario {
	HashSet<String> validaPalavras;
	ArrayList<String> palavrasIndexadas;
	
	public Dicionario(String caminhoArquivoString) throws IOException{
		validaPalavras = new HashSet<>();
		palavrasIndexadas = new ArrayList<>();
		Path caminhoArquivoPath = Paths.get(caminhoArquivoString);
		List<String> linhas = Files.readAllLines(caminhoArquivoPath, StandardCharsets.UTF_8);
		for(String linha : linhas) {
			linha = linha.trim();
			if(linha.isEmpty()) {
				continue;
			}
			if(validaPalavras.add(linha)) {
				palavrasIndexadas.add(linha);
			}
		}
	}
	
	public boolean estaCorreta(String palavra) {
		if(palavra == null) {
			return true;
		}
		String palavraLimpa = palavra.replaceAll("^[^\\p{L}0-9]+|[^\\p{L}0-9]+$", "");
		if(palavraLimpa.isEmpty() || palavraLimpa.matches("\\d+")) { // detecta se a palavra está vazia ou se tem apenas números
			return true;
		}
		if(validaPalavras.contains(palavraLimpa)) {
			return true;
		}
		
		if(Character.isUpperCase(palavraLimpa.charAt(0)) && palavraLimpa.substring(1).equals(palavraLimpa.substring(1).toLowerCase())) {
			String versaoMinuscula = palavraLimpa.toLowerCase();
			return validaPalavras.contains(versaoMinuscula);
		}
		
		return false;
		
	}
	
	public int getTamanho() {
		return validaPalavras.size();
	}
	
}
