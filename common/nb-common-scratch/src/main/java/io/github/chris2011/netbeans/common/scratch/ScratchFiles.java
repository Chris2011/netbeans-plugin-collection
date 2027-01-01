package io.github.chris2011.netbeans.common.scratch;

import java.io.File;
import java.io.IOException;
import javax.swing.SwingUtilities;
import org.openide.cookies.OpenCookie;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.util.Exceptions;
import org.openide.util.RequestProcessor;

/** Scratch files: real files, sorted by language, in one folder of the user for all versions of NetBeans. */
final class ScratchFiles {

    private static final RequestProcessor RP = new RequestProcessor(ScratchFiles.class);

    private ScratchFiles() {
    }

    static File folder() {
        return new File(System.getProperty("user.home"), ".netbeans/scratches");
    }

    /** Makes a new empty file and opens it in the editor. */
    static void open(ScratchLanguage language) {
        RP.post(() -> {
            try {
                OpenCookie file = DataObject.find(create(language)).getLookup().lookup(OpenCookie.class);
                if (file != null) {
                    SwingUtilities.invokeLater(file::open);
                }
            } catch (IOException ex) {
                Exceptions.printStackTrace(ex);
            }
        });
    }

    /** With the first free number. Through NetBeans' file system: so the Services window knows it at once. */
    static synchronized FileObject create(ScratchLanguage language) throws IOException {
        FileObject folder = FileUtil.createFolder(new File(folder(), language.folder()));
        folder.refresh();
        int n = 1;
        while (folder.getFileObject("scratch" + n, language.extension()) != null) {
            n++;
        }
        return folder.createData("scratch" + n, language.extension());
    }
}
