import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import java.util.Scanner;

public class MultiplicacaoMatrizes {

    private static final int LIMITE_EXIBICAO_PADRAO = 10;

    private static final int REPETICOES = 5;

    public static double mediana(double[] tempos) {
        double[] t = tempos.clone();
        Arrays.sort(t);
        int n = t.length;
        return (n % 2 == 1) ? t[n/2] : (t[n/2 - 1] + t[n/2]) / 2.0;
    }

    static class ThreadMultMatriz extends Thread {
        private final double[][] matrizA;
        private final double[][] matrizB;
        private final double[][] matrizC;
        private final int linhaInicio;
        private final int linhaFim;

        public ThreadMultMatriz(double[][] matrizA, double[][] matrizB, double[][] matrizC, int linhaInicio, int linhaFim) {
            this.matrizA = matrizA;
            this.matrizB = matrizB;
            this.matrizC = matrizC;
            this.linhaInicio = linhaInicio;
            this.linhaFim = linhaFim;
        }

        @Override
        public void run() {
            // cada thread escreve só nas suas linhas de C, então não precisa de sincronização
            multiplicarLinhas(matrizA, matrizB, matrizC, linhaInicio, linhaFim);
        }
    }

    private static void multiplicarLinhas(double[][] a, double[][] b, double[][] c, int linhaInicio, int linhaFim) {
        int m = b.length;      // colunas de A = linhas de B
        int p = b[0].length;   // colunas de B
        for (int i = linhaInicio; i < linhaFim; i++) {
            double[] linhaC = c[i];
            double[] linhaA = a[i];
            for (int k = 0; k < m; k++) {
                double aik = linhaA[k];
                double[] linhaB = b[k];
                for (int j = 0; j < p; j++) {
                    linhaC[j] += aik * linhaB[j];
                }
            }
        }
    }

    public static double[][] multiplicacaoSequencial(double[][] a, double[][] b) {
        double[][] c = new double[a.length][b[0].length];
        multiplicarLinhas(a, b, c, 0, a.length);
        return c;
    }

    public static double[][] multiplicacaoParalela(double[][] a, double[][] b, int numThreads) {
        int n = a.length;
        double[][] c = new double[n][b[0].length];

        int threadsEfetivas = Math.min(numThreads, n);
        ThreadMultMatriz[] threads = new ThreadMultMatriz[threadsEfetivas];

        int tamanhoBase = n/threadsEfetivas;
        int resto = n%threadsEfetivas;
        int linhaAtual = 0;

        for (int t = 0; t < threadsEfetivas; t++) {
            // distribui as linhas restantes entre as primeiras threads
            int qtdLinhas = tamanhoBase + (t < resto ? 1 : 0);
            int inicio = linhaAtual;
            int fim = inicio + qtdLinhas;
            linhaAtual = fim;

            threads[t] = new ThreadMultMatriz(a, b, c, inicio, fim);
            threads[t].start();
        }

        for (int t = 0; t < threadsEfetivas; t++) {
            try {
                threads[t].join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Thread interrompida durante o cálculo.", e);
            }
        }

        return c;
    }

    public static double[][] gerarMatriz(int linhas, int colunas, long seed) {
        Random random = new Random(seed);
        double[][] matriz = new double[linhas][colunas];
        for (int i = 0; i < linhas; i++) {
            for (int j = 0; j < colunas; j++) {
                // valores pequenos evitam estouro (overflow) em matrizes grandes
                matriz[i][j] = 1.0 + random.nextInt(10);
            }
        }
        return matriz;
    }

    public static double maiorDiferenca(double[][] x, double[][] y) {
        double maior = 0.0;
        for (int i = 0; i < x.length; i++) {
            for (int j = 0; j < x[0].length; j++) {
                maior = Math.max(maior, Math.abs(x[i][j] - y[i][j]));
            }
        }
        return maior;
    }

    public static void mostrarMatriz(String nome, double[][] m, boolean mostrarTudo) {
        int linhas = m.length;
        int colunas = m[0].length;
        int limL = mostrarTudo ? linhas : Math.min(linhas, LIMITE_EXIBICAO_PADRAO);
        int limC = mostrarTudo ? colunas : Math.min(colunas, LIMITE_EXIBICAO_PADRAO);

        if (limL < linhas || limC < colunas) {
            System.out.println("Matriz " + nome + " (" + linhas + "x" + colunas + ", mostrando " + limL + "x" + limC + "):");
        } else {
            System.out.println("Matriz " + nome + " (" + linhas + "x" + colunas + "):");
        }

        for (int i = 0; i < limL; i++) {
            StringBuilder sb = new StringBuilder("  [");
            for (int j = 0; j < limC; j++) {
                sb.append(String.format("%8.1f", m[i][j]));
            }
            if (limC < colunas) sb.append("  ...");
            sb.append(" ]");
            System.out.println(sb);
        }
        if (limL < linhas) System.out.println("  ...");
    }

    public static void mostrarMatrizes(double[][] a, double[][] b, boolean mostrarTudo) {
        System.out.println("\nMatrizes");
        mostrarMatriz("A", a, mostrarTudo);
        mostrarMatriz("B", b, mostrarTudo);
        if (!mostrarTudo && a.length > LIMITE_EXIBICAO_PADRAO) {
            System.out.println("(Use 's' em 'mostrar matriz completa' para imprimir todos os elementos)");
        }
    }

    public static void main(String[] args) {
        Locale.setDefault(Locale.US);
        Scanner scanner = new Scanner(System.in);

        int cpusDisponiveis = Runtime.getRuntime().availableProcessors();
        System.out.println("CPUs disponíveis: " + cpusDisponiveis);

        System.out.print("Digite a dimensão N das matrizes quadradas (NxN): ");
        int tamanho = scanner.nextInt();

        System.out.print("Digite o número de threads para a versão paralela: ");
        int numThreads = scanner.nextInt();

        if (tamanho <= 0 || numThreads <= 0) {
            System.out.println("Dimensão da matriz e número de threads devem ser maiores que zero.");
            scanner.close();
            return;
        }

        System.out.print("Mostrar as matrizes na tela? (s/n): ");
        String respMostrar = scanner.next().trim().toLowerCase();

        boolean mostrarTudo = false;
        if (respMostrar.equals("s")) {
            if (tamanho > 50) {
                System.out.print("Matriz grande (" + tamanho + "x" + tamanho + "). Imprimir TODOS os elementos mesmo assim? (s/n): ");
                mostrarTudo = scanner.next().trim().toLowerCase().equals("s");
            } else {
                mostrarTudo = true;
            }
        }

        double[][] matrizA = gerarMatriz(tamanho, tamanho, 42L);
        double[][] matrizB = gerarMatriz(tamanho, tamanho, 99L);

        if (respMostrar.equals("s")) {
            mostrarMatrizes(matrizA, matrizB, mostrarTudo);
        }

        System.out.println("\nAquecendo a JVM...");
        double[][] aqA = gerarMatriz(300, 300, 1L);
        double[][] aqB = gerarMatriz(300, 300, 2L);
        for (int r = 0; r < 5; r++) {
            multiplicacaoSequencial(aqA, aqB);
            multiplicacaoParalela(aqA, aqB, numThreads);
        }

        double[][] resultadoSeq = null;
        double[][] resultadoPar = null;
        double[] temposSeq = new double[REPETICOES];
        double[] temposPar = new double[REPETICOES];

        for (int r = 1; r <= REPETICOES; r++) {
            long inicioSeq = System.nanoTime();
            resultadoSeq = multiplicacaoSequencial(matrizA, matrizB);
            long fimSeq = System.nanoTime();
            double seqMs = (fimSeq - inicioSeq)/1_000_000.0;

            long inicioPar = System.nanoTime();
            resultadoPar = multiplicacaoParalela(matrizA, matrizB, numThreads);
            long fimPar = System.nanoTime();
            double parMs = (fimPar - inicioPar)/1_000_000.0;

            temposSeq[r - 1] = seqMs;
            temposPar[r - 1] = parMs;
            System.out.printf("Execução %d/%d -> Ts = %.4f ms | Tp = %.4f ms%n", r, REPETICOES, seqMs, parMs);
        }

        double tempoSeqMs = mediana(temposSeq);
        double tempoParMs = mediana(temposPar);

        double speedup = (tempoParMs > 0) ? (tempoSeqMs / tempoParMs) : 0.0;

        if (respMostrar.equals("s")) {
            System.out.println();
            mostrarMatriz("C = A x B", resultadoPar, mostrarTudo);
        }

        double diferenca = maiorDiferenca(resultadoSeq, resultadoPar);

        System.out.println("\nResultados");
        System.out.printf("Dimensão das matrizes (N): %d x %d%n", tamanho, tamanho);
        System.out.printf("Threads utilizadas (p): %d%n", numThreads);
        System.out.printf("Resultados iguais (seq x par): %s%n", diferenca < 1e-9 ? "sim" : "NÃO");
        System.out.printf("Maior diferença absoluta: %.6e%n", diferenca);
        System.out.printf("Tempo Sequencial - mediana de %d (Ts): %.4f ms%n", REPETICOES, tempoSeqMs);
        System.out.printf("Tempo Paralelo - mediana de %d (Tp): %.4f ms%n", REPETICOES, tempoParMs);
        System.out.printf("Speedup (Sp): %.4fx (Ts/Tp)%n", speedup);

        scanner.close();
    }
}