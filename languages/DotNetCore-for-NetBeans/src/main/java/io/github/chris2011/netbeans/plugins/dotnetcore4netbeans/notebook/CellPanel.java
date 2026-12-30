package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook.Notebook.Cell;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URL;
import java.util.List;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.html.HTMLDocument;
import org.openide.awt.HtmlBrowser;
import org.openide.text.CloneableEditorSupport;
import org.openide.util.NbBundle.Messages;

/** One cell as in Jupyter: its number, the editor or the formatted text, and below what it printed. */
@Messages("MSG_EmptyText=Empty text. Press Enter or double-click to write Markdown.")
public class CellPanel extends javax.swing.JPanel implements DocumentListener {

    private static final Color ACTIVE = new Color(0x1976D2);

    /** What happens to the cell. */
    interface Listener {

        void perform(CellPanel panel, Command command);

        void selected(CellPanel panel);

        void changed();
    }

    private final transient Cell cell;
    private final transient Listener listener;
    private final CellActions actions;
    private final Color page = UIManager.getColor("TextArea.background");
    private boolean updating;
    private boolean editing;

    /** @param folder of the notebook, for its pictures */
    CellPanel(Cell cell, URL folder, Listener listener) {
        this.cell = cell;
        this.listener = listener;
        Consumer<Command> commands = command -> listener.perform(this, command);
        actions = new CellActions(commands);
        initComponents();
        for (Component part : List.of(this, content, input, stack, side, results, images, outputSide)) {
            part.setBackground(page);
        }
        editor.setEditorKit(CloneableEditorSupport.getEditorKit(cell.isCode() ? "text/x-cs" : "text/plain"));
        editor.putClientProperty("HighlightsLayerExcludes", ".*CaretRowHighlighting$"); // NOI18N, every cell would have one
        editor.setText(cell.source());
        editor.setCaretPosition(0);
        editor.getDocument().addDocumentListener(this);
        stack.setCorner(actions);
        Font font = new Font(Font.MONOSPACED, Font.PLAIN, UIManager.getFont("Label.font").getSize() + 1);
        for (Component part : List.of(output, prompt, outputPrompt)) {
            part.setFont(font);
        }
        outputPrompt.setForeground(new Color(0xD84315));
        rendered.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
        rendered.setFont(UIManager.getFont("Label.font"));
        rendered.setBackground(page);
        HTMLDocument html = (HTMLDocument) rendered.getDocument();
        html.setBase(folder);
        html.getStyleSheet().addRule("code, pre { font-size: " + font.getSize() + "pt }");
        rendered.addHyperlinkListener(CellPanel::open);
        setFocusable(true);
        Command.bind(this, false, commands);
        Command.bind(editor, true, commands);
        listen();
        setActive(false);
        setEditing(false);
        showOutput();
    }

    private void listen() {
        FocusAdapter focus = new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent event) {
                listener.selected(CellPanel.this);
                showBorder(event.getComponent() == editor);
            }

            @Override
            public void focusLost(FocusEvent event) {
                showBorder(false);
            }
        };
        addFocusListener(focus);
        editor.addFocusListener(focus);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                if (event.getComponent() == rendered && event.getClickCount() == 2) {
                    edit();
                } else {
                    select();
                }
            }
        };
        ComponentAdapter width = new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent event) {
                revalidate(); // other lines, so another height
            }
        };
        for (Component part : List.of(this, side, bar, prompt, outputSide, output, rendered)) {
            part.addMouseListener(mouse);
        }
        output.addComponentListener(width);
        rendered.addComponentListener(width);
    }

    private static void open(HyperlinkEvent event) {
        if (event.getEventType() == HyperlinkEvent.EventType.ACTIVATED && event.getURL() != null
                && event.getURL().getProtocol().matches("https?")) {
            HtmlBrowser.URLDisplayer.getDefault().showURL(event.getURL());
        }
    }

    Cell cell() {
        return cell;
    }

    final void setActive(boolean active) {
        bar.setBackground(active ? ACTIVE : page);
        actions.setVisible(active);
    }

    private void showBorder(boolean focused) {
        editor.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(focused ? ACTIVE : UIManager.getColor("Separator.foreground")),
                BorderFactory.createEmptyBorder(3, 4, 3, 4)));
    }

    /** The cell itself has the keys, not its editor. */
    void select() {
        requestFocusInWindow();
    }

    void edit() {
        setEditing(true);
        editor.requestFocusInWindow();
    }

    /** Text that is not edited is shown formatted. */
    final void setEditing(boolean editing) {
        this.editing = editing || !cell.isMarkdown();
        if (!this.editing) {
            rendered.setText(cell.source().isBlank() ? "<i>" + Bundle.MSG_EmptyText() + "</i>" : MarkdownText.toHtml(cell.source()));
        }
        editor.setVisible(this.editing);
        rendered.setVisible(!this.editing);
        showBorder(editor.hasFocus());
        revalidate();
    }

    /** The cell got another text, not by this editor. */
    void showSource() {
        if (!editor.getText().equals(cell.source())) {
            updating = true;
            editor.setText(cell.source());
            updating = false;
            setEditing(editor.hasFocus());
        }
    }

    final void showOutput() {
        showOutput(cell.text(), cell.failed());
        prompt.setText(cell.isCode() ? cell.count() == 0 ? "[ ]:" : "[" + cell.count() + "]:" : " ");
        outputPrompt.setText(cell.hasResult() ? "[" + cell.count() + "]:" : " ");
        images.removeAll();
        for (byte[] image : cell.images()) {
            try {
                images.add(new JLabel(new ImageIcon(ImageIO.read(new ByteArrayInputStream(image)))));
            } catch (IOException | NullPointerException ex) { // null for what is no picture
                images.add(new JLabel(String.valueOf(ex.getMessage())));
            }
        }
        images.setVisible(images.getComponentCount() > 0);
        results.setVisible(output.isVisible() || images.isVisible());
        revalidate();
        repaint();
    }

    void showOutput(String text, boolean failed) {
        Color error = UIManager.getColor("nb.errorForeground");
        output.setText(text);
        output.setVisible(!text.isEmpty());
        output.setForeground(failed ? error : UIManager.getColor("TextArea.foreground"));
        output.setBackground(failed ? mix(error, page) : page);
        results.setVisible(output.isVisible() || images.isVisible());
    }

    /** A little of a color on the page, for light and dark themes. */
    private static Color mix(Color color, Color page) {
        return new Color((color.getRed() + 7 * page.getRed()) / 8, (color.getGreen() + 7 * page.getGreen()) / 8,
                (color.getBlue() + 7 * page.getBlue()) / 8);
    }

    void showRunning() {
        prompt.setText("[*]:");
        outputPrompt.setText(" ");
        images.setVisible(false);
        showOutput("", false);
    }

    /** Only code needs its width, everything else has line breaks. */
    @Override
    public Dimension getPreferredSize() {
        int width = side.getPreferredSize().width + (editing ? editor.getPreferredSize().width + 20 : 0);
        return new Dimension(width, super.getPreferredSize().height);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    @Override
    public void insertUpdate(DocumentEvent event) {
        changedText();
    }

    @Override
    public void removeUpdate(DocumentEvent event) {
        changedText();
    }

    @Override
    public void changedUpdate(DocumentEvent event) {
        // only the look
    }

    private void changedText() {
        if (!updating) {
            cell.setSource(editor.getText());
            listener.changed();
        }
        revalidate();
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        bar = new javax.swing.JPanel();
        content = new javax.swing.JPanel();
        input = new javax.swing.JPanel();
        side = new javax.swing.JPanel();
        prompt = new javax.swing.JLabel();
        stack = new io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook.CellStack();
        editor = new javax.swing.JEditorPane();
        rendered = new javax.swing.JEditorPane();
        results = new javax.swing.JPanel();
        outputSide = new javax.swing.JPanel();
        outputPrompt = new javax.swing.JLabel();
        output = new javax.swing.JTextArea();
        images = new javax.swing.JPanel();

        setBorder(javax.swing.BorderFactory.createEmptyBorder(3, 2, 3, 8));
        setLayout(new java.awt.BorderLayout());

        bar.setPreferredSize(new java.awt.Dimension(5, 5));
        bar.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT));

        add(bar, java.awt.BorderLayout.LINE_START);

        content.setLayout(new java.awt.BorderLayout());

        input.setLayout(new java.awt.BorderLayout());

        side.setLayout(new java.awt.BorderLayout());

        prompt.setHorizontalAlignment(javax.swing.SwingConstants.TRAILING);
        prompt.setText(" ");
        prompt.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 2, 5, 6));
        prompt.setPreferredSize(new java.awt.Dimension(64, 26));
        side.add(prompt, java.awt.BorderLayout.NORTH);

        input.add(side, java.awt.BorderLayout.LINE_START);

        stack.setLayout(new java.awt.BorderLayout());

        stack.add(editor, java.awt.BorderLayout.CENTER);

        rendered.setEditable(false);
        rendered.setContentType("text/html");
        stack.add(rendered, java.awt.BorderLayout.SOUTH);

        input.add(stack, java.awt.BorderLayout.CENTER);

        content.add(input, java.awt.BorderLayout.NORTH);

        results.setLayout(new java.awt.BorderLayout());

        outputSide.setLayout(new java.awt.BorderLayout());

        outputPrompt.setHorizontalAlignment(javax.swing.SwingConstants.TRAILING);
        outputPrompt.setText(" ");
        outputPrompt.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 2, 5, 6));
        outputPrompt.setPreferredSize(new java.awt.Dimension(64, 26));
        outputSide.add(outputPrompt, java.awt.BorderLayout.SOUTH);

        results.add(outputSide, java.awt.BorderLayout.LINE_START);

        output.setEditable(false);
        output.setLineWrap(true);
        output.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 5, 5, 5));
        results.add(output, java.awt.BorderLayout.CENTER);

        images.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT));

        results.add(images, java.awt.BorderLayout.SOUTH);

        content.add(results, java.awt.BorderLayout.SOUTH);

        add(content, java.awt.BorderLayout.CENTER);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JPanel bar;
    private javax.swing.JPanel content;
    private javax.swing.JEditorPane editor;
    private javax.swing.JPanel images;
    private javax.swing.JPanel input;
    private javax.swing.JTextArea output;
    private javax.swing.JLabel outputPrompt;
    private javax.swing.JPanel outputSide;
    private javax.swing.JLabel prompt;
    private javax.swing.JEditorPane rendered;
    private javax.swing.JPanel results;
    private javax.swing.JPanel side;
    private io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook.CellStack stack;
    // End of variables declaration//GEN-END:variables
}
