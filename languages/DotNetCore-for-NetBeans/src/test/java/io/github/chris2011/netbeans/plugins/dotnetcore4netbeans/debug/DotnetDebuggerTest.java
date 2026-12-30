package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.debug;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class DotnetDebuggerTest {

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    private Path program(String path, long time) throws IOException {
        Path dll = temp.getRoot().toPath().resolve(path);
        Files.createDirectories(dll.getParent());
        Files.writeString(dll, "");
        Files.writeString(Path.of(dll.toString().replace(".dll", ".runtimeconfig.json")), "{}");
        dll.toFile().setLastModified(time);
        return dll;
    }

    @Test
    public void takesTheLastBuildOfTheProject() throws IOException {
        Path root = temp.getRoot().toPath();
        assertNull(DotnetDebugger.program(root, "App"));
        program("bin/Debug/net8.0/App.dll", 1_000_000);
        Path newest = program("bin/Debug/net9.0/App.dll", 2_000_000);
        program("bin/Debug/net9.0/Tool.dll", 3_000_000);
        Files.writeString(root.resolve("bin/Debug/net9.0/Library.dll"), "");
        assertEquals(newest, DotnetDebugger.program(root, "App"));
        assertEquals("another assembly name", "Tool.dll", DotnetDebugger.program(root, "Other").getFileName().toString());
    }

    @Test
    public void environmentComesFromTheProfileOfTheProject() {
        assertEquals(Map.of("ASPNETCORE_URLS", "http://localhost:5000", "ASPNETCORE_ENVIRONMENT", "Development"),
                LaunchSettings.parse("{'profiles':{'IIS':{'commandName':'IISExpress'},'http':{'commandName':'Project',"
                        + "'applicationUrl':'http://localhost:5000','environmentVariables':{'ASPNETCORE_ENVIRONMENT':'Development'}}}}"));
        assertEquals(Map.of(), LaunchSettings.parse("{}"));
    }

    @Test
    public void pathsForWindowsWithTheNewLength() throws IOException {
        ByteArrayOutputStream sent = new ByteArrayOutputStream();
        OutputStream out = new WindowsPaths(sent);
        String body = "{\"source\":{\"path\":\"/C:/\u00e4/A.cs\"}}";
        out.write("Content-Length: 34\r\n\r\n".getBytes(StandardCharsets.UTF_8));
        out.write(body.getBytes(StandardCharsets.UTF_8));
        out.flush();
        String expected = "{\"source\":{\"path\":\"C:\\\\\u00e4\\\\A.cs\"}}";
        assertEquals("Content-Length: " + expected.getBytes(StandardCharsets.UTF_8).length + "\r\n\r\n" + expected,
                sent.toString(StandardCharsets.UTF_8));
    }

    @Test
    public void debuggerForEachSystem() {
        assertTrue(NetCoreDbg.download("Windows 11", "amd64").file().endsWith("win64.zip"));
        assertTrue(NetCoreDbg.download("Mac OS X", "aarch64").file().endsWith("osx-arm64.zip"));
        assertTrue(NetCoreDbg.download("Linux", "amd64").file().endsWith("linux-amd64.tar.gz"));
        assertNull(NetCoreDbg.download("AIX", "ppc"));
    }

    @Test
    public void anotherFileIsNotUnpacked() throws IOException {
        File archive = temp.newFile();
        assertThrows(IOException.class, () -> NetCoreDbg.unpack(archive.toPath(), "00", temp.getRoot()));
    }
}
