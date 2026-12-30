package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.cli;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class MsBuildTest {

    private static final String OLD = "<Project ToolsVersion=\"15.0\" xmlns=\"http://schemas.microsoft.com/developer/msbuild/2003\">"
            + "<PropertyGroup><AssemblyName>Tool</AssemblyName></PropertyGroup></Project>";
    private static final String NEW = "<Project Sdk=\"Microsoft.NET.Sdk\"></Project>";

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    private File write(String path, String text) throws IOException {
        Path file = temp.getRoot().toPath().resolve(path);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, text).toFile();
    }

    @Test
    public void onlyOldProjectsNeedIt() throws IOException {
        assertTrue(MsBuild.isNeeded(write("Old/Old.csproj", OLD)));
        assertFalse(MsBuild.isNeeded(write("New/New.csproj", NEW)));
        assertFalse(MsBuild.isNeeded(write("New/Two.csproj", "<Project><Sdk Name=\"A\" /></Project>")));
        String line = "Project(\"{FAE04EC0}\") = \"A\", \"%s\", \"{1}\"\r\nEndProject\r\n";
        assertFalse(MsBuild.isNeeded(write("New.sln", line.formatted("New\\New.csproj") + line.formatted("Folder"))));
        assertTrue(MsBuild.isNeeded(write("Both.sln", line.formatted("New\\New.csproj") + line.formatted("Old\\Old.csproj"))));
    }

    @Test
    public void loadsThePackagesNextToTheSolution() throws IOException {
        write("App.sln", "");
        File project = write("Old/Old.csproj", OLD);
        List<String> line = MsBuild.command(new File("MSBuild.exe"), DotnetCommand.REBUILD, project).command();
        assertTrue(line.toString(), line.containsAll(List.of(project.getPath(), "/t:Rebuild", "/restore",
                "/p:SolutionDir=" + temp.getRoot().getPath() + "/")));
    }

    @Test
    public void findsTheProgramByItsAssemblyName() throws IOException {
        File project = write("Old/Old.csproj", OLD);
        assertNull(MsBuild.program(project));
        File program = write("Old/bin/Debug/Tool.exe", "");
        write("Old/bin/Debug/Other.exe", "");
        assertEquals(program.toPath(), MsBuild.program(project));
    }
}
