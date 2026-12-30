package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class MarkdownTextTest {

    @Test
    public void formats() {
        assertEquals("<h1>Title</h1>\n<p>a <strong>b</strong></p>\n", MarkdownText.toHtml("# Title\n\na **b**"));
        assertTrue(MarkdownText.toHtml("|a|b|\n|-|-|\n|1|2|").contains("<table border"));
    }

    @Test
    public void onlyPicturesBesideTheNotebook() {
        assertTrue(MarkdownText.toHtml("![x](images/a b.png)\n![x](images/a.png)").contains("<img src=\"images/a.png\""));
        for (String url : new String[]{"http://example.com/a.png", "//example.com/a.png", "file:///c:/a.png", "\\\\\\\\host\\\\a.png", "/a.png"}) {
            String html = MarkdownText.toHtml("![pic](" + url + " \"title\")");
            assertFalse(html, html.contains("<img"));
        }
    }

    @Test
    public void htmlIsText() {
        for (String text : new String[]{"<object classid=\"javax.swing.JButton\"></object>", "a <img src=\"http://example.com/a.png\"> b"}) {
            String html = MarkdownText.toHtml(text);
            assertFalse(html, html.contains("<object") || html.contains("<img"));
        }
    }
}
