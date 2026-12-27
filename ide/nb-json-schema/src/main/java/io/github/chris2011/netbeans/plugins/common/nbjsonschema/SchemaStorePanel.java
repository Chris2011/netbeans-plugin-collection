package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import java.awt.BorderLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.DefaultListModel;
import javax.swing.JEditorPane;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.event.ListSelectionEvent;
import org.netbeans.api.editor.mimelookup.MimeLookup;
import org.netbeans.api.editor.mimelookup.MimePath;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;

/**
 * Options Panel für die Anzeige gecachter JSON Schemas.
 * Links: Liste der Schema-Dateien, Rechts: JSON-Inhalt mit Syntax-Highlighting und Zeilennummern.
 */
public class SchemaStorePanel extends JPanel {

    private final JList<String> fileList;
    private final DefaultListModel<String> listModel;
    private final JPanel editorPanel;
    private final Path cacheDir;

    public SchemaStorePanel() {
        setLayout(new BorderLayout());

        // Cache-Verzeichnis ermitteln
        cacheDir = Paths.get(System.getProperty("user.home"), ".netbeans", "jsonschema");

        // Liste für Schema-Dateien (links)
        listModel = new DefaultListModel<>();
        fileList = new JList<>(listModel);
        fileList.addListSelectionListener(this::onFileSelected);

        // Editor-Panel für JSON-Inhalt (rechts)
        editorPanel = new JPanel(new BorderLayout());

        // SplitPane mit Liste und Editor
        JSplitPane splitPane = new JSplitPane(
            JSplitPane.HORIZONTAL_SPLIT,
            new JScrollPane(fileList),
            editorPanel
        );
        splitPane.setDividerLocation(250);

        add(splitPane, BorderLayout.CENTER);

        // Lade Schema-Dateien
        loadSchemaFiles();
    }

    /**
     * Lädt alle Schema-Dateien aus dem Cache-Verzeichnis.
     */
    private void loadSchemaFiles() {
        listModel.clear();
        try {
            if (Files.exists(cacheDir)) {
                List<String> files = Files.list(cacheDir)
                    .filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".json"))
                    .filter(p -> !p.getFileName().toString().equals("catalog.json")) // Filtere catalog.json
                    .map(p -> p.getFileName().toString())
                    .sorted()
                    .collect(Collectors.toList());

                for (String file : files) {
                    listModel.addElement(file);
                }
            }
        } catch (IOException e) {
            Exceptions.printStackTrace(e);
        }
    }

    /**
     * Event-Handler wenn eine Datei in der Liste ausgewählt wird.
     */
    private void onFileSelected(ListSelectionEvent e) {
        if (e.getValueIsAdjusting()) {
            return;
        }

        String selectedFile = fileList.getSelectedValue();
        if (selectedFile != null) {
            displayFile(cacheDir.resolve(selectedFile));
        }
    }

    /**
     * Zeigt den Inhalt einer Schema-Datei im Editor an mit Syntax-Highlighting und Zeilennummern.
     */
    private void displayFile(Path file) {
        try {
            String content = Files.readString(file);

            // Erstelle JEditorPane mit JSON EditorKit
            MimePath mimePath = MimePath.parse("application/json");
            Lookup lookup = MimeLookup.getLookup(mimePath);
            javax.swing.text.EditorKit kit = lookup.lookup(javax.swing.text.EditorKit.class);

            JEditorPane editor = new JEditorPane();
            if (kit != null) {
                editor.setEditorKit(kit);
            } else {
                editor.setContentType("application/json");
            }

            editor.setText(content);
            editor.setEditable(false);

            // Erstelle ScrollPane
            JScrollPane scrollPane = new JScrollPane(editor);

            // Füge Zeilennummern als RowHeader hinzu
            LineNumberComponent lineNumbers = new LineNumberComponent(editor);
            scrollPane.setRowHeaderView(lineNumbers);

            editorPanel.removeAll();
            editorPanel.add(scrollPane, BorderLayout.CENTER);
            editorPanel.revalidate();
            editorPanel.repaint();

        } catch (Exception ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    /**
     * Einfache Komponente für Zeilennummern.
     */
    private static class LineNumberComponent extends JPanel {
        private final JEditorPane editor;

        public LineNumberComponent(JEditorPane editor) {
            this.editor = editor;
            setBackground(java.awt.Color.LIGHT_GRAY);
            setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 5, 0, 5));

            editor.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
                @Override
                public void insertUpdate(javax.swing.event.DocumentEvent e) {
                    repaint();
                }

                @Override
                public void removeUpdate(javax.swing.event.DocumentEvent e) {
                    repaint();
                }

                @Override
                public void changedUpdate(javax.swing.event.DocumentEvent e) {
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            super.paintComponent(g);

            g.setColor(java.awt.Color.DARK_GRAY);
            g.setFont(editor.getFont());

            int lineHeight = g.getFontMetrics().getHeight();
            int lineCount = editor.getDocument().getDefaultRootElement().getElementCount();

            for (int i = 0; i < lineCount; i++) {
                String lineNumber = String.valueOf(i + 1);
                int y = (i + 1) * lineHeight;
                g.drawString(lineNumber, 5, y);
            }
        }

        @Override
        public java.awt.Dimension getPreferredSize() {
            int lineCount = editor.getDocument().getDefaultRootElement().getElementCount();
            int width = String.valueOf(lineCount).length() * 10 + 10;
            return new java.awt.Dimension(width, editor.getHeight());
        }
    }

    /**
     * Wird aufgerufen wenn das Panel geladen wird.
     */
    void load() {
        loadSchemaFiles();
    }

    /**
     * Wird aufgerufen wenn das Panel gespeichert werden soll.
     */
    void store() {
        // Keine Änderungen zu speichern
    }

    /**
     * Prüft ob das Panel gültig ist.
     */
    boolean valid() {
        return true;
    }
}
