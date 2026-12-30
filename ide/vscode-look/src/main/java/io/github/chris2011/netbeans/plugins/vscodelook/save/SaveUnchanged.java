package io.github.chris2011.netbeans.plugins.vscodelook.save;

import io.github.chris2011.netbeans.plugins.vscodelook.settings.Settings;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyVetoException;
import java.beans.VetoableChangeListener;
import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.Action;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.Document;
import org.netbeans.api.actions.Savable;
import org.openide.actions.SaveAction;
import org.openide.awt.AcceleratorBinding;
import org.openide.awt.StatusDisplayer;
import org.openide.cookies.EditorCookie;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.util.Exceptions;
import org.openide.util.NbBundle.Messages;
import org.openide.util.UserQuestionException;
import org.openide.util.actions.SystemAction;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * The key of Save also writes a file without changes, as in VS Code and Sublime Text (SPEC.md 2zv): on-save actions run, and
 * whoever watches the file (build tools, browsers, NetBeans itself) notices. NetBeans' Save is disabled then, so the key does
 * nothing there. A file with changes stays NetBeans' business.
 */
public final class SaveUnchanged implements KeyEventDispatcher {

    private static final Logger LOG = Logger.getLogger(SaveUnchanged.class.getName());
    public static final String KEY = "saveUnchanged";
    private static SaveUnchanged installed;

    public static void install() {
        if (installed == null) {
            FileObject save = FileUtil.getConfigFile("Actions/System/org-openide-actions-SaveAction.instance");
            if (save != null) { // from now on NetBeans keeps the key of the action up to date
                AcceleratorBinding.setAccelerator(SystemAction.get(SaveAction.class), save);
            }
            installed = new SaveUnchanged();
            KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(installed);
        }
    }

    public static void uninstall() {
        if (installed != null) {
            KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(installed);
            installed = null;
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (e.getID() != KeyEvent.KEY_PRESSED || !isSaveKey(e) || !Settings.prefs().getBoolean(KEY, true)) {
            return false;
        }
        TopComponent tc = TopComponent.getRegistry().getActivated();
        if (tc == null || !WindowManager.getDefault().isOpenedEditorTopComponent(tc)
                || !SwingUtilities.isDescendingFrom(e.getComponent(), tc) || tc.getLookup().lookup(Savable.class) != null) {
            return false;
        }
        DataObject file = tc.getLookup().lookup(DataObject.class);
        if (file == null || !save(file)) {
            return false;
        }
        e.consume();
        return true;
    }

    /** The key the user has given to Save, in the profile in use. Not asked of the Keymap: that would end a shortcut of several keys. */
    private static boolean isSaveKey(KeyEvent e) {
        return KeyStroke.getKeyStrokeForEvent(e).equals(SystemAction.get(SaveAction.class).getValue(Action.ACCELERATOR_KEY));
    }

    /** Writes the file though it has no changes; false: not a text open in an editor, read-only, or it has changes. */
    @Messages({"# {0} - name of the file", "MSG_Saved={0} saved."})
    static boolean save(DataObject file) {
        EditorCookie editor = file.getLookup().lookup(EditorCookie.class);
        Document doc = editor == null ? null : editor.getDocument();
        if (doc == null || file.isModified() || !file.getPrimaryFile().canWrite() || !mark(doc, true)) {
            return false;
        }
        try {
            editor.saveDocument();
            StatusDisplayer.getDefault().setStatusText(Bundle.MSG_Saved(file.getNodeDelegate().getDisplayName()));
        } catch (UserQuestionException ex) { // newer on the disk: there is nothing of the user's to write over it
            LOG.log(Level.FINE, "Not saved, changed by another program: " + file, ex);
            mark(doc, false);
        } catch (IOException ex) { // stays modified, as after any save that failed
            Exceptions.printStackTrace(ex);
        }
        return true;
    }

    /**
     * Tells the editor that its document is modified, or no longer, the way the document does it while typing: NetBeans writes
     * nothing else, and only what was marked here is clean again after the save.
     */
    private static boolean mark(Document doc, boolean modified) {
        Object editor = doc.getProperty("modificationListener");
        if (!(editor instanceof VetoableChangeListener)) {
            return false;
        }
        try {
            ((VetoableChangeListener) editor).vetoableChange(new PropertyChangeEvent(doc, "modified", null, modified));
            return true;
        } catch (PropertyVetoException ex) {
            LOG.log(Level.FINE, "May not be changed: " + doc, ex);
            return false;
        }
    }
}
