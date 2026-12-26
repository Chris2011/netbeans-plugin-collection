package io.github.chris2011.netbeans.plugins.ftp.client.transfer.upload;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import io.github.chris2011.netbeans.plugins.ftp.client.EmbeddedFtpServer;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.Test;

/**
 * Re-uploading a folder whose first upload broke off: the comparison against a real server
 * must mark missing, incomplete and transferred entries correctly.
 */
public class UploadCompareIntegrationTest {

    private static UploadItem child(UploadItem parent, String name) {
        return parent.children().stream().filter(i -> i.name.equals(name)).findFirst().orElseThrow();
    }

    @Test
    public void interruptedUploadIsDetected() throws Exception {
        EmbeddedFtpServer.isolateUserHome();
        try (EmbeddedFtpServer server = new EmbeddedFtpServer()) {
            Path local = Files.createTempDirectory("upload-it");
            Path site = Files.createDirectories(local.resolve("site"));
            Files.writeString(site.resolve("done.txt"), "12345");
            Files.writeString(site.resolve("partial.bin"), "1234567890");
            Files.writeString(site.resolve("new.txt"), "x");
            Files.writeString(Files.createDirectories(site.resolve("sub")).resolve("deep.txt"), "deep");

            FtpConnection connection = server.connection();
            FtpClient client = FtpClient.getInstance(connection);
            try {
                client.connect();
                // state after a broken first upload
                client.createDirectory("/site");
                client.uploadFile("/site/done.txt", new ByteArrayInputStream("12345".getBytes(StandardCharsets.UTF_8)));
                client.uploadFile("/site/partial.bin", new ByteArrayInputStream("1234".getBytes(StandardCharsets.UTF_8)));

                UploadItem root = UploadItem.createRoot("/", List.of(site.toFile()));
                UploadComparator comparator = new UploadComparator(client, () -> { });
                comparator.compare(root);
                UploadItem siteItem = child(root, "site");
                comparator.compare(siteItem);
                comparator.cancel();

                assertTrue(siteItem.remoteExists);
                assertEquals(UploadItem.Status.COMPLETE, child(siteItem, "done.txt").status);
                assertFalse(child(siteItem, "done.txt").selected);
                assertEquals(UploadItem.Status.INCOMPLETE, child(siteItem, "partial.bin").status);
                assertEquals(4, child(siteItem, "partial.bin").remoteSize);
                assertTrue(child(siteItem, "partial.bin").selected);
                assertEquals(UploadItem.Status.MISSING, child(siteItem, "new.txt").status);
                assertEquals(UploadItem.Status.MISSING, child(siteItem, "sub").status);
                assertEquals(UploadItem.Status.MISSING, child(child(siteItem, "sub"), "deep.txt").status);
                assertEquals(UploadItem.Status.INCOMPLETE, siteItem.status);
            } finally {
                FtpClient.removeInstance(connection);
            }
        }
    }
}
