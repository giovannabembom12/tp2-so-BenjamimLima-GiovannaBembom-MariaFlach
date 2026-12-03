package comum;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Highlighter;

// Janela comum às duas versões
public abstract class JanelaEditorBase extends JFrame {
	protected final Documento documento = new Documento();
	protected final Dicionario dicionario;

	protected final JTextArea areaTexto = new JTextArea();
	private final JTextArea areaLog = new JTextArea();
	private final JLabel barraStatus = new JLabel(" ");
	private final JPanel painelEstados = new JPanel();
	private final JPanel painelBarras = new JPanel();

	private boolean carregandoArquivo = false; // só a EDT usa

	private final Highlighter.HighlightPainter pintorErro =
			new DefaultHighlighter.DefaultHighlightPainter(new Color(255, 170, 170));

	protected JanelaEditorBase(String titulo, Dicionario dicionario) {
		super(titulo);
		this.dicionario = dicionario;
		montarInterface();

		// Só a EDT escreve na tela
		Log.setDestino(linha -> SwingUtilities.invokeLater(() -> {
			areaLog.append(linha + "\n");
			areaLog.setCaretPosition(areaLog.getDocument().getLength());
		}));

		areaTexto.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				aoAlterarTexto();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				aoAlterarTexto();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
			}
		});

		setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			@Override
			public void windowClosing(WindowEvent e) {
				aoFechar();
			}
		});

		Log.registrar("janela criada. Dicionário com " + dicionario.getTamanho() + " palavras.");
	}

	// Botão "verificar ortografia"
	protected abstract void corrigir();

	protected abstract void salvar();

	protected abstract void aoFechar();

	// Chamado na EDT a cada edição do usuário
	protected void aoEditar() {
	}

	// Chamado na EDT depois de abrir um arquivo
	protected void aoAbrirArquivo() {
		aoEditar();
	}

	private void montarInterface() {
		JToolBar barraFerramentas = new JToolBar();
		barraFerramentas.setFloatable(false);
		JButton btnAbrir = new JButton("Abrir");
		JButton btnSalvar = new JButton("Salvar");
		JButton btnCorrigir = new JButton("Verificar ortografia");
		JButton btnLimparLog = new JButton("Limpar log");
		btnAbrir.addActionListener(e -> abrirArquivo());
		btnSalvar.addActionListener(e -> salvar());
		btnCorrigir.addActionListener(e -> corrigir());
		btnLimparLog.addActionListener(e -> areaLog.setText(""));
		barraFerramentas.add(btnAbrir);
		barraFerramentas.add(btnSalvar);
		barraFerramentas.add(btnCorrigir);
		barraFerramentas.addSeparator();
		barraFerramentas.add(btnLimparLog);

		areaTexto.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 15));
		areaTexto.setLineWrap(true);
		areaTexto.setWrapStyleWord(true);
		JScrollPane rolagemTexto = new JScrollPane(areaTexto);
		rolagemTexto.setBorder(BorderFactory.createTitledBorder("Documento"));

		// Painel lateral: estados e barras de progresso
		painelEstados.setLayout(new BoxLayout(painelEstados, BoxLayout.Y_AXIS));
		painelBarras.setLayout(new BoxLayout(painelBarras, BoxLayout.Y_AXIS));
		JPanel painelThreads = new JPanel(new BorderLayout(0, 8));
		painelThreads.setBorder(BorderFactory.createTitledBorder("Threads"));
		painelThreads.add(painelEstados, BorderLayout.NORTH);
		painelThreads.add(new JScrollPane(painelBarras), BorderLayout.CENTER);
		painelThreads.setPreferredSize(new Dimension(320, 0));

		JSplitPane divisaoSuperior = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, rolagemTexto, painelThreads);
		divisaoSuperior.setResizeWeight(1.0);

		areaLog.setEditable(false);
		areaLog.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
		areaLog.setBackground(new Color(30, 30, 30));
		areaLog.setForeground(new Color(200, 255, 200));
		JScrollPane rolagemLog = new JScrollPane(areaLog);
		rolagemLog.setBorder(BorderFactory.createTitledBorder("Log das threads"));

		JSplitPane divisaoPrincipal = new JSplitPane(JSplitPane.VERTICAL_SPLIT, divisaoSuperior, rolagemLog);
		divisaoPrincipal.setResizeWeight(0.65);

		barraStatus.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));

		setLayout(new BorderLayout());
		add(barraFerramentas, BorderLayout.NORTH);
		add(divisaoPrincipal, BorderLayout.CENTER);
		add(barraStatus, BorderLayout.SOUTH);

		setSize(1150, 720);
		setLocationRelativeTo(null);
		atualizarStatus();
	}

	// Adiciona um rótulo de estado no painel
	protected JLabel adicionarEstado(String texto) {
		JLabel rotulo = new JLabel(texto);
		rotulo.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
		painelEstados.add(rotulo);
		painelEstados.revalidate();
		return rotulo;
	}

	// Uma barra de progresso por thread
	protected JProgressBar[] prepararBarras(String[] nomes, int[] maximos) {
		painelBarras.removeAll();
		JProgressBar[] barras = new JProgressBar[nomes.length];
		for (int i = 0; i < nomes.length; i++) {
			JLabel rotulo = new JLabel(nomes[i] + " (" + maximos[i] + " linhas)");
			rotulo.setAlignmentX(LEFT_ALIGNMENT);
			barras[i] = new JProgressBar(0, Math.max(maximos[i], 1));
			barras[i].setStringPainted(true);
			barras[i].setAlignmentX(LEFT_ALIGNMENT);
			barras[i].setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));
			painelBarras.add(rotulo);
			painelBarras.add(barras[i]);
			painelBarras.add(Box.createVerticalStrut(6));
		}
		painelBarras.revalidate();
		painelBarras.repaint();
		return barras;
	}

	// Destaca as palavras erradas
	protected void destacarErros(List<ErroOrtografico> erros) {
		Set<String> palavrasErradas = new HashSet<>();
		for (ErroOrtografico erro : erros) {
			palavrasErradas.add(erro.getPalavra());
		}
		Highlighter destaque = areaTexto.getHighlighter();
		destaque.removeAllHighlights();
		Matcher m = Pattern.compile("\\S+").matcher(areaTexto.getText());
		while (m.find()) {
			if (palavrasErradas.contains(m.group())) {
				try {
					destaque.addHighlight(m.start(), m.end(), pintorErro);
				} catch (BadLocationException e) {
					// texto mudou; ignora
				}
			}
		}
	}

	protected void abrirArquivo() {
		JFileChooser seletor = new JFileChooser(new File("."));
		if (seletor.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		File arquivo = seletor.getSelectedFile();
		try {
			String texto = GerenciadorArquivo.lerArquivo(arquivo.getPath());
			// Evita reagir ao texto vazio durante o setText
			carregandoArquivo = true;
			try {
				areaTexto.setText(texto);
			} finally {
				carregandoArquivo = false;
			}
			areaTexto.setCaretPosition(0);
			Log.registrar("arquivo aberto: " + arquivo.getName() + " (" + documento.getQuantidadeLinhas() + " linhas)");
			aoAbrirArquivo();
		} catch (IOException e) {
			Log.registrar("erro ao abrir: " + e.getMessage());
		}
	}

	private void aoAlterarTexto() {
		documento.setTexto(areaTexto.getText());
		atualizarStatus();
		if (!carregandoArquivo) {
			aoEditar();
		}
	}

	private void atualizarStatus() {
		String texto = areaTexto.getText().trim();
		int palavras = texto.isEmpty() ? 0 : texto.split("\\s+").length;
		barraStatus.setText("Linhas: " + documento.getQuantidadeLinhas() + "    Palavras: " + palavras
				+ "    Versão do documento: " + documento.getVersao());
	}
}
