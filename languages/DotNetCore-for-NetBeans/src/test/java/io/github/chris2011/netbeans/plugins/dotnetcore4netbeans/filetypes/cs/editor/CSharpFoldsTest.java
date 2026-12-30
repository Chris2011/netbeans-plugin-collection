package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.editor;

import static org.junit.Assert.assertEquals;

import java.util.List;
import org.junit.Test;

public class CSharpFoldsTest {

    @Test
    public void blockFoldsUpToTheLineAboveItsBrace() {
        assertEquals(List.of("BLOCK:\n{\n}"), folds("class A\n{\n}"));
        assertEquals(List.of("BLOCK:{\n}"), folds("class A {\n}"));
        assertEquals(List.of(), folds("int A { get; set; }"));
    }

    @Test
    public void bracesInTextAreNoBlocks() {
        assertEquals(List.of("BLOCK:{\nvar a = \"{\\\"{\"; var b = @\"\\\"; var c = '{'; // {\n}"),
                folds("void A() {\nvar a = \"{\\\"{\"; var b = @\"\\\"; var c = '{'; // {\n}"));
        assertEquals(List.of("BLOCK:{\nvar a = \"\"\"\n { \" {\n\"\"\";\n}"), folds("void A() {\nvar a = \"\"\"\n { \" {\n\"\"\";\n}"));
        assertEquals(List.of("BLOCK:{\nvar a = @$\"{{\n\"\"\";\n}"), folds("void A() {\nvar a = @$\"{{\n\"\"\";\n}"));
    }

    @Test
    public void regionsNest() {
        assertEquals(List.of("REGION:#region B\n#endregion", "REGION:#region A\n#region B\n#endregion\n#endregion x"),
                folds("#region A\n#region B\n#endregion\n#endregion x\n"));
    }

    @Test
    public void commentsAndUsings() {
        assertEquals(List.of("COMMENT:/* a\n// b\n// c */", "COMMENT:// d\n  // e", "DOCUMENTATION:/// f\n/// g",
                "USINGS:using A;\nusing B;"),
                folds("/* a\n// b\n// c */\n// d\n  // e\n/// f\n/// g\nusing A;\nusing B;\nusing (var x = y)\n"));
    }

    @Test
    public void brokenCodeEnds() {
        for (String text : List.of("", "}", "{", "\"", "'\\", "/*", "@\"", "\"\"\"", "#region", "#endregion", "$\"{")) {
            folds(text);
        }
    }

    private static List<String> folds(String text) {
        return CSharpFolds.find(text).stream().map(r -> r.kind() + ":" + text.substring(r.start(), r.end())).toList();
    }
}
