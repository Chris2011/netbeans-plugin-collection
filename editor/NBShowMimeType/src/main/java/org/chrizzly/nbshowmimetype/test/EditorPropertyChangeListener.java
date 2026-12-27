package org.chrizzly.nbshowmimetype.test;

import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.IOException;
import javax.swing.text.Document;
import org.netbeans.api.editor.EditorRegistry;
import org.openide.filesystems.FileObject;
import org.openide.loaders.DataObject;
import org.openide.loaders.DataObjectNotFoundException;
import org.openide.util.Exceptions;

public class EditorPropertyChangeListener implements PropertyChangeListener {

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        // Reagiere auf den Wechsel der fokussierten Editor-Komponente
        if (EditorRegistry.FOCUS_GAINED_PROPERTY.equals(evt.getPropertyName())) {
            System.out.println("Editor Fokus gewechselt!");

            // Falls der Editor seinen Fokus verliert, können wir den MIME-Typ zurücksetzen
            Document document = EditorRegistry.lastFocusedComponent().getDocument();
            Object file = document.getProperty(Document.StreamDescriptionProperty);

            if (file != null) {
                if (file instanceof DataObject) {
                    FileObject fileObject = ((DataObject) file).getPrimaryFile();

                    try {
                        DataObject dataObject = DataObject.find(fileObject);
                        // Hier kannst du den ursprünglichen MIME-Typ wiederherstellen
                        dataObject.setModified(true); // Setze Datei als modifiziert

                        fileObject.setAttribute("Content-Type", "text/plain");
                        dataObject.setModified(false); // Setze Datei als modifiziert

                    } catch (DataObjectNotFoundException ex) {
                        Exceptions.printStackTrace(ex);
                    } catch (IOException ex) {
                        Exceptions.printStackTrace(ex);
                    }
                }
            }
        }
    }
}
