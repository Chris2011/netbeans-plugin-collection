package io.github.chris2011.netbeans.plugins.vscodelook.untitled;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.io.File;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;

/** The names of untitled files, and how they are written. */
public class UntitledFileTest {

    @Test
    public void takesTheFirstFreeNumber() throws Exception {
        FileObject folder = FileUtil.createMemoryFileSystem().getRoot();
        FileObject one = UntitledFile.create(folder);
        assertEquals("Untitled-1", one.getName());
        assertEquals("Untitled-2", UntitledFile.create(folder).getName());
        one.delete();
        assertEquals("Untitled-1", UntitledFile.create(folder).getName());
    }

    @Test
    public void theUserSeesNoExtension() {
        assertEquals("Untitled-3", UntitledFile.name(new File("untitled", "Untitled-3." + UntitledFile.EXTENSION)));
        assertEquals("Main.java", UntitledFile.name(new File("Main.java")));
    }

    @Test
    public void onlyTheyAreAlwaysUtf8() throws Exception {
        FileObject folder = FileUtil.createMemoryFileSystem().getRoot();
        NewUntitledFile.Encoding encoding = new NewUntitledFile.Encoding();
        assertEquals(StandardCharsets.UTF_8, encoding.getEncoding(UntitledFile.create(folder)));
        assertNull(encoding.getEncoding(folder.createData("Main.java")));
    }
}
