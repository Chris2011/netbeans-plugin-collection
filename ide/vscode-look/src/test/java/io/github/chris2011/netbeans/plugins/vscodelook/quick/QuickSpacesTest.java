package io.github.chris2011.netbeans.plugins.vscodelook.quick;

import java.util.NoSuchElementException;
import javax.swing.text.Document;
import javax.swing.text.PlainDocument;
import javax.swing.text.StyleConstants;
import org.junit.Test;
import org.netbeans.spi.editor.highlighting.HighlightsSequence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;

public class QuickSpacesTest {

    private static String spaces(String text, int from, int to) throws Exception {
        Document doc = new PlainDocument();
        doc.insertString(0, text, null);
        StringBuilder out = new StringBuilder();
        HighlightsSequence s = new QuickSpaces(doc, "text/plain").getHighlights(from, to);
        assertThrows(NoSuchElementException.class, s::getStartOffset);
        while (s.moveNext()) {
            assertNotNull(s.getAttributes().getAttribute(StyleConstants.Foreground));
            out.append(s.getStartOffset()).append('-').append(s.getEndOffset()).append(' ');
        }
        assertThrows(NoSuchElementException.class, s::getEndOffset);
        return out.toString().trim();
    }

    @Test
    public void spacesTabsAndLineEnds() throws Exception {
        assertEquals("1-3 4-7 8-9", spaces("a  b\n\t c", 0, Integer.MAX_VALUE)); // the last one is the end of the document
        assertEquals("2-3 4-5", spaces("a  b\n\t c", 2, 5));
        assertEquals("", spaces("abc", 0, 3));
    }
}
