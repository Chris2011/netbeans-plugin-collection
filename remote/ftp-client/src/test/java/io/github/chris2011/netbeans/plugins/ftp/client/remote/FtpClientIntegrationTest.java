package io.github.chris2011.netbeans.plugins.ftp.client.remote;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import io.github.chris2011.netbeans.plugins.ftp.client.EmbeddedFtpServer;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * FTP client against a real (embedded, localhost) FTP server.
 */
public class FtpClientIntegrationTest {

    private static EmbeddedFtpServer server;
    private FtpClient client;
    private FtpConnection connection;

    @BeforeClass
    public static void startServer() throws Exception {
        EmbeddedFtpServer.isolateUserHome();
        server = new EmbeddedFtpServer();
    }

    @AfterClass
    public static void stopServer() {
        server.close();
    }

    @Before
    public void connect() throws IOException {
        connection = server.connection();
        client = FtpClient.getInstance(connection);
        assertTrue(client.connect());
    }

    @After
    public void disconnect() {
        FtpClient.removeInstance(connection);
    }

    private static InputStream text(String s) {
        return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));
    }

    private FtpFile find(String dir, String name) throws IOException {
        for (FtpFile f : client.listFiles(dir)) {
            if (f.getName().equals(name)) {
                return f;
            }
        }
        return null;
    }

    @Test
    public void uploadResumeRenameDownloadDelete() throws IOException {
        client.createDirectory("/dir with space");
        client.uploadFile("/dir with space/ä.txt", text("hello"));
        assertEquals(5, find("/dir with space", "ä.txt").getSize());

        // resume of an interrupted upload
        client.appendFile("/dir with space/ä.txt", text(" world"));
        assertEquals(11, find("/dir with space", "ä.txt").getSize());

        client.rename("/dir with space/ä.txt", "/dir with space/b.txt");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        client.downloadFile("/dir with space/b.txt", out);
        assertEquals("hello world", out.toString(StandardCharsets.UTF_8));

        client.deleteFile("/dir with space/b.txt");
        client.deleteDirectory("/dir with space");
        assertEquals(null, find("/", "dir with space"));
    }

    @Test
    public void serverRepliesAreReported() throws IOException {
        client.createDirectory("/exists");
        try {
            client.createDirectory("/exists");
            fail("second mkdir must fail");
        } catch (RemoteException e) {
            assertTrue(e.getServerMessage(), e.getServerMessage().startsWith("550"));
        }
        try {
            client.downloadFile("/missing.txt", new ByteArrayOutputStream());
            fail("download of a missing file must fail");
        } catch (RemoteException e) {
            assertTrue(e.getServerMessage(), e.getServerMessage().startsWith("550"));
        }
    }

    /** The fix for the blocked UI: a long transfer runs on its own connection. */
    @Test
    public void longUploadDoesNotBlockBrowsing() throws Exception {
        FtpClient session = client.openTransferClient();
        assertNotSame("transfer must use its own connection", client, session);

        AtomicReference<Throwable> uploadError = new AtomicReference<>();
        Thread upload = new Thread(() -> {
            try {
                session.uploadFile("/big.bin", new SlowStream(3 * 1024 * 1024, 64 * 1024, 40));
            } catch (Throwable t) {
                uploadError.set(t);
            }
        });
        upload.start();
        Thread.sleep(300);
        assertTrue("upload should still be running", upload.isAlive());

        long start = System.nanoTime();
        List<FtpFile> files = client.listFiles("/");
        long millis = (System.nanoTime() - start) / 1_000_000;
        assertTrue("listing waited for the upload: " + millis + " ms", millis < 1500);
        assertTrue("upload should still be running while listing", upload.isAlive());
        assertTrue(files != null);

        upload.join();
        if (uploadError.get() != null) {
            throw new AssertionError(uploadError.get());
        }
        client.closeTransferClient(session);
        // closing the transfer connection must not disconnect the browsing connection
        assertTrue(client.isConnected());
        assertTrue(connection.isConnected());
        assertEquals(3 * 1024 * 1024, find("/", "big.bin").getSize());
        client.deleteFile("/big.bin");
    }

    /** Produces {@code size} zero bytes slowly (simulates a slow line). */
    private static final class SlowStream extends InputStream {
        private long remaining;
        private final int chunk;
        private final long delayMillis;

        SlowStream(long size, int chunk, long delayMillis) {
            this.remaining = size;
            this.chunk = chunk;
            this.delayMillis = delayMillis;
        }

        @Override
        public int read() {
            if (remaining <= 0) {
                return -1;
            }
            remaining--;
            return 0;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (remaining <= 0) {
                return -1;
            }
            try {
                Thread.sleep(delayMillis);
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
            int n = (int) Math.min(Math.min(len, chunk), remaining);
            java.util.Arrays.fill(b, off, off + n, (byte) 0);
            remaining -= n;
            return n;
        }
    }
}
