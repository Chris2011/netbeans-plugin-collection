package io.github.chris2011.netbeans.minifierbeans.util.source.minify;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

/** What "Minify Web Resources" does with each file of a folder. */
public class MinifyUtilTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void minifiesFilesInACyrillicFolder() throws Exception {
        assertEquals("var gruss=\"\\u041f\\u0440\\u0438\\u0432\\u0435\\u0442\";", minify("js", "text/javascript", "var gruss = \"Привет\";\n"));
        assertEquals("a{content:\"Привет\"}", minify("css", "text/css", "a {\n  content: \"Привет\";\n}\n"));
        assertEquals("<p>Привет</p>", minify("html", "text/html", "<p>Привет</p>\n"));
        assertEquals("<a>Привет</a>", minify("xml", "text/xml-mime", "<a>Привет</a>\n"));
        assertEquals("{\"a\":\"Привет\"}", minify("json", "text/x-json", "{ \"a\": \"Привет\" }\n"));
    }

    @Test
    public void minifiesAFileInPlace() throws Exception {
        File file = folder.newFile("a.css");
        Files.writeString(file.toPath(), "a {\n  color: red;\n}\n");
        new MinifyUtil().compress(file.getPath(), "text/css", file.getPath());
        assertEquals("a{color:red}", Files.readString(file.toPath()).strip());
    }

    @Test
    public void keepsAScriptItCannotRead() throws Exception {
        File file = folder.newFile("a.js");
        Files.writeString(file.toPath(), "var a = b?.c;");
        assertThrows(IOException.class, () -> new MinifyUtil().compress(file.getPath(), "text/javascript", file.getPath()));
        assertEquals("var a = b?.c;", Files.readString(file.toPath()));
    }

    private String minify(String extension, String mimeType, String content) throws Exception {
        File project = new File(folder.getRoot(), "Проекты/мой сайт");
        project.mkdirs();
        File input = new File(project, "файл." + extension);
        File output = new File(project, "файл.min." + extension);
        Files.writeString(input.toPath(), content);
        new MinifyUtil().compress(input.getPath(), mimeType, output.getPath());
        return Files.readString(output.toPath()).strip();
    }
}
