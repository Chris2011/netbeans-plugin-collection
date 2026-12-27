package org.chrizzly.nbshowmimetype;

import org.chrizzly.nbshowmimetype.test.EditorPropertyChangeListener;
import org.netbeans.api.editor.EditorRegistry;
import org.openide.modules.OnStart;

@OnStart
public class MimeTypeChangerOnStart implements Runnable {

    @Override
    public void run() {
        // Registriere den PropertyChangeListener beim Start des Moduls
        EditorRegistry.addPropertyChangeListener(new EditorPropertyChangeListener());
    }
}
