import java.util.Arrays;
import java.util.Locale;
import java.util.Random;
import java.util.Scanner;

public class ProdutoEscalar {

    // qtd máxima de elementos exibidos por padrão ao mostrar o vetor
    private static final int LIMITE_EXIBICAO_PADRAO = 20;

    // thread para calcular o produto escalar de uma fatia [inicio, fim)
    static class ThreadProdEscalar extends Thread {
        private final double[] vetorA;
        private final double[] vetorB;
        private final int inicio;
        private final int fim;
        private double somaParcial = 0.0;

        public ThreadProdEscalar(double[] vetorA, double[] vetorB, int inicio, int fim) {
            this.vetorA = vetorA;
            this.vetorB = vetorB;
            this.inicio = inicio;
            this.fim = fim;
        }

        @Override
        public void run() {
            double somaLocal = 0.0;
            for (int i = inicio; i < fim; i++) {
                somaLocal += vetorA[i] * vetorB[i];
            }
            this.somaParcial = somaLocal;
        }

        public double getSomaParcial() {
            return somaParcial;
        }
    }

    // algoritmo sequencial basicao
    public static double produtoEscalarSequencial(double[] a, double[] b) {
        double soma = 0.0;
        for (int i = 0; i < a.length; i++) {
            soma += a[i] * b[i];
        }
        return soma;
    }

    // algortimo paralelo usando a Thread
    public static double produtoEscalarParalelo(double[] a, double[] b, int numThreads) {
        int n = a.length;
        int threadsEfetivas = Math.min(numThreads, n);
        ThreadProdEscalar[] threads = new ThreadProdEscalar[threadsEfetivas];

        int tamanhoBase = n/threadsEfetivas;
        int resto = n%threadsEfetivas;
        int indiceAtual = 0;

        for (int t = 0; t < threadsEfetivas; t++) {
            // distribui os elementos restantes entre as primeiras threads
            int tamanhoFatia = tamanhoBase + (t < resto ? 1 : 0);
            int inicio = indiceAtual;
            int fim = inicio + tamanhoFatia;
            indiceAtual = fim;

            threads[t] = new ThreadProdEscalar(a, b, inicio, fim);
            threads[t].start();
        }

        double somaTotal = 0.0;
        for (int t = 0; t < threadsEfetivas; t++) {
            try {
                threads[t].join();
                somaTotal += threads[t].getSomaParcial();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("Thread interrompida durante o cálculo.", e);
            }
        }

        return somaTotal;
    }

    // gera vetor preenchido com valores controlados
    public static double[] gerarVetor(int tamanho, long seed) {
        Random random = new Random(seed);
        double[] vetor = new double[tamanho];
        for (int i = 0; i < tamanho; i++) {
            // valores pequenos evitam estouro (overflow) em vetores grandes
            vetor[i] = 1.0 + random.nextInt(10);
        }
        return vetor;
    }

    // mostra os vetores
    public static void mostrarVetores(double[] a, double[] b, boolean mostrarTudo) {
        System.out.println("\nVetores");
        if (mostrarTudo || a.length <= LIMITE_EXIBICAO_PADRAO) {
            System.out.println("Vetor A: " + Arrays.toString(a));
            System.out.println("Vetor B: " + Arrays.toString(b));
        } else {
            int k = LIMITE_EXIBICAO_PADRAO/2;
            double[] inicioA = Arrays.copyOfRange(a, 0, k);
            double[] fimA = Arrays.copyOfRange(a, a.length - k, a.length);
            double[] inicioB = Arrays.copyOfRange(b, 0, k);
            double[] fimB = Arrays.copyOfRange(b, b.length - k, b.length);

            System.out.println("Vetor A (primeiros " + k + " ... últimos " + k + "): " + Arrays.toString(inicioA) + " ... " + Arrays.toString(fimA));
            System.out.println("Vetor B (primeiros " + k + " ... últimos " + k + "): " + Arrays.toString(inicioB) + " ... " + Arrays.toString(fimB));
            System.out.println("(Use 's' em 'mostrar vetor completo' para imprimir todos os " + a.length + " elementos)");
        }
    }

    public static void main(String[] args) {
        Locale.setDefault(Locale.US);
        Scanner scanner = new Scanner(System.in);

        int cpusDisponiveis = Runtime.getRuntime().availableProcessors();
        System.out.println("CPUs disponíveis: " + cpusDisponiveis);

        System.out.print("Digite o tamanho dos vetores: ");
        int tamanho = scanner.nextInt();

        System.out.print("Digite o número de threads para a versão paralela: ");
        int numThreads = scanner.nextInt();

        System.out.print("Mostrar os vetores na tela? (s/n): ");
        String respMostrar = scanner.next().trim().toLowerCase();

        boolean mostrarTudo = false;
        if (respMostrar.equals("s")) {
            if (tamanho > 1000) {
                System.out.print("Vetor grande (" + tamanho + " itens). Imprimir TODOS mesmo assim? (s/n): ");
                mostrarTudo = scanner.next().trim().toLowerCase().equals("s");
            } else {
                mostrarTudo = true;
            }
        }

        if (tamanho <= 0 || numThreads <= 0) {
            System.out.println("Tamanho do vetor e número de threads devem ser maiores que zero.");
            scanner.close();
            return;
        }

        double[] vetorA = gerarVetor(tamanho, 42L);
        double[] vetorB = gerarVetor(tamanho, 99L);

        if (respMostrar.equals("s")) {
            mostrarVetores(vetorA, vetorB, mostrarTudo);
        }

        // execução sequencial (Ts)
        long inicioSeq = System.nanoTime();
        double resultadoSeq = produtoEscalarSequencial(vetorA, vetorB);
        long fimSeq = System.nanoTime();
        double tempoSeqMs = (fimSeq - inicioSeq)/1_000_000.0;

        // execução paralela (Tp)
        long inicioPar = System.nanoTime();
        double resultadoPar = produtoEscalarParalelo(vetorA, vetorB, numThreads);
        long fimPar = System.nanoTime();
        double tempoParMs = (fimPar - inicioPar)/1_000_000.0;

        // speedup: Sp = Ts/Tp
        double speedup = (tempoParMs > 0) ? (tempoSeqMs / tempoParMs) : 0.0;

        System.out.println("\nResultados");
        System.out.printf("Tamanho do vetor (N): %d%n", tamanho);
        System.out.printf("Threads utilizadas (p): %d%n", numThreads);
        System.out.printf("Produto Escalar (Sequencial): %.2f%n", resultadoSeq);
        System.out.printf("Produto Escalar (Paralelo): %.2f%n", resultadoPar);
        System.out.printf("Diferença absoluta: %.6e%n", Math.abs(resultadoSeq - resultadoPar));
        System.out.printf("Tempo Sequencial (Ts): %.4f ms%n", tempoSeqMs);
        System.out.printf("Tempo Paralelo (Tp): %.4f ms%n", tempoParMs);
        System.out.printf("Speedup (Sp): %.4fx (Ts/Tp)%n", speedup);

        scanner.close();
    }
}