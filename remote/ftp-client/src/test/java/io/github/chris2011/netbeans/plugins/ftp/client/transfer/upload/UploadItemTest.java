package io.github.chris2011.netbeans.plugins.ftp.client.transfer.upload;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.Before;
import org.junit.Test;

public class UploadItemTest {

    private Path local;

    @Before
    public void setUp() throws Exception {
        local = Files.createTempDirectory("upload-test");
        Path project = Files.createDirectories(local.resolve("project"));
        Files.writeString(project.resolve("done.txt"), "12345");
        Files.writeString(project.resolve("partial.bin"), "1234567890");
        Files.writeString(project.resolve("new.txt"), "x");
        Path sub = Files.createDirectories(project.resolve("sub"));
        Files.writeString(sub.resolve("deep.txt"), "deep");
    }

    private static FtpFile remoteFile(String dir, String name, long size) {
        return new FtpFile(name, dir + "/" + name, false, size, LocalDateTime.now());
    }

    private static UploadItem child(UploadItem parent, String name) {
        return parent.children().stream().filter(i -> i.name.equals(name)).findFirst().orElseThrow();
    }

    @Test
    public void statusAndDefaultSelection() {
        UploadItem root = UploadItem.createRoot("/www", List.of(local.resolve("project").toFile()));
        UploadItem project = root.children().get(0);
        project.applyRemote(new FtpFile("project", "/www/project", true, 0, LocalDateTime.now()));
        root.compared = true;
        assertTrue(project.remoteExists);
        assertEquals(UploadItem.Status.CHECKING, project.status);

        // remote: done.txt complete, partial.bin half, new.txt and sub missing
        child(project, "done.txt").applyRemote(remoteFile("/www/project", "done.txt", 5));
        child(project, "partial.bin").applyRemote(remoteFile("/www/project", "partial.bin", 4));
        child(project, "new.txt").applyRemote(null);
        child(project, "sub").applyRemote(null);
        project.compared = true;

        assertEquals(UploadItem.Status.COMPLETE, child(project, "done.txt").status);
        assertFalse(child(project, "done.txt").selected);
        assertEquals(UploadItem.Status.INCOMPLETE, child(project, "partial.bin").status);
        assertTrue(child(project, "partial.bin").selected);
        assertEquals(4, child(project, "partial.bin").remoteSize);
        assertEquals(UploadItem.Status.MISSING, child(project, "new.txt").status);
        assertTrue(child(project, "new.txt").selected);

        // children of a missing folder are missing without any server request
        UploadItem sub = child(project, "sub");
        assertEquals(UploadItem.Status.MISSING, sub.status);
        UploadItem deep = sub.children().get(0);
        assertEquals(UploadItem.Status.MISSING, deep.status);
        assertTrue(deep.selected);

        assertTrue(project.recomputeDirectoryStatus());
        assertEquals(UploadItem.Status.INCOMPLETE, project.status);
    }

    @Test
    public void completeFolderIsDeselected() {
        UploadItem root = UploadItem.createRoot("/www", List.of(local.resolve("project").resolve("sub").toFile()));
        UploadItem sub = root.children().get(0);
        sub.applyRemote(new FtpFile("sub", "/www/sub", true, 0, LocalDateTime.now()));
        child(sub, "deep.txt").applyRemote(remoteFile("/www/sub", "deep.txt", 4));
        sub.compared = true;
        sub.recomputeDirectoryStatus();
        assertEquals(UploadItem.Status.COMPLETE, sub.status);
        assertFalse(sub.selected);
    }

    @Test
    public void userToggleOverridesDefaults() {
        UploadItem root = UploadItem.createRoot("/www", List.of(local.resolve("project").toFile()));
        UploadItem project = root.children().get(0);
        project.applyRemote(null);
        project.setSelectedByUser(false);
        for (UploadItem kid : project.children()) {
            assertFalse(kid.name, kid.selected);
        }
        project.setSelectedByUser(true);
        for (UploadItem kid : project.children()) {
            assertTrue(kid.name, kid.selected);
        }
    }

    @Test
    public void fileVersusFolderConflict() {
        File file = local.resolve("project").resolve("new.txt").toFile();
        UploadItem root = UploadItem.createRoot("/www", List.of(file));
        UploadItem item = root.children().get(0);
        item.applyRemote(new FtpFile("new.txt", "/www/new.txt", true, 0, LocalDateTime.now()));
        assertEquals(UploadItem.Status.DIFFERENT, item.status);
        assertFalse(item.selected);
    }
}
