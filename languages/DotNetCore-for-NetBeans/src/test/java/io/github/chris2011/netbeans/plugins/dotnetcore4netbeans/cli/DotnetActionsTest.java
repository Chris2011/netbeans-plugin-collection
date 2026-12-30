package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.cli;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.regex.Matcher;
import org.junit.Test;

public class DotnetActionsTest {

    @Test
    public void commandsNameTheirTarget() {
        assertEquals(List.of("build", "A.csproj"), DotnetCommand.BUILD.arguments("A.csproj"));
        assertEquals(List.of("build", "A.sln", "--no-incremental"), DotnetCommand.REBUILD.arguments("A.sln"));
        assertEquals(List.of("run", "--project", "A.csproj"), DotnetCommand.RUN.arguments("A.csproj"));
        assertEquals("Restore Packages", DotnetCommand.RESTORE.title());
    }

    @Test
    public void onlyProgramsRun() {
        assertTrue(DotnetActions.isRunnable("<Project Sdk=\"Microsoft.NET.Sdk\"><OutputType>WinExe</OutputType>"));
        assertTrue(DotnetActions.isRunnable("<Project Sdk=\"Microsoft.NET.Sdk.Web\">"));
        assertFalse(DotnetActions.isRunnable("<Project Sdk=\"Microsoft.NET.Sdk\"><OutputType>Library</OutputType>"));
    }

    @Test
    public void errorsLinkToTheSource() {
        Matcher m = DotnetRun.PROBLEM.matcher("C:\\a (b)\\Program.cs(5,16): error CS0029: Cannot convert [C:\\a\\A.csproj]");
        assertTrue(m.matches());
        assertEquals("C:\\a (b)\\Program.cs", m.group(1));
        assertEquals("5", m.group(2));
        assertFalse(DotnetRun.PROBLEM.matcher("Build succeeded in 1,2s").matches());
    }
}
