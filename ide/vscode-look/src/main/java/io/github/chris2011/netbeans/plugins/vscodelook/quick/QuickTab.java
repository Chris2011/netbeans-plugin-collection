package io.github.chris2011.netbeans.plugins.vscodelook.quick;

import java.awt.BorderLayout;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.Set;
import javax.swing.AbstractAction;
import javax.swing.JEditorPane;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import org.netbeans.api.editor.fold.FoldHierarchy;
import org.netbeans.editor.BaseKit;
import org.netbeans.editor.Utilities;

/** One file in the {@link QuickEditor}. */
final class QuickTab extends JPanel {

    final TextFile file;
    final JEditorPane text = new JEditorPane();
    /** The window shows them for the selected tab. */
    boolean modified;
    boolean goesToNetBeans;
    String status = "";
    private final Runnable changed;

    /** {@code changed}: called when one of the values for the window changed. */
    QuickTab(TextFile file, Runnable changed) {
        super(new BorderLayout());
        this.file = file;
        this.changed = changed;
        String name = file.path.getFileName().toString();
        QuickPlatform.use(QuickPlatform.mimeType(name));
        QuickKit kit = new QuickKit(name);
        Document doc = kit.createDefaultDocument();
        try {
            doc.insertString(0, file.text, null);
        } catch (BadLocationException ex) {
            throw new IllegalStateException(ex);
        }
        text.setEditorKit(kit);
        FoldHierarchy.get(text); // before the text is laid out: this is what teaches the editor to draw closed folds
        text.setDocument(doc);
        text.setCaretPosition(0);
        add(Utilities.getEditorUI(text).getExtComponent());
        if (file.isBinary()) {
            text.setEditable(false);
            status = "Not a text file: read only";
        }
        doc.addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                setModified(true);
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                setModified(true);
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        });
        key(KeyEvent.VK_S, 0, this::save);
        // in the IDE these are keys of its menus
        key(KeyEvent.VK_Z, 0, () -> perform(BaseKit.undoAction));
        Runnable redo = () -> perform(BaseKit.redoAction);
        key(KeyEvent.VK_Y, 0, redo);
        key(KeyEvent.VK_Z, InputEvent.SHIFT_DOWN_MASK, redo);
        // Ctrl+Tab is for the tabs, not for the focus
        text.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, Set.of());
        text.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, Set.of());
    }

    /** Ctrl and a key, and {@code more} modifiers. */
    void key(int code, int more, Runnable action) {
        KeyStroke stroke = KeyStroke.getKeyStroke(code, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx() | more);
        text.getInputMap().put(stroke, stroke.toString());
        text.getActionMap().put(stroke.toString(), new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    void perform(String action) {
        text.getActionMap().get(action).actionPerformed(new ActionEvent(text, ActionEvent.ACTION_PERFORMED, null));
    }

    private void setModified(boolean modified) {
        if (this.modified != modified) {
            this.modified = modified;
            changed.run();
        }
    }

    void setStatus(String status) {
        this.status = status;
        changed.run();
    }

    /** From 1. */
    int line() {
        return text.getDocument().getDefaultRootElement().getElementIndex(text.getCaretPosition()) + 1;
    }

    /** False: not saved, the user was told why or did not want to. */
    boolean save() {
        if (!modified) {
            return true;
        }
        if (file.isChangedOnDisk() && !confirm("The file was changed or deleted by another program.\nOverwrite it?")) {
            return false;
        }
        String s = QuickCode.text(text.getDocument());
        boolean utf8 = !file.canWrite(s);
        if (utf8 && !confirm("The encoding of the file does not have all these characters.\nSave it in UTF-8?")) {
            return false;
        }
        try {
            file.write(s, utf8);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Could not save " + file.path + "\n" + ex, "Quick Editor", JOptionPane.ERROR_MESSAGE);
            return false;
        }
        setModified(false);
        setStatus("Saved");
        return true;
    }

    private boolean confirm(String question) {
        return JOptionPane.showConfirmDialog(this, question, "Quick Editor", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION;
    }

    /** Asks about unsaved changes; false: stay. */
    boolean mayLeave() {
        if (!modified) {
            return true;
        }
        int answer = JOptionPane.showOptionDialog(this, "Save the changes to " + file.path.getFileName() + "?", "Quick Editor",
                JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE, null, new Object[] {"Save", "Don't Save", "Cancel"}, "Save");
        return answer == 0 ? save() : answer == 1;
    }
}
