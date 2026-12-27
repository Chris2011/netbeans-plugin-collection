package org.chrizzly.nbshowmimetype.test;

import java.io.IOException;
import javax.swing.JOptionPane;
import javax.swing.text.Document;
import javax.swing.text.JTextComponent;
import org.netbeans.api.editor.EditorRegistry;
import org.openide.cookies.EditorCookie;
import org.openide.filesystems.FileObject;
import org.openide.loaders.DataObject;
import org.openide.loaders.DataObjectNotFoundException;
import org.openide.util.Exceptions;
import org.openide.windows.TopComponent;

public class MimeTypeChanger {

    public void changeMIMEType(String newMimeType) {
        // Hole das aktuelle geöffnete Editor-Pane
        JTextComponent editor = EditorRegistry.lastFocusedComponent();

        if (editor != null) {
            Object file = editor.getDocument().getProperty(Document.StreamDescriptionProperty);

            if (file instanceof DataObject) {
                FileObject fileObject = ((DataObject) file).getPrimaryFile();

                try {
                    // Setze den benutzerdefinierten MIME-Typ für die aktuelle Datei
                    CustomMIMEResolver.setCustomMimeType(fileObject, newMimeType);

                    // Zeige den neuen MIME-Typ in einem Dialog
                    JOptionPane.showMessageDialog(null, "Neuer MIME-Typ: " + newMimeType);

                    // Zugriff auf das EditorCookie, um die Datei zu schließen und neu zu öffnen
                    DataObject dataObject = DataObject.find(fileObject);
                    EditorCookie editorCookie = dataObject.getLookup().lookup(EditorCookie.class);

                    if (editorCookie != null) {
                        // Schließe die Datei
                        TopComponent topComponent = TopComponent.getRegistry().getActivated();
                        if (topComponent != null) {
                            topComponent.close();
                        }

                        // Öffne die Datei erneut, um den neuen MIME-Typ zu übernehmen
                        editorCookie.open();
                    }

                } catch (DataObjectNotFoundException ex) {
                    Exceptions.printStackTrace(ex);
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        }
    }
}
