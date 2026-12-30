package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.editor;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CSharpIndentTaskTest {

    @Test
    public void followsTheLineAbove() {
        assertEquals(4, CSharpIndentTask.indent("    int a;", 4, "", 4));
        assertEquals(8, CSharpIndentTask.indent("    {", 4, "", 4));
        assertEquals(8, CSharpIndentTask.indent("    if (a) { // why", 4, "", 4));
        assertEquals(8, CSharpIndentTask.indent("    case 1:", 4, "", 4));
        assertEquals(4, CSharpIndentTask.indent("    {", 4, "}", 4));
        assertEquals(4, CSharpIndentTask.indent("        a();", 8, "}", 4));
        assertEquals(0, CSharpIndentTask.indent("", 0, "}", 4));
    }
}
