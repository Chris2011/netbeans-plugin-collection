package org.chrizzly.nbshowmimetype.test;

import java.util.HashMap;
import java.util.Map;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.MIMEResolver;
import org.openide.util.lookup.ServiceProvider;

@ServiceProvider(service = MIMEResolver.class)
public class CustomMIMEResolver extends MIMEResolver {

    // Speichert den benutzerdefinierten MIME-Typ für spezifische Dateien
    private static final Map<FileObject, String> customMimeTypes = new HashMap<>();

    // Methode, um einen benutzerdefinierten MIME-Typ zu setzen
    public static void setCustomMimeType(FileObject fileObject, String mimeType) {
        customMimeTypes.put(fileObject, mimeType);
    }

    // Methode, um den benutzerdefinierten MIME-Typ zurückzusetzen
    public static void resetCustomMimeType(FileObject fileObject) {
        customMimeTypes.remove(fileObject);
    }

    @Override
    public String findMIMEType(FileObject fileObject) {
        // Wenn es einen benutzerdefinierten MIME-Typ für die Datei gibt, diesen zurückgeben
        if (customMimeTypes.containsKey(fileObject)) {
            return customMimeTypes.get(fileObject);
        }

        // Andernfalls den Standard-MIME-Typ verwenden
        return null;
    }
}
