# Questão 3 – Editor de Texto com e sem Threads

Trabalho Prático 2 de Sistemas Operacionais (UFAM – 2026/2).
Responsável pela questão 3: Benjamim Lima.

Um editor de texto com **correção ortográfica**, **salvamento manual** e **salvamento automático**, implementado em duas versões com a mesma interface:

- **Com threads** (`paralelo.EditorParalelo`): a interface nunca congela. A correção é dividida entre N threads, e o salvamento e a correção automáticos acontecem em segundo plano.
- **Sem threads** (`sequencial.EditorSequencial`): todo o trabalho é feito pela thread da interface, que congela durante a correção e o salvamento.

## Estrutura

```
Questao3_EditorTexto/
├── src/
│   ├── comum/          código usado pelas duas versões
│   │   ├── Corretor.java            lógica da correção ortográfica
│   │   ├── Dicionario.java          carrega o dicionário e verifica palavras
│   │   ├── Documento.java           texto compartilhado entre as threads
│   │   ├── ErroOrtografico.java
│   │   ├── GerenciadorArquivo.java  leitura e gravação de arquivos
│   │   ├── JanelaEditorBase.java    janela comum às duas versões
│   │   └── Log.java                 log com hora e nome da thread
│   ├── paralelo/       versão COM threads
│   │   ├── EditorParalelo.java      (main)
│   │   ├── AutoSalvamento.java
│   │   └── ThreadCorretora.java
│   └── sequencial/     versão SEM threads
│       └── EditorSequencial.java    (main)
├── dicionario.txt      416.778 palavras do português
├── texto_curto.txt     20 linhas, 21 erros (demonstração)
└── texto_teste.txt     100 linhas, 79 erros (medições)
```

## Como executar

Requisito: **Java 11 ou superior**.

Os programas procuram o `dicionario.txt` na pasta de onde são executados, por isso os comandos abaixo devem ser rodados **de dentro da pasta `Questao3_EditorTexto`**.

### Pelo terminal

Compilar:

```bash
javac -encoding UTF-8 -d bin src/comum/*.java src/paralelo/*.java src/sequencial/*.java
```

Executar a versão com threads:

```bash
java -cp bin paralelo.EditorParalelo
```

Executar a versão sem threads:

```bash
java -cp bin sequencial.EditorSequencial
```

### Pelo Eclipse

1. Crie um projeto Java apontando para a pasta `Questao3_EditorTexto` (*File → New → Java Project*, desmarcando *Use default location*).
2. Abra `paralelo/EditorParalelo.java` ou `sequencial/EditorSequencial.java` e use *Run As → Java Application*.

## Como usar

Ao iniciar, o programa pede:

- **Quantidade de threads da correção** (apenas na versão com threads);
- **Intervalo do salvamento automático**, em segundos.

Na janela:

| Elemento | Função |
|---|---|
| **Abrir** | Carrega um arquivo de texto (por exemplo, `texto_curto.txt`). A correção começa automaticamente. |
| **Salvar** | Salva o documento em `documento_paralelo.txt` ou `documento_sequencial.txt`. |
| **Corrigir ortografia** | Força uma correção na hora. |
| **Painel "Threads"** | Mostra o estado de cada thread e uma barra de progresso por thread de correção. |
| **Log das threads** | Registra cada ação com o horário e o nome da thread. As mensagens também saem no console. |

As palavras não encontradas no dicionário ficam destacadas em vermelho.

**Sugestão de demonstração:** abra o `texto_curto.txt` nas duas versões e tente digitar durante a correção. Na versão com threads, o texto entra normalmente; na versão sem threads, a janela congela até a correção terminar.

## Threads da versão paralela

| Thread | Função |
|---|---|
| `AWT-EventQueue-0` | Thread da interface (Swing). Nunca faz trabalho demorado. |
| `AutoSalvamento` | Salva periodicamente, se o texto mudou. |
| `CorrecaoAutomatica` | Dispara a correção 1,5 s depois que o usuário para de digitar. |
| `Coordenador-Correcao` | Divide o documento entre as corretoras e junta os erros (`join`). |
| `Corretora-1` … `Corretora-N` | Cada uma corrige uma fatia das linhas. |
| `Salvamento-Manual` | Grava o arquivo sem travar a interface. |

## Parâmetros da simulação

Os custos das operações são simulados com `Thread.sleep()` e podem ser alterados no início de `EditorParalelo.java` e de `EditorSequencial.java` (mantenha os mesmos valores nas duas versões):

| Constante | Valor | Significado |
|---|---|---|
| `ATRASO_POR_LINHA_MS` | 200 ms | Custo da correção de cada linha |
| `ATRASO_SALVAMENTO_MS` | 2000 ms | Custo de gravar o arquivo |
| `PAUSA_PARA_CORRIGIR_MS` | 1500 ms | Pausa na digitação que dispara a correção automática (versão paralela) |
| `INTERVALO_CORRECAO_AUTOMATICA_MS` | 5000 ms | Intervalo mínimo entre correções automáticas (versão sequencial) |

## Resultados

Correção do `texto_teste.txt` na máquina C2 (Intel Core i7-9750H, 6 núcleos / 12 threads):

| Versão | Threads | Tempo médio | Speedup |
|---|---|---|---|
| Sequencial | — | 20,24 s | 1,00 |
| Paralela | 4 | 5,22 s | 3,88 |
| Paralela | 8 | 2,61 s | 7,75 |
| Paralela | 16 | 1,41 s | 14,36 |

A tabela completa e a análise estão no relatório do trabalho.

## Fontes

- Parte do código foi desenvolvida com auxílio de IA (Claude, da Anthropic).
- O dicionário foi gerado a partir da lista de palavras em português do pacote [`pyspellchecker`](https://pypi.org/project/pyspellchecker/).
