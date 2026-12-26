package io.github.chris2011.netbeans.plugins.ftp.client.e2e;

import static io.github.chris2011.netbeans.plugins.ftp.client.e2e.E2ESupport.*;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.Protocol;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteException;
import java.awt.Dialog;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.apache.sshd.common.file.virtualfs.VirtualFileSystemFactory;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider;
import org.apache.sshd.sftp.server.SftpSubsystemFactory;

/**
 * SFTP client against an embedded SSH server on 127.0.0.1 (throw-away credentials),
 * including the host key confirmation dialog.
 */
public final class SftpE2E {

    public static void main(String[] args) throws Exception {
        Path work = prepare("work-sftp");
        Path root = Files.createDirectories(work.resolve("root"));

        String password = UUID.randomUUID().toString();
        SshServer sshd = SshServer.setUpDefaultServer();
        sshd.setHost("127.0.0.1");
        sshd.setPort(0);
        sshd.setKeyPairProvider(new SimpleGeneratorHostKeyProvider(work.resolve("hostkey.ser")));
        sshd.setPasswordAuthenticator((user, pw, session) -> "test".equals(user) && password.equals(pw));
        sshd.setSubsystemFactories(List.of(new SftpSubsystemFactory()));
        sshd.setFileSystemFactory(new VirtualFileSystemFactory(root));
        sshd.start();

        FtpConnection c = new FtpConnection("sftp", "127.0.0.1", sshd.getPort(), "test", password);
        c.setProtocol(Protocol.SFTP);
        FtpClient client = FtpClient.getInstance(c);
        try {
            check("connect with host key confirmation", () -> {
                AtomicReference<Throwable> error = new AtomicReference<>();
                Thread t = new Thread(() -> {
                    try {
                        client.connect();
                    } catch (Throwable e) {
                        error.set(e);
                    }
                });
                t.start();
                Dialog d = waitForDialog("host key", 15000);
                push(button(d, "Ja", "Yes"));
                t.join(20000);
                if (error.get() != null) {
                    throw error.get();
                }
                assertTrue(client.isConnected(), "connected");
                String knownHosts = Files.readString(work.resolve("home/.ssh/known_hosts"));
                assertTrue(knownHosts.contains("127.0.0.1"), "host key saved: " + knownHosts);
                return "host key accepted and saved";
            });
            check("files incl. umlauts, resume, rename, delete", () -> {
                client.createDirectory("/ordner mit ä");
                client.uploadFile("/ordner mit ä/ö.txt", in("hallo"));
                client.appendFile("/ordner mit ä/ö.txt", in(" welt"));
                FtpFile f = find(client, "/ordner mit ä", "ö.txt");
                assertTrue(f != null && f.getSize() == 10, "size after resume: " + f);
                client.rename("/ordner mit ä/ö.txt", "/ordner mit ä/neu.txt");
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                client.downloadFile("/ordner mit ä/neu.txt", out);
                assertTrue("hallo welt".equals(out.toString(StandardCharsets.UTF_8)), "content " + out);
                client.deleteFile("/ordner mit ä/neu.txt");
                client.deleteDirectory("/ordner mit ä");
                assertTrue(find(client, "/", "ordner mit ä") == null, "deleted");
                return null;
            });
            check("server errors are reported", () -> {
                try {
                    client.downloadFile("/gibt-es-nicht.txt", new ByteArrayOutputStream());
                    throw new AssertionError("expected error");
                } catch (RemoteException e) {
                    assertTrue(e.getServerMessage().contains("does not exist"), e.getServerMessage());
                    return e.getServerMessage();
                }
            });
            check("transfer connection (no second host key prompt) and parallel browsing", () -> {
                FtpClient session = client.openTransferClient();
                assertTrue(session != client, "own SSH connection for the transfer");
                AtomicReference<Throwable> err = new AtomicReference<>();
                Thread upload = new Thread(() -> {
                    try {
                        session.uploadFile("/big.bin", new SlowStream(4 * 1024 * 1024, 64 * 1024, 50));
                    } catch (Throwable e) {
                        err.set(e);
                    }
                });
                upload.start();
                Thread.sleep(400);
                long t0 = System.currentTimeMillis();
                client.listFiles("/");
                long ms = System.currentTimeMillis() - t0;
                assertTrue(upload.isAlive(), "upload still running");
                assertTrue(ms < 1500, "listing waited for the upload: " + ms + " ms");
                upload.join();
                if (err.get() != null) {
                    throw err.get();
                }
                client.closeTransferClient(session);
                assertTrue(client.isConnected() && c.isConnected(), "main connection still up");
                assertTrue(find(client, "/", "big.bin").getSize() == 4 * 1024 * 1024, "uploaded size");
                return "listing during upload " + ms + " ms";
            });
            check("wrong password reported", () -> {
                FtpConnection bad = new FtpConnection("bad", "127.0.0.1", sshd.getPort(), "test", "falsch");
                bad.setProtocol(Protocol.SFTP);
                try {
                    FtpClient.getInstance(bad).connect();
                    throw new AssertionError("expected auth failure");
                } catch (RemoteException e) {
                    assertTrue(e.getServerMessage().contains("Login failed"), e.getServerMessage());
                    return e.getServerMessage();
                } finally {
                    FtpClient.removeInstance(bad);
                }
            });
        } finally {
            FtpClient.removeInstance(c);
            sshd.stop();
        }
        finish("SFTP");
    }

    static InputStream in(String s) {
        return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));
    }

    static FtpFile find(FtpClient client, String dir, String name) throws IOException {
        return client.listFiles(dir).stream().filter(f -> f.getName().equals(name)).findFirst().orElse(null);
    }

    /** Zero bytes, delivered slowly, so the upload runs while the main connection is used. */
    static final class SlowStream extends InputStream {
        private long remaining;
        private final int chunk;
        private final long delay;

        SlowStream(long size, int chunk, long delay) {
            this.remaining = size;
            this.chunk = chunk;
            this.delay = delay;
        }

        @Override
        public int read() {
            return remaining-- > 0 ? 0 : -1;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (remaining <= 0) {
                return -1;
            }
            try {
                Thread.sleep(delay);
            } catch (InterruptedException e) {
                throw new IOException(e);
            }
            int n = (int) Math.min(Math.min(len, chunk), remaining);
            Arrays.fill(b, off, off + n, (byte) 0);
            remaining -= n;
            return n;
        }
    }
}
