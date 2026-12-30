package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer.DesignerProcess.Box;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer.DesignerProcess.Edit;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer.DesignerProcess.InvalidSourceException;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer.DesignerProcess.Picture;
import java.awt.Rectangle;
import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JEditorPane;
import javax.swing.JToolBar;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.StyledDocument;
import org.netbeans.core.spi.multiview.CloseOperationState;
import org.netbeans.core.spi.multiview.MultiViewElement;
import org.netbeans.core.spi.multiview.MultiViewElementCallback;
import org.netbeans.core.spi.multiview.text.MultiViewEditorElement;
import org.openide.awt.UndoRedo;
import org.openide.cookies.EditorCookie;
import org.openide.filesystems.FileObject;
import org.openide.loaders.DataObject;
import org.openide.loaders.DataObjectNotFoundException;
import org.openide.modules.Places;
import org.openide.text.NbDocument;
import org.openide.util.BaseUtilities;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;
import org.openide.windows.TopComponent;

/** The tab "Visual" of XAML files and Windows Forms: draws the text of the editor again after each change, and changes it. */
@MultiViewElement.Registration(
        displayName = "#LBL_Visual",
        iconBase = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/projecttypes/universal/icons/desktop.svg",
        mimeType = {"text/x-xaml+xml", FormFiles.MIME_TYPE},
        persistenceType = TopComponent.PERSISTENCE_NEVER,
        preferredID = "DotnetVisual",
        position = 2000
)
@Messages({
    "LBL_Visual=Visual",
    "MSG_Drawing=Preparing the preview...",
    "MSG_WindowsOnly=The preview needs WPF and Windows Forms, which only Windows has.",
    "MSG_Placed=Its container places this element. Change the container or the text instead.",
    "# {0} - name",
    "# {1} - width",
    "# {2} - height",
    "MSG_Selected={0}: {1} x {2}"
})
public final class VisualElement implements MultiViewElement, DocumentListener {

    private static final Logger LOG = Logger.getLogger(VisualElement.class.getName());
    private static final RequestProcessor RP = new RequestProcessor(VisualElement.class.getName(), 4);
    private static final int DELAY = 300;

    private final RequestProcessor.Task drawing = RP.create(this::draw);
    private final DataObject source;
    private final DesignerPanel panel = new DesignerPanel();
    private final JToolBar toolbar = new JToolBar();
    private MultiViewElement editor;
    private MultiViewElementCallback callback;
    private volatile StyledDocument document;
    private volatile DesignerProcess process;
    private volatile Picture picture;

    public VisualElement(Lookup lookup) throws DataObjectNotFoundException {
        DataObject opened = lookup.lookup(DataObject.class);
        FileObject form = FormFiles.designerFile(opened.getPrimaryFile());
        source = form == null ? opened : DataObject.find(form);
        panel.canvas().onSelection(this::select);
        panel.canvas().onChange((box, change) -> RP.post(() -> change(box, change)));
    }

    @Override
    public void componentShowing() {
        if (!BaseUtilities.isWindows()) {
            panel.showMessage(Bundle.MSG_WindowsOnly());
            return;
        }
        if (process == null) {
            process = new DesignerProcess(Places.getCacheSubdirectory("dotnet-designer"),
                    source.getPrimaryFile().hasExt("xaml") ? "xaml" : "forms");
            panel.showMessage(Bundle.MSG_Drawing());
        }
        drawing.schedule(0);
    }

    @Override
    public void componentClosed() {
        DesignerProcess old = process;
        process = null;
        if (old != null) {
            old.close();
        }
        if (document != null) {
            document.removeDocumentListener(this);
            document = null;
        }
    }

    private void draw() {
        DesignerProcess current = process;
        if (current == null) {
            return;
        }
        try {
            if (document == null) {
                document = source.getLookup().lookup(EditorCookie.class).openDocument();
                document.addDocumentListener(this);
            }
            Picture drawn = current.draw(text(document));
            picture = drawn;
            SwingUtilities.invokeLater(() -> panel.showPicture(drawn));
        } catch (InvalidSourceException ex) {
            show(ex.getMessage());
        } catch (IOException | IllegalStateException ex) { // no SDK, no WPF in it, the program ended
            failed(current, ex);
        }
    }

    private void failed(DesignerProcess current, Exception ex) {
        if (process == current) { // not closed meanwhile
            LOG.log(Level.INFO, null, ex);
            show(String.valueOf(ex.getMessage()));
        }
    }

    private void show(String message) {
        SwingUtilities.invokeLater(() -> panel.showMessage(message));
    }

    private static String text(StyledDocument document) {
        String[] result = {""};
        document.render(() -> {
            try {
                result[0] = document.getText(0, document.getLength());
            } catch (BadLocationException ex) {
                throw new IllegalStateException(ex); // the lock of render() keeps the length
            }
        });
        return result[0];
    }

    private void select(Box box) {
        panel.showMessage(Bundle.MSG_Selected(box.name(), box.area().width, box.area().height));
        JEditorPane[] panes = source.getLookup().lookup(EditorCookie.class).getOpenedPanes();
        for (JEditorPane pane : panes == null ? new JEditorPane[0] : panes) {
            pane.setCaretPosition(Math.min(box.start(), pane.getDocument().getLength()));
        }
    }

    private void change(Box box, Rectangle change) {
        DesignerProcess current = process;
        Picture before = picture;
        StyledDocument target = document;
        if (current == null || target == null) {
            return;
        }
        try {
            List<Edit> edits = current.change(box.id(), change);
            boolean ordered = edits.stream().anyMatch(e -> e.text().isEmpty()); // an element went to another place
            SwingUtilities.invokeLater(() -> {
                if (edits.isEmpty()) {
                    panel.showPicture(before);
                    panel.showMessage(Bundle.MSG_Placed());
                    return;
                }
                if (apply(target, before.text(), edits) && ordered) {
                    panel.canvas().clearSelection();
                }
                drawing.schedule(0);
            });
        } catch (InvalidSourceException ex) {
            show(ex.getMessage());
        } catch (IOException | IllegalStateException ex) {
            failed(current, ex);
        }
    }

    /** One step for Undo. @return false when the text is not the one of the picture */
    static boolean apply(StyledDocument document, String text, List<Edit> edits) {
        boolean[] done = {false};
        try {
            NbDocument.runAtomicAsUser(document, () -> {
                if (!text(document).equals(text)) {
                    return;
                }
                try {
                    for (Edit edit : edits.stream().sorted(Comparator.comparingInt(Edit::start).reversed()).toList()) {
                        document.remove(edit.start(), edit.length());
                        document.insertString(edit.start(), edit.text(), null);
                    }
                    done[0] = true;
                } catch (BadLocationException ex) {
                    throw new IllegalStateException(ex); // the text is the one the places belong to
                }
            });
        } catch (BadLocationException ex) {
            LOG.log(Level.INFO, "protected text", ex);
        }
        return done[0];
    }

    @Override
    public void insertUpdate(DocumentEvent event) {
        drawing.schedule(DELAY);
    }

    @Override
    public void removeUpdate(DocumentEvent event) {
        drawing.schedule(DELAY);
    }

    @Override
    public void changedUpdate(DocumentEvent event) {
        // only the look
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

    /** Of the file with the text, so that Save writes that one. */
    @Override
    public Lookup getLookup() {
        return source.getLookup();
    }

    /** The one of the editor: a change here and one there are undone in their order. */
    @Override
    public UndoRedo getUndoRedo() {
        if (editor == null) {
            editor = new MultiViewEditorElement(source.getLookup());
        }
        return editor.getUndoRedo();
    }

    @Override
    public void setMultiViewCallback(MultiViewElementCallback callback) {
        this.callback = callback;
    }

    @Override
    public CloseOperationState canCloseElement() {
        return CloseOperationState.STATE_OK; // the editor asks
    }

    @Override
    public void componentOpened() {
    }

    @Override
    public void componentHidden() {
    }

    @Override
    public void componentActivated() {
        panel.canvas().requestFocusInWindow();
    }

    @Override
    public void componentDeactivated() {
    }
}
