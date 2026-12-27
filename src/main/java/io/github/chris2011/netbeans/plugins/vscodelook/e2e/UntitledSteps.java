package io.github.chris2011.netbeans.plugins.vscodelook.e2e;

import io.github.chris2011.netbeans.plugins.vscodelook.language.LanguageMode;
import io.github.chris2011.netbeans.plugins.vscodelook.language.LanguagePicker;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Collectors;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.text.JTextComponent;
import org.openide.cookies.EditorCookie;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.loaders.SaveAsCapable;
import org.openide.modules.Places;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/** New Untitled File (SPEC.md 2zu). */
final class UntitledSteps extends E2ESupport {

    private static final String JAVA = "package demo;\n\npublic class Pasted {\n    private int size;\n}\n";
    private static final String JSON = "{\n  \"kept\": \"über den Neustart\"\n}\n";

    private static Window main() {
        return WindowManager.getDefault().getMainWindow();
    }

    private static File folder() {
        return new File(Places.getUserDirectory(), "untitled");
    }

    private static String files() {
        String[] names = folder().list();
        return names == null ? "" : Arrays.stream(names).sorted().collect(Collectors.joining(" "));
    }

    /** The open untitled files, by the names of their tabs. */
    private static TopComponent tab(String name) {
        return TopComponent.getRegistry().getOpened().stream().filter(t -> name.equals(t.getName())).findFirst().orElse(null);
    }

    /** By its shortcut's action, as the user does it. */
    private static JTextComponent make(String name) throws Exception {
        onEdt(() -> {
            FileUtil.getConfigObject("Shortcuts/DO-N.shadow", Action.class).actionPerformed(new ActionEvent(name, ActionEvent.ACTION_PERFORMED, ""));
            return null;
        });
        waitFor(() -> editor(name) != null);
        return onEdt(() -> editor(name));
    }

    /** Not the focused one: after a tab was closed that is another for a moment. */
    private static JTextComponent editor(String name) {
        TopComponent tab = tab(name);
        EditorCookie of = tab == null ? null : tab.getLookup().lookup(EditorCookie.class);
        return of == null || of.getOpenedPanes() == null ? null : of.getOpenedPanes()[0];
    }

    private static void paste(JTextComponent editor, String text) throws Exception {
        onEdt(() -> {
            editor.replaceSelection(text);
            return null;
        });
    }

    private static String mime(JTextComponent editor) throws Exception {
        return onEdt(() -> LanguageMode.mime(editor.getDocument()));
    }

    private static String onDisk(String name) throws Exception {
        File f = new File(folder(), name + ".vscodelook-untitled");
        return f.exists() ? Files.readString(f.toPath()).replace("\r\n", "\n") : "no file";
    }

    private static JDialog dialog() {
        return (JDialog) Arrays.stream(Window.getWindows()).filter(w -> w instanceof JDialog && w.isShowing() && ((JDialog) w).isModal())
                .findFirst().orElse(null);
    }

    public Boolean untitled() throws Exception {
        StringBuilder bad = new StringBuilder();
        JTextComponent editor = make("Untitled-1");
        paste(editor, JAVA);
        String found = waitForValue(() -> mime(editor), "text/x-java"::equals);
        String kept = waitForValue(() -> onDisk("Untitled-1"), JAVA::equals);
        DataObject file = onEdt(() -> tab("Untitled-1").getLookup().lookup(DataObject.class));
        Thread.sleep(700);
        snapshot(main(), "untitled-java.png");
        if (LanguageSteps.lineNumbers(editor) < 4) {
            bad.append("no line numbers; ");
        }
        if (!found.equals("text/x-java") || !kept.equals(JAVA) || file.isModified()) {
            bad.append("pasted: ").append(found).append(", on the disk [").append(kept).append("], changed ").append(file.isModified()).append("; ");
        }
        // the user knows better: the list, "markdown" typed, Enter; more Java does not change it back
        JPopupMenu popup = onEdt(() -> LanguagePicker.open(editor, null));
        onEdt(() -> {
            JTextField f = (JTextField) ToastSteps.named(popup, "language.filter");
            f.setText("json");
            f.dispatchEvent(new KeyEvent(f, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, '\n'));
            return null;
        });
        String chosen = mime(editor);
        paste(editor, JAVA);
        waitForValue(() -> onDisk("Untitled-1"), t -> t.length() > JAVA.length());
        Thread.sleep(700);
        if (chosen.equals("text/x-java") || !chosen.equals(mime(editor))) {
            bad.append("chosen: ").append(chosen).append(", then ").append(mime(editor)).append("; ");
        }
        // closing asks; then it is gone
        TopComponent tab = onEdt(() -> tab("Untitled-1"));
        java.awt.EventQueue.invokeLater(tab::close);
        waitFor(() -> dialog() != null);
        JDialog asks = onEdt(UntitledSteps::dialog);
        if (asks == null) {
            bad.append("closes without a question; ");
        } else {
            snapshot(asks, "untitled-close.png");
            onEdt(() -> {
                button(asks, "Don't Save").doClick();
                return null;
            });
        }
        String gone = waitForValue(() -> onDisk("Untitled-1"), "no file"::equals);
        // saved as a file: that one is open, the untitled one is gone; an empty one closes without a question
        paste(make("Untitled-1"), JAVA);
        DataObject second = onEdt(() -> tab("Untitled-1").getLookup().lookup(DataObject.class));
        FileObject to = FileUtil.toFileObject(projectB());
        onEdt(() -> {
            second.getLookup().lookup(SaveAsCapable.class).saveAs(to, "Pasted.java");
            return null;
        });
        boolean saved = waitFor(() -> tab("Pasted.java") != null && tab("Untitled-1") == null);
        String text = Files.readString(new File(projectB(), "Pasted.java").toPath()).replace("\r\n", "\n");
        make("Untitled-1");
        onEdt(() -> tab("Untitled-1").close());
        String left = waitForValue(UntitledSteps::files, ""::equals);
        onEdt(() -> tab("Pasted.java").close());
        to.getFileObject("Pasted.java").delete();
        if (!gone.equals("no file") || !saved || !text.equals(JAVA) || !left.isEmpty()) {
            bad.append("after Don't Save: ").append(gone).append(", saved ").append(saved).append(" [").append(text).append("], left ").append(left);
        }
        if (bad.length() > 0) {
            throw new AssertionError(bad.toString());
        }
        return true;
    }

    private static JButton button(java.awt.Container in, String text) {
        for (java.awt.Component c : in.getComponents()) {
            JButton b = c instanceof JButton && text.equals(((JButton) c).getText()) ? (JButton) c
                    : c instanceof java.awt.Container ? button((java.awt.Container) c, text) : null;
            if (b != null) {
                return b;
            }
        }
        return null;
    }

    /** The IDE ends right after the text was typed: nothing asks, nothing is lost. */
    public Boolean forNextStart() throws Exception {
        paste(make("Untitled-1"), JSON);
        return true;
    }

    public Boolean fromLastStart() throws Exception {
        waitFor(() -> tab("Untitled-1") != null);
        TopComponent tab = onEdt(() -> tab("Untitled-1"));
        if (tab == null) {
            throw new AssertionError("not open, files: " + files());
        }
        onEdt(() -> {
            tab.requestActive();
            return null;
        });
        String state = waitForValue(() -> onEdt(() -> {
            JTextComponent e = editor("Untitled-1");
            return e == null ? "no editor" : LanguageMode.mime(e.getDocument()) + " " + e.getText().replace("\r\n", "\n");
        }), t -> t.endsWith(JSON));
        snapshot(main(), "untitled-restart.png");
        if (!Objects.equals(state, "text/x-json " + JSON)) {
            throw new AssertionError(state);
        }
        return true;
    }
}
