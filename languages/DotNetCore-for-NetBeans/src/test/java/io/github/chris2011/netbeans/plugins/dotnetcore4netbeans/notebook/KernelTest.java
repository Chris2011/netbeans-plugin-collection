package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables.DotnetSdk;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables.HelperProgram;
import java.io.IOException;
import org.json.JSONObject;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The real session, needs a .NET SDK. */
public class KernelTest {

    @ClassRule
    public static final TemporaryFolder TEMP = new TemporaryFolder();
    private static HelperProgram kernel;
    private final StringBuilder printed = new StringBuilder();

    @BeforeClass
    public static void start() {
        assumeTrue(DotnetSdk.newest() >= 8);
        kernel = new HelperProgram(new HelperProgram.Kind(NotebookRunner.class, NotebookRunner.SOURCES, "", TEMP.getRoot()), null, "dotnet");
    }

    @AfterClass
    public static void stop() {
        if (kernel != null) {
            kernel.close();
        }
    }

    private String run(String code) throws IOException {
        JSONObject answer = kernel.ask(new JSONObject().put("code", code), printed::append);
        return answer.has("error") && !answer.isNull("error") ? "error " + answer.getString("error") : answer.optString("result", null);
    }

    @Test
    public void cellsShareOneSession() throws IOException {
        assertEquals(null, run("var x = 40; int Twice(int a) => a * 2;"));
        assertEquals("42", run("x + 2"));
        assertEquals("80", run("Twice(x)"));
        assertEquals(null, run("using System.Diagnostics; // nothing to run"));
        assertEquals("True", run("Stopwatch.StartNew().IsRunning"));
        assertEquals("[2, 4]", run("new[] { 1, 2 }.Select(Twice)"));
        assertEquals("done", run("await Task.Delay(1); \"done\""));
    }

    @Test
    public void outputAndErrors() throws IOException {
        assertEquals(null, run("Console.WriteLine(\"\u00e4\"); Display(new[] { 1 });"));
        assertEquals("\u00e4\n[1]\n", printed.toString().replace("\r", ""));
        String wrong = run("\nnope");
        assertTrue(wrong, wrong.startsWith("error (2,1): CS0103"));
        String thrown = run("int Fail() => throw new InvalidOperationException(\"bad\");\nFail();");
        assertTrue(thrown, thrown.startsWith("error System.InvalidOperationException: bad\n") && thrown.contains("cell:line 1"));
        assertTrue(run("#r \"nowhere.dll\"").startsWith("error (1,1): CS0006"));
        assertEquals("the session goes on", "1", run("1"));
    }
}
