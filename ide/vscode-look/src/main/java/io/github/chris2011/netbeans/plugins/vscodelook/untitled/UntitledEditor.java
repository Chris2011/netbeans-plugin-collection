package io.github.chris2011.netbeans.plugins.vscodelook.untitled;

import io.github.chris2011.netbeans.plugins.vscodelook.language.LanguageGuess;
import io.github.chris2011.netbeans.plugins.vscodelook.language.LanguageMode;
import java.awt.EventQueue;
import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import org.netbeans.api.queries.FileEncodingQuery;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.cookies.CloseCookie;
import org.openide.cookies.EditCookie;
import org.openide.cookies.EditorCookie;
import org.openide.cookies.LineCookie;
import org.openide.cookies.OpenCookie;
import org.openide.cookies.PrintCookie;
import org.openide.filesystems.FileChooserBuilder;
import org.openide.filesystems.FileLock;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.loaders.SaveAsCapable;
import org.openide.text.DataEditorSupport;
import org.openide.util.Exceptions;
import org.openide.util.RequestProcessor;
import org.openide.util.UserQuestionException;
import org.openide.windows.CloneableOpenSupport;
import org.openide.windows.WindowManager;

/**
 * The editor of an {@link UntitledFile}. Its text goes to the disk by itself shortly after each change, so the file never
 * looks changed, NetBeans has nothing to ask at its end, and it is there again after the next start. Save asks for a real
 * file, closing asks whether to save.
 */
final class UntitledEditor extends DataEditorSupport implements OpenCookie, EditCookie, EditorCookie.Observable, CloseCookie,
        PrintCookie, LineCookie, SaveAsCapable {

    private static final int DELAY = 500;
    private static final int RETRY = 10_000;
    /** More than anyone types within {@link #DELAY}. */
    private static final int PASTED = 20;
    private static final String SAVE = "Save...";
    private static final String DISCARD = "Don't Save";
    /** Their text is not on the disk yet. */
    private static final Set<UntitledEditor> CHANGED = ConcurrentHashMap.newKeySet();

    private final RequestProcessor.Task keep = UntitledFile.RP.create(this::keep);
    private int length;
    /** The text could not be written, and the user knows. */
    private boolean failed;
    /** The text is in a real file now, or is not wanted: the file goes when its editor has closed. */
    private volatile boolean done;

    UntitledEditor(UntitledFile file) {
        super(file, new Env(file));
        setMIMEType(file.language() == null ? "text/plain" : file.language());
    }

    private UntitledFile file() {
        return (UntitledFile) getDataObject();
    }

    // ---- kept by itself ------------------------------------------------------------------------------------

    @Override
    protected boolean notifyModified() { // the first change after the text was written
        if (!super.notifyModified()) {
            return false;
        }
        CHANGED.add(this);
        keep.schedule(DELAY);
        return true;
    }

    private void keep() {
        CHANGED.remove(this);
        Document doc = getDocument();
        if (doc == null || done) {
            return;
        }
        doc.putProperty("beforeSaveRunnable", null); // nothing formats or trims what is being typed
        try {
            try {
                saveDocument();
            } catch (UserQuestionException ex) {
                ex.confirmed(); // changed by another program: what is in the editor counts
            }
        } catch (IOException ex) { // the disk is full, for example
            CHANGED.add(this);
            keep.schedule(RETRY);
            if (!failed) {
                failed = true;
                Exceptions.printStackTrace(ex);
            }
            return;
        }
        failed = false;
        if (file().language() == null) {
            String text = text();
            boolean pasted = text.length() - length >= PASTED;
            length = text.length();
            String mime = LanguageGuess.mime(text, pasted);
            if (mime != null) {
                EventQueue.invokeLater(() -> use(mime));
            }
        }
    }

    /** At the end of the IDE: writes what was changed just now. */
    static void keepAll() {
        List.copyOf(CHANGED).forEach(UntitledEditor::keep);
    }

    private void use(String mime) {
        if (file().language() != null) {
            return; // chosen in the meantime
        }
        file().setLanguage(mime);
        JEditorPane[] panes = getOpenedPanes();
        for (JEditorPane pane : panes == null ? new JEditorPane[0] : panes) {
            LanguageMode.set(pane, mime);
        }
    }

    /** What is in the editor; what is on the disk if its tab was not shown since the start. */
    private String text() {
        Document doc = getDocument();
        String[] out = {""};
        if (doc != null) {
            doc.render(() -> {
                try {
                    out[0] = doc.getText(0, doc.getLength());
                } catch (BadLocationException ex) {
                    throw new IllegalStateException(ex);
                }
            });
            return out[0];
        }
        try {
            return file().getPrimaryFile().asText("UTF-8").replace("\r\n", "\n");
        } catch (IOException ex) {
            throw new IllegalStateException(ex); // not "empty": that would delete the file
        }
    }

    @Override
    protected String messageName() {
        return file().getPrimaryFile().getName();
    }

    @Override
    protected String messageHtmlName() {
        return null; // never bold: it would be for a moment after each change
    }

    // ---- into a real file ----------------------------------------------------------------------------------

    /** Save: asks for the file. */
    void save() throws IOException {
        if (saveIntoChosen()) {
            close(false);
        }
    }

    @Override
    public void saveAs(FileObject folder, String name) throws IOException {
        write(FileUtil.createData(folder, name));
        close(false);
    }

    /** False: the user has cancelled it. */
    private boolean saveIntoChosen() throws IOException {
        JFileChooser chooser = new FileChooserBuilder(UntitledFile.class).setTitle("Save As").setFilesOnly(true)
                .setDefaultWorkingDirectory(new File(System.getProperty("user.home"))).createFileChooser();
        String name = file().getPrimaryFile().getName();
        String ending = file().language() == null ? "txt" : FileUtil.getMIMETypeExtensions(file().language()).stream().findFirst().orElse("txt");
        chooser.setSelectedFile(new File(chooser.getCurrentDirectory(), name + "." + ending));
        while (chooser.showSaveDialog(WindowManager.getDefault().getMainWindow()) == JFileChooser.APPROVE_OPTION) {
            File to = FileUtil.normalizeFile(chooser.getSelectedFile());
            if (!to.exists() || NotifyDescriptor.YES_OPTION.equals(DialogDisplayer.getDefault().notify(
                    new NotifyDescriptor.Confirmation(to.getName() + " already exists. Replace it?", "Save As", NotifyDescriptor.YES_NO_OPTION)))) {
                write(FileUtil.createData(to));
                return true;
            }
        }
        return false;
    }

    private void write(FileObject to) throws IOException {
        try (Writer out = new OutputStreamWriter(to.getOutputStream(), FileEncodingQuery.getEncoding(to))) {
            out.write(text().replace("\n", System.lineSeparator()));
        }
        done = true;
        DataObject.find(to).getLookup().lookup(OpenCookie.class).open();
    }

    // ---- closing -------------------------------------------------------------------------------------------

    @Override
    protected boolean canClose() {
        if (done || text().isBlank()) {
            done = true;
            return true;
        }
        Object answer = DialogDisplayer.getDefault().notify(new NotifyDescriptor(
                "Do you want to save the text of " + messageName() + " in a file?\nIt is lost if you don't.", "Save",
                NotifyDescriptor.DEFAULT_OPTION, NotifyDescriptor.WARNING_MESSAGE,
                new Object[] {SAVE, DISCARD, NotifyDescriptor.CANCEL_OPTION}, SAVE));
        try {
            done = DISCARD.equals(answer) || SAVE.equals(answer) && saveIntoChosen();
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
        return done;
    }

    @Override
    protected void notifyClosed() {
        super.notifyClosed();
        if (done) {
            UntitledFile.RP.post(() -> {
                try {
                    if (file().isValid()) { // NetBeans says it again when the file goes
                        file().delete();
                    }
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            });
        }
    }

    /** Knows by itself whether the text was changed: the file is not to look so. */
    private static final class Env extends DataEditorSupport.Env {
        private static final long serialVersionUID = 1L;

        private transient volatile boolean changed;

        Env(UntitledFile file) {
            super(file);
        }

        @Override
        protected FileObject getFile() {
            return getDataObject().getPrimaryFile();
        }

        @Override
        protected FileLock takeLock() throws IOException {
            return ((UntitledFile) getDataObject()).getPrimaryEntry().takeLock();
        }

        @Override
        public CloneableOpenSupport findCloneableOpenSupport() {
            return getDataObject().getLookup().lookup(UntitledEditor.class);
        }

        @Override
        public void markModified() {
            changed = true;
        }

        @Override
        public void unmarkModified() {
            changed = false;
            super.unmarkModified(); // gives the lock back
        }

        @Override
        public boolean isModified() {
            return changed;
        }
    }
}
