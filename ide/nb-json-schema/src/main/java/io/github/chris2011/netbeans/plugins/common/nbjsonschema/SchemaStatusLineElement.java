package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import org.netbeans.api.editor.EditorRegistry;
import org.openide.awt.StatusLineElementProvider;
import org.openide.filesystems.FileObject;
import org.openide.util.lookup.ServiceProvider;

/**
 * Zeigt das aktuelle JSON-Schema in der Statusleiste an.
 */
@ServiceProvider(service = StatusLineElementProvider.class, position = 1000)
public class SchemaStatusLineElement implements StatusLineElementProvider {

    private final JPanel panel = new JPanel(new BorderLayout());
    private final JLabel label = new JLabel();

    public SchemaStatusLineElement() {
        label.setHorizontalAlignment(SwingConstants.LEFT);
        label.setText(""); // Initial leer
        panel.add(label, BorderLayout.CENTER);
        panel.setPreferredSize(new Dimension(250, 20));

        // Listener für Editor-Wechsel
        EditorRegistry.addPropertyChangeListener(new PropertyChangeListener() {
            @Override
            public void propertyChange(PropertyChangeEvent evt) {
                if (EditorRegistry.FOCUS_GAINED_PROPERTY.equals(evt.getPropertyName())
                    || EditorRegistry.FOCUSED_DOCUMENT_PROPERTY.equals(evt.getPropertyName())) {
                    updateSchemaInfo();
                }
            }
        });

        // Initial update
        updateSchemaInfo();
    }

    @Override
    public Component getStatusLineElement() {
        return panel;
    }

    /**
     * Aktualisiert die Schema-Info in der Statusleiste.
     */
    private void updateSchemaInfo() {
        FileObject file = EditorRegistry.lastFocusedComponent() != null
            ? getFileObject(EditorRegistry.lastFocusedComponent().getDocument())
            : null;

        if (file == null) {
            label.setText("");
            return;
        }

        // Nur für JSON/YAML Dateien anzeigen
        String mimeType = file.getMIMEType();
        if (!mimeType.contains("json") && !mimeType.contains("yaml")) {
            label.setText("");
            return;
        }

        // Schema ermitteln
        SchemaManager.getDefault().getForFile(file).ifPresentOrElse(
            schema -> {
                String schemaName = schema.getName();
                // Kürze lange Schema-Namen
                if (schemaName.length() > 35) {
                    schemaName = "..." + schemaName.substring(schemaName.length() - 32);
                }
                label.setText("Schema: " + schemaName);
                label.setToolTipText(schema.getUrl());
            },
            () -> {
                label.setText("Schema: none");
                label.setToolTipText("No JSON schema detected for this file");
            }
        );
    }

    /**
     * Ermittelt das FileObject aus dem Document.
     */
    private FileObject getFileObject(javax.swing.text.Document doc) {
        if (doc == null) {
            return null;
        }

        Object sdp = doc.getProperty(javax.swing.text.Document.StreamDescriptionProperty);
        if (sdp instanceof FileObject) {
            return (FileObject) sdp;
        } else if (sdp instanceof org.openide.loaders.DataObject) {
            return ((org.openide.loaders.DataObject) sdp).getPrimaryFile();
        }
        return null;
    }
}
