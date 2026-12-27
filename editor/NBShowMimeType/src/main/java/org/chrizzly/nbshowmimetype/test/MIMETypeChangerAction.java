package org.chrizzly.nbshowmimetype.test;

import java.awt.event.ActionEvent;
import java.io.File;
import java.io.IOException;
import javax.swing.*;
import javax.swing.text.Document;
import javax.swing.text.EditorKit;
import javax.swing.text.JTextComponent;
import org.netbeans.api.editor.EditorRegistry;
import org.netbeans.api.editor.mimelookup.MimeLookup;
import org.netbeans.api.editor.mimelookup.MimePath;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.cookies.EditorCookie;
import org.openide.filesystems.FileObject;
import org.openide.loaders.DataObject;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.actions.Presenter;

@ActionID(
    category = "Edit",
    id = "org.chrizzly.nbshowmimetype.test.MIMETypeChangerAction"
)
@ActionRegistration(
    displayName = "MIME Type Changer",
    lazy = false
)
@ActionReference(path = "Toolbars/File", position = 300)
public final class MIMETypeChangerAction extends AbstractAction implements Presenter.Toolbar {

    private final JComboBox<String> mimeTypeComboBox;

    public MIMETypeChangerAction() {
        // MIME-Typen als Dropdown-Optionen definieren
        String[] mimeTypes = {
            "text/plain",
            "text/x-java",
            "text/json",
            "application/x-typescript",
            "text/html",
            "application/xml"
        };
        mimeTypeComboBox = new JComboBox<>(mimeTypes);

        // Füge den ActionListener zur Dropdown-Liste hinzu
        mimeTypeComboBox.addActionListener((ActionEvent e) -> {
            String selectedMimeType = (String) mimeTypeComboBox.getSelectedItem();
            changeMIMEType(selectedMimeType);
        });
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        // Nicht benötigt, da wir die ComboBox über Presenter.Toolbar anzeigen
    }

    private int getLineNumber(Document document, int caretPosition) {
        return document.getDefaultRootElement().getElementIndex(caretPosition) + 1;
    }

    private File getFileFromDocument(Document document) {
        return new File((String) document.getProperty(Document.TitleProperty));
    }

    @Override
    public JComponent getToolbarPresenter() {
        return mimeTypeComboBox;
    }

    // Methode zum dynamischen Ändern des MIME-Typs und des EditorKit
    public void changeMIMEType(String newMimeType) {
        // Hole das aktuell geöffnete Editor-Pane
        JTextComponent editor = EditorRegistry.lastFocusedComponent();

        if (editor != null) {
            Object file = editor.getDocument().getProperty(Document.StreamDescriptionProperty);

            if (file instanceof DataObject) {
                FileObject fileObject = ((DataObject) file).getPrimaryFile();

                try {
                    // Zugriff auf das EditorCookie, um das EditorKit zu ändern
                    DataObject dataObject = DataObject.find(fileObject);
                    EditorCookie editorCookie = dataObject.getLookup().lookup(EditorCookie.class);

                    if (editorCookie != null && editorCookie.getOpenedPanes() != null) {
                        // Hole das erste offene EditorPane (JTextComponent)
                        JTextComponent[] panes = editorCookie.getOpenedPanes();
                        if (panes != null && panes.length > 0) {
                            JEditorPane pane = (JEditorPane) panes[0];

                            // Speichere den aktuellen Text
                            String currentText = pane.getText();

                            // Hole das EditorKit basierend auf dem MIME-Typ
                            EditorKit editorKit = getEditorKitForMimeType(newMimeType);

                            if (editorKit != null) {
                                // Setze das neue EditorKit
                                pane.setEditorKit(editorKit);

                                // Setze das neue MIME-Typ-Dokument
                                pane.getDocument().putProperty(Document.StreamDescriptionProperty, dataObject);

                                // Setze den gespeicherten Text wieder in das Dokument
                                pane.setText(currentText);

                                // Optional: Zeige eine Nachricht an
                                System.out.println("EditorKit für den MIME-Typ '" + newMimeType + "' gesetzt und Text beibehalten.");
                            } else {
                                System.out.println("Kein EditorKit für den MIME-Typ '" + newMimeType + "' gefunden.");
                            }
                        }
                    }

                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        }
    }

    // Hole das EditorKit basierend auf dem MIME-Typ mithilfe von MimeLookup
    private EditorKit getEditorKitForMimeType(String mimeType) {
        MimePath mimePath = MimePath.parse(mimeType);
        Lookup lookup = MimeLookup.getLookup(mimePath);
        return lookup.lookup(EditorKit.class);
    }
}
