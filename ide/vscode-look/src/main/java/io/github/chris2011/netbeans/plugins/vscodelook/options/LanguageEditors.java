package io.github.chris2011.netbeans.plugins.vscodelook.options;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.cookies.OpenCookie;
import org.openide.filesystems.FileObject;
import org.openide.loaders.DataObject;
import org.openide.loaders.DataObjectNotFoundException;
import org.openide.windows.TopComponent;

/**
 * The open editors of TextMate languages while NetBeans saves these languages. It closes them, too, but only after it
 * removed the registration that tells their id: closing one of a removed language fails with "preferredID attribute not
 * specified for null", and from then on every change of the window.
 */
final class LanguageEditors {

    private static final Logger LOG = Logger.getLogger(LanguageEditors.class.getName());
    /** The files of these languages. */
    private static final String DATA = "org.netbeans.modules.lsp.client.options.GenericDataObject";

    private LanguageEditors() {
    }

    /** Closes them and adds their files to {@code files}; false: canceled at one with unsaved text, the rest stays. */
    static boolean close(List<FileObject> files) {
        for (TopComponent tc : new ArrayList<>(TopComponent.getRegistry().getOpened())) {
            DataObject data = tc.getLookup().lookup(DataObject.class);
            if (data == null || !data.isValid() || !data.getClass().getName().equals(DATA)) {
                continue; // not valid: lost its registration before, it cannot be closed until the next start
            }
            if (!tc.close()) {
                return false;
            }
            files.add(data.getPrimaryFile());
        }
        return true;
    }

    /** Opens the files again, as what they are now. */
    static void open(List<FileObject> files) {
        for (FileObject file : files) {
            try {
                OpenCookie open = DataObject.find(file).getLookup().lookup(OpenCookie.class);
                if (open != null) {
                    open.open();
                }
            } catch (DataObjectNotFoundException ex) {
                LOG.log(Level.INFO, "Not opened again: " + file, ex);
            }
        }
    }
}
