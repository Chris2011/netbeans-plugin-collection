package io.github.chris2011.netbeans.plugins.ftp.client.transfer;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.Test;

public class RemoteTransfersTest {

    private static FtpFile dir(String path) {
        return new FtpFile(path.substring(path.lastIndexOf('/') + 1), path, true, 0, LocalDateTime.now());
    }

    @Test
    public void serverNamesCannotEscapeTargetDirectory() {
        assertNull(RemoteTransfers.safeName(".."));
        assertNull(RemoteTransfers.safeName("."));
        assertEquals(".._.._evil", RemoteTransfers.safeName("../../evil"));
        assertEquals("a_b", RemoteTransfers.safeName("a\\b"));
        assertEquals("c__x", RemoteTransfers.safeName("c:*x"));
        assertEquals("normal.txt", RemoteTransfers.safeName("normal.txt"));
    }

    @Test
    public void folderCannotBeDroppedIntoItself() {
        List<FtpFile> sel = List.of(dir("/www/site"));
        assertTrue(RemoteTransfers.isInsideAny("/www/site", sel));
        assertTrue(RemoteTransfers.isInsideAny("/www/site/sub", sel));
        assertTrue(RemoteTransfers.isInsideAny("/www/site/", sel));
        assertFalse(RemoteTransfers.isInsideAny("/www/site2", sel));
        assertFalse(RemoteTransfers.isInsideAny("/www", sel));
    }
}
