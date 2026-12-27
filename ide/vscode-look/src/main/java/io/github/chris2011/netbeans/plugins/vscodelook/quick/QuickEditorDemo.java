package io.github.chris2011.netbeans.plugins.vscodelook.quick;

import io.github.chris2011.netbeans.plugins.vscodelook.e2e.Gif;
import java.awt.Container;
import java.awt.EventQueue;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.nio.file.Path;
import javax.swing.JEditorPane;
import javax.swing.JList;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;
import org.netbeans.api.editor.fold.Fold;
import org.netbeans.api.editor.fold.FoldHierarchy;

/** The GIF of the Quick Editor for the README, from inside its own program: the arguments are the GIF, Fuzzy.java and two more files. */
public final class QuickEditorDemo {

    private static final Gif GIF = new Gif();
    private static QuickEditor editor;

    private QuickEditorDemo() {
    }

    public static void main(String[] args) throws Exception {
        try {
            record(args);
        } catch (Exception | Error ex) {
            ex.printStackTrace();
            System.exit(1);
        }
        System.exit(0);
    }

    private static void record(String[] args) throws Exception {
        QuickEditor.main(new String[] {args[1]});
        QuickEditorProbe.check("window", () -> {
            for (Window w : Window.getWindows()) {
                editor = w instanceof QuickEditor && w.isShowing() ? (QuickEditor) w : editor;
            }
            return editor != null;
        });
        JEditorPane text = editor.selected().text;
        FoldHierarchy folds = FoldHierarchy.get(text);
        colored();
        QuickEditorProbe.check("folds", () -> longest(folds.getRootFold()) != null);
        frame(2200);

        Fold method = longest(longest(folds.getRootFold()));
        EventQueue.invokeLater(() -> folds.collapse(method));
        frame(1800);
        EventQueue.invokeLater(() -> folds.expand(method));
        Thread.sleep(500);

        String before = QuickCode.text(text.getDocument());
        String line = "int tn = textLower.length();";
        EventQueue.invokeAndWait(() -> text.setCaretPosition(before.indexOf(line) + line.length()));
        EventQueue.invokeAndWait(() -> { // room for the list
            try {
                Rectangle at = text.modelToView2D(text.getCaretPosition()).getBounds();
                ((JViewport) SwingUtilities.getAncestorOfClass(JViewport.class, text)).setViewPosition(new Point(0, at.y - 3 * at.height));
            } catch (BadLocationException ex) {
                throw new IllegalStateException(ex);
            }
        });
        QuickEditorProbe.type(text, "\nint first = s");        QuickEditorProbe.press(text, KeyEvent.VK_SPACE, InputEvent.CTRL_DOWN_MASK, ' ');
        QuickEditorProbe.check("completion", QuickEditorDemo::completes);
        frame(2400);
        QuickEditorProbe.press(text, KeyEvent.VK_ENTER, 0, '\n');
        QuickEditorProbe.type(text, "(null, null, null, null);");
        frame(1800);

        for (int i = 2; i < args.length; i++) { // in the same window
            Path file = Path.of(args[i]);
            EventQueue.invokeLater(() -> editor.open(file));
            QuickEditorProbe.check("tab", () -> editor.selected().file.path.equals(file));
            colored();
            frame(2200);
        }
        QuickEditorProbe.press(editor.selected().text, KeyEvent.VK_F, InputEvent.CTRL_DOWN_MASK, 'f');
        QuickEditorProbe.check("find bar", () -> QuickEditorProbe.find(editor, "SearchBar") != null);
        EventQueue.invokeAndWait(() -> field((Container) QuickEditorProbe.find(editor, "SearchBar")).setText("version"));
        frame(2600);
        GIF.write(new File(args[0]));
    }

    /** The list is there, with more than the text that asks to wait. */
    private static boolean completes() {
        for (Window w : Window.getWindows()) {
            java.awt.Component c = w.isShowing() ? QuickEditorProbe.find(w, "CompletionJList") : null;
            if (c instanceof JList && c.isShowing() && ((JList<?>) c).getModel().getSize() > 0
                    && !(((JList<?>) c).getModel().getElementAt(0) instanceof String)) {
                return true;
            }
        }
        return false;
    }

    /** They come from another thread. */
    private static void colored() throws Exception {
        Thread.sleep(1500);
    }

    private static void frame(int holdMs) throws Exception {
        Thread.sleep(900); // the outline is painted in parts
        EventQueue.invokeAndWait(() -> GIF.add(QuickEditorProbe.picture(editor), holdMs));
    }

    private static Fold longest(Fold in) {
        Fold longest = null;
        for (int i = 0; i < in.getFoldCount(); i++) {
            Fold f = in.getFold(i);
            longest = longest == null || length(f) > length(longest) ? f : longest;
        }
        return longest;
    }

    private static int length(Fold f) {
        return f.getEndOffset() - f.getStartOffset();
    }

    private static JTextComponent field(Container in) {
        for (java.awt.Component c : in.getComponents()) {
            JTextComponent f = c instanceof JTextComponent ? (JTextComponent) c : c instanceof Container ? field((Container) c) : null;
            if (f != null) {
                return f;
            }
        }
        return null;
    }
}