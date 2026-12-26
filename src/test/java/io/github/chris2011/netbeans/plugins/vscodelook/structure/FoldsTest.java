package io.github.chris2011.netbeans.plugins.vscodelook.structure;

import java.util.Collection;
import java.util.stream.Collectors;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Folds and completion words of files, without NetBeans. */
public class FoldsTest {

    @Before
    public void grammars() {
        Assume.assumeTrue("no grammars for this machine", Grammars.of("A.java") != null);
    }

    /** Line of the start and of the end (from 1), and what is shown. */
    private static String folds(String name, String text) {
        return Folds.of(text, name).stream().map(f -> line(text, f.start()) + "-" + line(text, f.end()) + f.shown())
                .collect(Collectors.joining(" "));
    }

    private static long line(String text, int offset) {
        return text.substring(0, offset).chars().filter(c -> c == '\n').count() + 1;
    }

    @Test
    public void bracketsAndComments() {
        assertEquals("1-3/*...*/ 4-10{...} 5-9{...} 7-9{...}", folds("A.java",
                "/*\n * a\n */\nclass A {\n  void m() { if (a) {\n    x();\n  } else {\n    y();\n  } }\n}\n"));
        assertEquals("only the outer one of a line", "1-3(...)", folds("a.js", "run(() => {\n  x();\n});\n"));
        assertEquals("1-3... 4-9{...} 5-7{...}", folds("a.ps1",
                "<#\n a\n#>\nfunction Get-It {\n  $a = @{\n    k = 1\n  }\n  $a\n}\n"));
        assertEquals("one line", "", folds("A.java", "class A { void m() { } }\n"));
        assertEquals("not closed", "", folds("A.java", "class A {\n  void m() {\n"));
    }

    @Test
    public void languagesWithoutBrackets() {
        assertEquals("1-3... 2-3...", folds("a.py", "class A:\n    def m(self):\n        pass\n\nx = 1\n"));
        assertEquals("1-3... 2-3...", folds("a.yaml", "a:\n  b:\n    c: 1\nd: 2\n"));
        assertEquals("1-3... 5-7...", folds("a.html", "<div>\n  <p>a</p>\n</div>\n<b>x</b>\n<ul>\n<li>1</li>\n</ul>\n"));
        assertEquals("1-5... 3-5...", folds("a.md", "# A\n\n## B\n\ntext\n"));
        assertEquals("1-8... 4-6... 7-8... 9-10...", folds("a.diff",
                "diff --git a/x b/x\n--- a/x\n+++ b/x\n@@ -1 +1 @@\n-a\n+b\n@@ -9 +8,0 @@\n-c\ndiff --git a/y b/y\nBinary files a/y and b/y differ\n"));
        assertEquals("a script in it", "1-5... 2-4{...}", folds("a.html", "<script>\nfunction f() {\n  g();\n}\n</script>\n"));
    }

    private static String word(Collection<Words.Word> all, String text) {
        return all.stream().filter(w -> w.text().equals(text)).map(w -> w.kind() + w.detail()).collect(Collectors.joining("|"));
    }

    @Test
    public void words() {
        String text = "class Box {\n  int baseSize;\n  int area(int w) { return ba; }\n}\n";
        int at = text.indexOf("ba;");
        assertEquals(at, Words.start(text, at + 2, "Box.java"));
        Collection<Words.Word> all = Words.of(text, "Box.java", at);
        assertEquals("class", word(all, "Box"));
        assertTrue(word(all, "area"), word(all, "area").startsWith("method(int w)"));
        assertTrue(word(all, "baseSize"), word(all, "baseSize").startsWith("field"));
        assertEquals("keyword", word(all, "synchronized"));
        assertFalse("what is being typed", all.stream().anyMatch(w -> w.text().equals("ba")));
        assertEquals("a type of file nobody knows", "", word(Words.of("alpha beta", "a.xyz", 0), "beta"));
        String shell = "function Get-It { }\nGet-Item -Path x";
        assertEquals("function", word(Words.of(shell, "a.ps1", -1), "Get-It"));
        assertEquals(shell.indexOf("Get-Item"), Words.start(shell, shell.indexOf(" -Path"), "a.ps1"));
        assertEquals("not the dash of a parameter", shell.indexOf("Path"), Words.start(shell, shell.indexOf(" x"), "a.ps1"));
        assertTrue(Words.of(".main-box {}", "a.css", -1).stream().anyMatch(w -> w.text().equals("main-box")));
    }
}
