package io.github.chris2011.netbeans.plugins.vscodelook.outline;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.function.IntSupplier;
import javax.swing.JComponent;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.Element;
import javax.swing.text.JTextComponent;
import javax.swing.text.StyleConstants;
import org.netbeans.api.editor.mimelookup.MimeLookup;
import org.netbeans.api.editor.settings.FontColorNames;
import org.netbeans.api.editor.settings.FontColorSettings;

/** The part of the file at the mouse with its line numbers, painted by the editor itself. The mouse goes through it. */
final class OutlinePreview extends JComponent {

    /** Beside the line numbers. */
    private static final int GAP = 8;

    private final JTextComponent editor;
    private final IntSupplier line;

    /** @param line the one in the middle */
    OutlinePreview(JTextComponent editor, IntSupplier line) {
        this.editor = editor;
        this.line = line;
    }

    @Override
    public boolean contains(int x, int y) {
        return false;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setColor(editor.getBackground());
        g.fillRect(0, 0, getWidth(), getHeight());
        Document document = editor.getDocument();
        document.render(() -> {
            try {
                Element root = document.getDefaultRootElement();
                int middle = Math.min(line.getAsInt(), root.getElementCount() - 1);
                Rectangle at = editor.modelToView2D(root.getElement(middle).getStartOffset()).getBounds();
                int top = Math.max(0, Math.min(editor.getHeight() - getHeight(), at.y + at.height / 2 - getHeight() / 2));
                int numbers = numbers(g, root, top);
                g.translate(numbers, -top);
                g.clipRect(0, top, getWidth() - numbers, getHeight());
                EditorColors.paintEditor(editor, g);
            } catch (BadLocationException | NullPointerException ex) {
                // the text changed just now, or is not laid out yet
            }
        });
        g.dispose();
        Color fg = editor.getForeground();
        g0.setColor(new Color(fg.getRed(), fg.getGreen(), fg.getBlue(), 70));
        g0.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
    }

    /** The line numbers beside the text; {@code top}: what of the editor is at the upper edge. Returns their width. */
    private int numbers(Graphics2D g, Element root, int top) throws BadLocationException {
        Object zoom = editor.getClientProperty("text-zoom"); // of the editor, in points
        Font font = editor.getFont();
        g.setFont(zoom instanceof Integer ? font.deriveFont(Math.max(2f, font.getSize2D() + (Integer) zoom)) : font);
        FontMetrics fm = g.getFontMetrics();
        int right = GAP + fm.stringWidth(String.valueOf(root.getElementCount()));
        FontColorSettings colors = MimeLookup.getLookup(String.valueOf(editor.getDocument().getProperty("mimeType"))).lookup(FontColorSettings.class);
        AttributeSet a = colors == null ? null : colors.getFontColors(FontColorNames.LINE_NUMBER_COLORING);
        Object c = a == null ? null : a.getAttribute(StyleConstants.Foreground);
        Color fg = editor.getForeground();
        g.setColor(c instanceof Color ? (Color) c : new Color(fg.getRed(), fg.getGreen(), fg.getBlue(), 128));
        for (int y = top; y < Math.min(top + getHeight(), editor.getHeight());) {
            int at = editor.viewToModel2D(new Point(0, y));
            int line = root.getElementIndex(at);
            Rectangle row = editor.modelToView2D(at).getBounds();
            if (at == root.getElement(line).getStartOffset()) { // else the rest of a wrapped line
                String number = String.valueOf(line + 1);
                g.drawString(number, right - fm.stringWidth(number), row.y - top + (row.height - fm.getHeight()) / 2 + fm.getAscent());
            }
            y = Math.max(y + 1, row.y + row.height); // a closed fold is one row
        }
        return right + GAP;
    }
}
