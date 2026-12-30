package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.nuget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.List;
import org.junit.Test;

public class NuGetCliTest {

    private static String search(String packages) {
        return "{'version':2,'problems':[],'searchResult':[{'sourceName':'a','packages':[" + packages + "]},"
                + "{'sourceName':'b','packages':[{'id':'serilog','latestVersion':'1.0.0'}]}]}";
    }

    @Test
    public void searchKeepsTheFirstSource() {
        List<NuGetPackage> found = NuGetCli.parseSearch(search("{'id':'Serilog','latestVersion':'4.4.2',"
                + "'totalDownloads':3901848823,'owners':'serilog','description':'Logging'}"));
        assertEquals(List.of(new NuGetPackage("Serilog", null, "4.4.2", "Logging", "serilog", 3901848823L)), found);
    }

    @Test
    public void versionsStartWithTheNewest() {
        assertEquals(List.of("2.0.0", "1.0.0"), NuGetCli.parseVersions("{'searchResult':[{'packages':["
                + "{'id':'A','version':'1.0.0'},{'id':'A','version':'2.0.0'}]}]}"));
    }

    @Test
    public void outdatedOncePerPackage() {
        String framework = "{'topLevelPackages':[{'id':'A','requestedVersion':'1.0','resolvedVersion':'1.0.0','latestVersion':'2.0.0'}]}";
        assertEquals(List.of(new NuGetPackage("A", "1.0.0", "2.0.0", "", "", 0)), NuGetCli.parseOutdated(
                "{'projects':[{'path':'p','frameworks':[" + framework + "," + framework + "]}]}"));
        assertEquals(List.of(), NuGetCli.parseOutdated("{'projects':[{'path':'p'}]}"));
    }

    @Test
    public void problemsBecomeTheMessage() {
        String answer = "{'problems':[{'level':'error','text':'No assets file'}],'projects':[]}";
        assertEquals("No assets file",
                assertThrows(IllegalStateException.class, () -> NuGetCli.parseOutdated(answer)).getMessage());
    }

    @Test
    public void textsOfThePackagesStayText() {
        String html = PackageRenderer.html(new NuGetPackage("A", "1", "2", "<img src=x>", "", 0));
        assertEquals("<html><b>A</b>&nbsp; 1 \u2192 2<br>&lt;img src=x&gt;", html);
    }
}
