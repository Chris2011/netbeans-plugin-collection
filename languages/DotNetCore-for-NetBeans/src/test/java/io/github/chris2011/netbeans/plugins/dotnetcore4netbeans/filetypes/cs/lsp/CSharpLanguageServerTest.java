package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.lsp;

import java.io.File;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class CSharpLanguageServerTest {

    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void takesTheNearestSolutionAbove() throws Exception {
        File project = folder.newFolder("all", "src", "App");
        folder.newFile("Outer.sln");
        File near = folder.newFile("all/Near.slnx");
        assertEquals(near, CSharpLanguageServer.solution(project));
    }

    @Test
    public void eachSdkGetsAServerThatRunsOnIt() {
        assertEquals("0.20.0", CSharpServerInstallation.version(9));
        assertNull(CSharpServerInstallation.version(11));
    }
}
