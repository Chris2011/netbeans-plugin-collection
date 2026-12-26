package io.github.chris2011.netbeans.plugins.vscodelook.quick;

import io.github.chris2011.netbeans.plugins.vscodelook.common.Colors;
import java.awt.Color;
import java.util.NoSuchElementException;
import javax.swing.text.AttributeSet;
import javax.swing.text.Document;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import org.netbeans.api.editor.mimelookup.MimeLookup;
import org.netbeans.api.editor.settings.FontColorSettings;
import org.netbeans.lib.editor.util.swing.DocumentUtilities;
import org.netbeans.spi.editor.highlighting.HighlightsSequence;
import org.netbeans.spi.editor.highlighting.support.AbstractHighlightsContainer;

/**
 * The marks of spaces, tabs and line ends in the pale color the theme has for them, as in the IDE. Found while the editor
 * asks for a part of the text, so they are never seen in another color, in no language.
 */
final class QuickSpaces extends AbstractHighlightsContainer {

    private final Document doc;
    private final AttributeSet color;

    QuickSpaces(Document doc, String mime) {
        this.doc = doc;
        FontColorSettings theme = MimeLookup.getLookup(mime).lookup(FontColorSettings.class);
        AttributeSet a = theme == null ? null : theme.getTokenFontColors("whitespace");
        Object c = a == null ? null : a.getAttribute(StyleConstants.Foreground);
        SimpleAttributeSet own = new SimpleAttributeSet();
        StyleConstants.setForeground(own, c instanceof Color ? (Color) c : new Color(Colors.isDark() ? 0x3B3B3B : 0xD3D3D3));
        color = own;
    }

    @Override
    public HighlightsSequence getHighlights(int startOffset, int endOffset) {
        CharSequence text = DocumentUtilities.getText(doc);
        return new HighlightsSequence() {
            private int from = -1;
            private int to = startOffset;

            @Override
            public boolean moveNext() {
                int end = Math.min(endOffset, text.length());
                from = to;
                while (from < end && !Character.isWhitespace(text.charAt(from))) {
                    from++;
                }
                to = from;
                while (to < end && Character.isWhitespace(text.charAt(to))) {
                    to++;
                }
                return from < to;
            }

            @Override
            public int getStartOffset() {
                return check(from);
            }

            @Override
            public int getEndOffset() {
                return check(to);
            }

            @Override
            public AttributeSet getAttributes() {
                check(0);
                return color;
            }

            private int check(int offset) {
                if (from < 0 || from >= to) {
                    throw new NoSuchElementException();
                }
                return offset;
            }
        };
    }
}
