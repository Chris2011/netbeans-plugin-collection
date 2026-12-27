package io.github.chris2011.netbeans.plugins.vscodelook.untitled;

import java.awt.EventQueue;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import org.netbeans.spi.queries.FileEncodingQueryImplementation;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.cookies.OpenCookie;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.util.Exceptions;
import org.openide.util.NbBundle.Messages;
import org.openide.util.lookup.ServiceProvider;
import org.openide.windows.TopComponent;

/** File › New Untitled File (Ctrl+Alt+N; Ctrl+N is NetBeans' New File): an empty editor at once, without a wizard. */
@ActionID(category = "Project", id = "io.github.chris2011.netbeans.plugins.vscodelook.NewUntitledFile")
@ActionRegistration(displayName = "#CTL_NewUntitledFile")
@ActionReferences({
    @ActionReference(path = "Menu/File", position = 250),
    @ActionReference(path = "Shortcuts", name = "DO-N")
})
@Messages("CTL_NewUntitledFile=New Un&titled File")
public final class NewUntitledFile implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        try {
            UntitledFile.open();
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    /** After the start: opens those NetBeans did not open again, as after a crash; nothing written is out of reach. */
    public static void restore() {
        UntitledFile.RP.post(() -> {
            File[] all = UntitledFile.folder().listFiles((dir, name) -> name.endsWith("." + UntitledFile.EXTENSION));
            if (all != null && all.length > 0) {
                EventQueue.invokeLater(() -> open(all));
            }
        });
    }

    private static void open(File[] files) {
        Set<FileObject> open = new HashSet<>();
        for (TopComponent tc : TopComponent.getRegistry().getOpened()) {
            DataObject of = tc.getLookup().lookup(DataObject.class);
            if (of != null) {
                open.add(of.getPrimaryFile());
            }
        }
        for (File f : files) {
            FileObject file = FileUtil.toFileObject(f);
            if (file != null && !open.contains(file)) {
                try {
                    DataObject.find(file).getLookup().lookup(OpenCookie.class).open();
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }
        }
    }

    /** At the end of the IDE. */
    public static void keepAll() {
        UntitledEditor.keepAll();
    }

    /** Any text can be typed into them, whatever the encoding of the system. */
    @ServiceProvider(service = FileEncodingQueryImplementation.class)
    public static final class Encoding extends FileEncodingQueryImplementation {
        @Override
        public Charset getEncoding(FileObject file) {
            return file.hasExt(UntitledFile.EXTENSION) ? StandardCharsets.UTF_8 : null;
        }
    }
}
