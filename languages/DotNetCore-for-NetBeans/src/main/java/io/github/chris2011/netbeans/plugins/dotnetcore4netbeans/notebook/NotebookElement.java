package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook.Notebook.Cell;
import java.io.IOException;
import java.util.List;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.StyledDocument;
import org.json.JSONException;
import org.netbeans.core.spi.multiview.CloseOperationState;
import org.netbeans.core.spi.multiview.MultiViewElement;
import org.netbeans.core.spi.multiview.MultiViewElementCallback;
import org.netbeans.core.spi.multiview.text.MultiViewEditorElement;
import org.openide.awt.UndoRedo;
import org.openide.cookies.EditorCookie;
import org.openide.loaders.DataObject;
import org.openide.text.NbDocument;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;
import org.openide.windows.TopComponent;

/** The tab "Notebook": shows the text of the editor as cells and writes back what changes in them. */
@MultiViewElement.Registration(
        displayName = "#LBL_Notebook",
        iconBase = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/cs.svg",
        mimeType = NotebookDataObject.MIME_TYPE,
        persistenceType = TopComponent.PERSISTENCE_NEVER,
        preferredID = "DotnetNotebook",
        position = 500
)
@Messages({
    "LBL_Notebook=Notebook",
    "# {0} - message",
    "MSG_NoNotebook=This is no notebook: {0}",
    "MSG_OnlyCSharp=Only C# notebooks can run, this one has another language."
})
public final class NotebookElement implements MultiViewElement, DocumentListener, NotebookPanel.Actions {

    private static final RequestProcessor RP = new RequestProcessor(NotebookElement.class);

    private final DataObject file;
    private final NotebookPanel panel;
    private final JToolBar toolbar = new JToolBar();
    private final Timer writing = new Timer(300, e -> write());
    private final Timer reading = new Timer(300, e -> read());
    private final MultiViewEditorElement editor;
    private final NotebookRunner runner;
    private StyledDocument document;
    private MultiViewElementCallback callback;
    private boolean changed;
    private volatile boolean ownChange;

    public NotebookElement(Lookup lookup) {
        file = lookup.lookup(DataObject.class);
        editor = new MultiViewEditorElement(lookup);
        panel = new NotebookPanel(file.getPrimaryFile().getParent().toURL(), this);
        runner = new NotebookRunner(file.getPrimaryFile(), panel, this::changed);
        writing.setRepeats(false);
        reading.setRepeats(false);
    }

    @Override
    public void componentShowing() {
        if (document != null) {
            return;
        }
        RP.post(() -> {
            try {
                StyledDocument opened = file.getLookup().lookup(EditorCookie.class).openDocument();
                SwingUtilities.invokeLater(() -> {
                    document = opened;
                    document.removeDocumentListener(this);
                    document.addDocumentListener(this);
                    read();
                });
            } catch (IOException ex) {
                SwingUtilities.invokeLater(() -> panel.showMessage(String.valueOf(ex.getMessage())));
            }
        });
    }

    @Override
    public void componentHidden() {
        write();
    }

    @Override
    public void componentClosed() {
        runner.stop();
        reading.stop();
        writing.stop();
        if (document != null) {
            document.removeDocumentListener(this);
            document = null;
        }
    }

    @Override
    public CloseOperationState canCloseElement() {
        write();
        return CloseOperationState.STATE_OK; // the editor asks
    }

    private void read() {
        if (document == null || writing.isRunning()) {
            return; // what is in the cells is newer
        }
        if (runner.isRunning()) {
            reading.restart();
            return;
        }
        try {
            panel.show(Notebook.parse(document.getText(0, document.getLength())));
        } catch (JSONException ex) {
            panel.showMessage(Bundle.MSG_NoNotebook(ex.getMessage()));
        } catch (BadLocationException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    /** Does nothing when the cells have not changed. */
    private void write() {
        writing.stop();
        if (document == null || !changed) {
            return;
        }
        changed = false;
        String text = panel.notebook().toText();
        try {
            ownChange = true;
            NbDocument.runAtomicAsUser(document, () -> {
                try {
                    replace(document, text);
                } catch (BadLocationException ex) {
                    throw new IllegalStateException(ex); // the lock keeps the text
                }
            });
        } catch (BadLocationException ex) {
            panel.showMessage(String.valueOf(ex.getMessage()));
        } finally {
            ownChange = false;
        }
    }

    /** Only the part that differs: Undo has less to keep, and the caret in the tab Source stays. */
    static void replace(StyledDocument document, String text) throws BadLocationException {
        String old = document.getText(0, document.getLength());
        int most = Math.min(old.length(), text.length());
        int start = 0;
        while (start < most && old.charAt(start) == text.charAt(start)) {
            start++;
        }
        int end = 0;
        while (end < most - start && old.charAt(old.length() - 1 - end) == text.charAt(text.length() - 1 - end)) {
            end++;
        }
        document.remove(start, old.length() - end - start);
        document.insertString(start, text.substring(start, text.length() - end), null);
    }

    @Override
    public void changed() {
        changed = true;
        writing.restart();
    }

    @Override
    public void run(List<Cell> cells) {
        if (panel.notebook().isCSharp()) {
            runner.run(cells);
        } else {
            panel.showMessage(Bundle.MSG_OnlyCSharp());
        }
    }

    @Override
    public void stop() {
        runner.stop();
    }

    @Override
    public void insertUpdate(DocumentEvent event) {
        changedText();
    }

    @Override
    public void removeUpdate(DocumentEvent event) {
        changedText();
    }

    @Override
    public void changedUpdate(DocumentEvent event) {
        // only the look
    }

    private void changedText() {
        if (!ownChange) {
            reading.restart();
        }
    }

    @Override
    public JComponent getVisualRepresentation() {
        return panel;
    }

    @Override
    public JComponent getToolbarRepresentation() {
        return toolbar;
    }

    @Override
    public Action[] getActions() {
        return callback == null ? new Action[0] : callback.createDefaultActions();
    }

    @Override
    public Lookup getLookup() {
        return file.getLookup();
    }

    /** The one of the text: it has every change of the cells. */
    @Override
    public UndoRedo getUndoRedo() {
        return editor.getUndoRedo();
    }

    @Override
    public void setMultiViewCallback(MultiViewElementCallback callback) {
        this.callback = callback;
    }

    @Override
    public void componentOpened() {
    }

    @Override
    public void componentActivated() {
        panel.focus();
    }

    @Override
    public void componentDeactivated() {
        write();
    }
}
