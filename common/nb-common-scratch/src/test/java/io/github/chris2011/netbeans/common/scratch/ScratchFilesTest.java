package io.github.chris2011.netbeans.common.scratch;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.openide.filesystems.FileUtil;

public class ScratchFilesTest {

    @Rule
    public final TemporaryFolder home = new TemporaryFolder();

    @Test
    public void eachFileGetsTheFirstFreeNumber() throws Exception {
        String before = System.setProperty("user.home", home.getRoot().getPath());
        try {
            ScratchLanguage pug = ScratchLanguage.matching("pug").get(0);
            File first = FileUtil.toFile(ScratchFiles.create(pug));
            assertEquals(new File(home.getRoot(), ".netbeans/scratches/Jade-Pug/scratch1.pug").getCanonicalFile(), first.getCanonicalFile());
            assertEquals("scratch2.pug", ScratchFiles.create(pug).getNameExt());
            FileUtil.toFileObject(first).delete();
            assertEquals("scratch1.pug", ScratchFiles.create(pug).getNameExt());
        } finally {
            System.setProperty("user.home", before);
        }
    }

    @Test
    public void filtersByNameOrExtension() {
        assertEquals(List.of("Java", "JavaScript", "JavaScript React"), ScratchLanguage.matching(" java").stream().map(ScratchLanguage::name).toList());
        assertEquals(List.of("Python"), ScratchLanguage.matching("py").stream().map(ScratchLanguage::name).toList());
        assertEquals(List.of(), ScratchLanguage.matching("nothing like it"));
        assertEquals(56, ScratchLanguage.matching("").size());
    }

    @Test
    public void showsWhatWasTyped() {
        assertEquals("<html>Type<b>Scr</b>ipt (.ts)", new ScratchLanguage("TypeScript", "ts").label("scr"));
        assertEquals("<html>C# (.cs)", new ScratchLanguage("C#", "cs").label(""));
    }
}
