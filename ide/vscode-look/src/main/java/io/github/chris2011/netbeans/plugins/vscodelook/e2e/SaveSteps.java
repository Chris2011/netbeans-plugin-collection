package io.github.chris2011.netbeans.plugins.vscodelook.e2e;

import io.github.chris2011.netbeans.plugins.vscodelook.save.SaveUnchanged;
import io.github.chris2011.netbeans.plugins.vscodelook.settings.Settings;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.text.JTextComponent;
import org.netbeans.api.editor.EditorRegistry;
import org.openide.filesystems.FileChangeAdapter;
import org.openide.filesystems.FileEvent;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.windows.TopComponent;

/** Save without changes (SPEC.md 2zv). */
final class SaveSteps extends E2ESupport {

    private static void ctrlS(JTextComponent e) throws Exception {
        onEdt(() -> {
            e.dispatchEvent(new KeyEvent(e, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), InputEvent.CTRL_DOWN_MASK, KeyEvent.VK_S, (char) 19));
            return null;
        });
    }

    public Boolean unchanged() throws Exception {
        FileObject f = TabSteps.file("SaveUnchanged.txt", "same text\n");
        File disk = FileUtil.toFile(f);
        AtomicInteger changes = new AtomicInteger();
        f.addFileChangeListener(new FileChangeAdapter() {
            @Override
            public void fileChanged(FileEvent fe) {
                changes.incrementAndGet();
            }
        });
        ViewModeSteps.open(f);
        waitFor(() -> EditorRegistry.lastFocusedComponent() != null && EditorRegistry.lastFocusedComponent().getText().contains("same text"));
        JTextComponent e = onEdt(EditorRegistry::lastFocusedComponent);
        DataObject d = DataObject.find(f);
        long before = disk.lastModified();
        Thread.sleep(1100); // file systems with whole seconds
        onEdt(() -> {
            Settings.prefs().putBoolean(SaveUnchanged.KEY, false);
            return null;
        });
        ctrlS(e);
        Thread.sleep(500);
        boolean off = changes.get() == 0 && disk.lastModified() == before;
        onEdt(() -> {
            Settings.prefs().remove(SaveUnchanged.KEY);
            return null;
        });
        ctrlS(e);
        boolean first = waitFor(() -> changes.get() == 1);
        boolean touched = disk.lastModified() > before;
        ctrlS(e);
        boolean second = waitFor(() -> changes.get() == 2);
        boolean clean = !d.isModified() && "same text\n".equals(Files.readString(disk.toPath()));

        onEdt(() -> { // with changes NetBeans saves, once
            e.getDocument().insertString(0, "new ", null);
            return null;
        });
        boolean dirty = waitFor(d::isModified);
        ctrlS(e);
        boolean third = waitFor(() -> changes.get() >= 3 && !d.isModified());
        String text = Files.readString(disk.toPath());

        disk.setWritable(false);
        f.refresh();
        ctrlS(e);
        Thread.sleep(500);
        boolean readOnly = !d.isModified() && changes.get() == 3;
        disk.setWritable(true);
        f.refresh();

        onEdt(() -> TopComponent.getRegistry().getActivated().close());
        if (!off || !first || !touched || !second || !clean || !dirty || !third || !"new same text\n".equals(text) || !readOnly) {
            throw new AssertionError("switched off " + off + ", noticed " + first + ", time changed " + touched + ", again " + second + ", clean " + clean + ", changed " + dirty
                    + ", saved by NetBeans " + third + " [" + text + "], read-only left alone " + readOnly + ", events " + changes);
        }
        return true;
    }
}
