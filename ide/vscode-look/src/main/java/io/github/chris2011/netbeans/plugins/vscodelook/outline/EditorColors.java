package io.github.chris2011.netbeans.plugins.vscodelook.outline;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.text.JTextComponent;

/** Lets an editor paint its text into {@link TextColors}, to know the color of each character. */
final class EditorColors {

    private EditorColors() {
    }

    /**
     * Writes the colors the editor paints its text with between two heights to {@code source}; true: there were others.
     * On the EDT. {@code current}: the source is still the text of the editor, asked in a read lock.
     */
    static boolean ask(JTextComponent editor, OutlineText.Source source, int y, int height, BooleanSupplier current) {
        Graphics real = source.colors == null ? null : editor.getGraphics();
        if (real == null) {
            return false;
        }
        boolean[] changed = {false};
        List<TextColors.Run> runs = new ArrayList<>();
        editor.getDocument().render(() -> {
            if (!current.getAsBoolean()) {
                return;
            }
            try {
                paintEditor(editor, new TextColors((Graphics2D) real, new Rectangle(0, y, editor.getWidth(), height), runs));
            } catch (RuntimeException ex) { // e.g. a TextMate grammar of NetBeans with a pattern its regex library refuses
                Logger.getLogger(EditorColors.class.getName()).log(Level.FINE, "No colors of the editor", ex);
                runs.clear();
            }
            for (TextColors.Run r : runs) {
                int from = editor.viewToModel2D(new Point2D.Double(r.from + 0.5, r.y));
                int to = Math.min(source.colors.length, editor.viewToModel2D(new Point2D.Double(r.to - 0.5, r.y)));
                int end = source.all.indexOf('\n', Math.max(0, from));
                if (from < 0 || end >= 0 && end < to) { // a closed fold: the text in it has its own colors
                    continue;
                }
                for (int i = from; i < to; i++) {
                    changed[0] |= source.colors[i] != r.rgb && source.all.charAt(i) > ' ';
                    source.colors[i] = r.rgb;
                }
            }
        });
        real.dispose();
        return changed[0];
    }

    /** Only the text, without caret and selection handling of the component. In a read lock, on the EDT. */
    static void paintEditor(JTextComponent editor, Graphics2D g) {
        Insets i = editor.getInsets();
        editor.getUI().getRootView(editor).paint(g,
                new Rectangle(i.left, i.top, editor.getWidth() - i.left - i.right, editor.getHeight() - i.top - i.bottom));
    }
}
