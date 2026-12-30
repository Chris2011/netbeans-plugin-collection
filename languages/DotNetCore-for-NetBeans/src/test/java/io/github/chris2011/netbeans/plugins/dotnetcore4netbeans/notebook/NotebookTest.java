package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook.Notebook.Cell;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import javax.swing.text.DefaultStyledDocument;
import org.junit.Test;

public class NotebookTest {

    private static String template() throws IOException {
        try (InputStream stream = Notebook.class.getResourceAsStream("Notebook.ipynb")) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        }
    }

    @Test
    public void writesWhatItRead() throws IOException {
        assertEquals(template(), Notebook.parse(template()).toText());
        String other = "{\n \"cells\": [],\n \"metadata\": {\n  \"a\\\\b\": \"\u00e4\\u0001\\\"</x>\",\n  \"n\": 1.50\n },\n \"nbformat\": 4\n}\n";
        assertEquals("names, numbers and signs stay", other, Notebook.parse(other).toText());
    }

    @Test
    public void cells() throws IOException {
        Notebook notebook = Notebook.parse(template());
        Cell cell = notebook.cells().get(0);
        assertEquals("var words = new[] { \"Hello\", \"World\" };\nstring.Join(\", \", words)", cell.source());
        cell.setSource("a\n\nb\n");
        cell.setOutputs(3, "one\ntwo\n", "42", null);
        notebook.insert(1, null);
        notebook.cells().get(1).setType("markdown");
        Notebook again = Notebook.parse(notebook.toText());
        assertEquals("a\n\nb\n", again.cells().get(0).source());
        assertEquals("one\ntwo\n42", again.cells().get(0).text());
        assertEquals(3, again.cells().get(0).count());
        assertFalse(again.cells().get(0).failed() || again.cells().get(1).isCode());
        cell.setOutputs(4, "", null, "(1,1): CS0103: x\nmore");
        assertTrue(cell.failed());
        assertEquals("(1,1): CS0103: x\nmore", cell.text());
    }

    @Test
    public void outputsOfOtherPrograms() {
        Cell cell = Notebook.parse("{\"cells\":[{\"cell_type\":\"code\",\"source\":\"x\",\"outputs\":["
                + "{\"output_type\":\"display_data\",\"data\":{\"image/png\":\"AQID\\n\",\"text/plain\":\"<Figure>\"}},"
                + "{\"output_type\":\"error\",\"ename\":\"E\",\"evalue\":\"v\",\"traceback\":[\"\\u001b[31mred\\u001b[0m\"]}]}]}").cells().get(0);
        assertEquals("red", cell.text());
        assertEquals(3, cell.images().get(0).length);
    }

    @Test
    public void language() throws IOException {
        assertTrue(Notebook.parse(template()).isCSharp());
        assertTrue(Notebook.parse("{\"cells\":[]}").isCSharp());
        assertFalse(Notebook.parse("{\"cells\":[],\"metadata\":{\"kernelspec\":{\"name\":\"python3\",\"language\":\"python\"}}}").isCSharp());
    }

    @Test
    public void replacesOnlyTheDifference() throws Exception {
        for (String[] texts : new String[][]{{"abcd", "abXcd"}, {"aa", "aaa"}, {"abc", ""}, {"", "x"}, {"same", "same"}, {"aba", "a"}}) {
            DefaultStyledDocument document = new DefaultStyledDocument();
            document.insertString(0, texts[0], null);
            NotebookElement.replace(document, texts[1]);
            assertEquals(texts[1], document.getText(0, document.getLength()));
        }
    }

    @Test
    public void newCellsAreValid() throws IOException {
        Notebook notebook = Notebook.parse(template());
        notebook.insert(1, null);
        notebook.insert(0, notebook.cells().get(0));
        String text = notebook.toText();
        assertEquals("every cell has its own id", 3, text.lines().filter(l -> l.contains("\"id\"")).distinct().count());
        assertEquals(notebook.cells().get(0).source(), notebook.cells().get(1).source());
        notebook.cells().forEach(c -> c.setType("markdown"));
        assertFalse(notebook.toText().contains("outputs"));
        Notebook old = Notebook.parse("{\"cells\":[],\"nbformat\":4,\"nbformat_minor\":4}");
        old.insert(0, null);
        assertFalse("older files must not have one", old.toText().contains("\"id\""));
    }
}
