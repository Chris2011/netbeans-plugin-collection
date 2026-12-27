package io.github.chris2011.netbeans.plugins.nbsshfs.connection;

import io.github.chris2011.netbeans.plugins.nbsshfs.fileops.RemoteFileObject;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.sshd.client.session.ClientSession;
import org.apache.sshd.sftp.client.SftpClient;
import org.apache.sshd.sftp.client.SftpClientFactory;

/**
 * Encapsulates all SFTP file operations for a single SSH session.
 * All operations are serialized via an internal lock.
 */
public final class SftpOperations {

    private static final Logger LOG = Logger.getLogger(SftpOperations.class.getName());

    private final ClientSession session;
    private final Runnable      onSessionLost;
    private SftpClient          sftpClient;
    private final Object        lock = new Object();

    public SftpOperations(ClientSession session, Runnable onSessionLost) {
        this.session      = session;
        this.onSessionLost = onSessionLost;
    }

    public List<RemoteFileObject> listFiles(String path) {
        String safe = normalize(path);
        List<RemoteFileObject> dirs  = new ArrayList<>();
        List<RemoteFileObject> files = new ArrayList<>();
        synchronized (lock) {
            try {
                for (SftpClient.DirEntry e : sftp().readDir(safe)) {
                    String name = e.getFilename();
                    if (".".equals(name) || "..".equals(name)) continue;
                    String full = safe.endsWith("/") ? safe + name : safe + "/" + name;
                    RemoteFileObject rfo = new RemoteFileObject(name, full, e.getAttributes().isDirectory());
                    (rfo.isDirectory() ? dirs : files).add(rfo);
                }
            } catch (IOException ex) {
                LOG.log(Level.WARNING, "listFiles failed for: " + safe, ex);
                resetClient();
                if (!session.isOpen()) onSessionLost.run();
            }
        }
        dirs.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        files.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        dirs.addAll(files);
        return dirs;
    }

    public boolean downloadFile(String remotePath, OutputStream out) {
        synchronized (lock) {
            try {
                SftpClient sftp = sftp();
                try (SftpClient.CloseableHandle h = sftp.open(remotePath, SftpClient.OpenMode.Read)) {
                    byte[] buf = new byte[32768];
                    long offset = 0;
                    int read;
                    while ((read = sftp.read(h, offset, buf, 0, buf.length)) > 0) {
                        out.write(buf, 0, read);
                        offset += read;
                    }
                }
                return true;
            } catch (IOException ex) {
                LOG.log(Level.WARNING, "downloadFile failed: " + remotePath, ex);
                resetClient();
                if (!session.isOpen()) onSessionLost.run();
                return false;
            }
        }
    }

    public boolean uploadFile(String remotePath, byte[] data) {
        synchronized (lock) {
            try {
                SftpClient sftp = sftp();
                try (SftpClient.CloseableHandle h = sftp.open(remotePath,
                        SftpClient.OpenMode.Write, SftpClient.OpenMode.Create, SftpClient.OpenMode.Truncate)) {
                    sftp.write(h, 0, data, 0, data.length);
                }
                return true;
            } catch (IOException ex) {
                LOG.log(Level.WARNING, "uploadFile failed: " + remotePath, ex);
                resetClient();
                if (!session.isOpen()) onSessionLost.run();
                return false;
            }
        }
    }

    public void close() {
        synchronized (lock) {
            resetClient();
        }
    }

    // -------------------------------------------------------------------------

    private SftpClient sftp() throws IOException {
        if (sftpClient == null || !sftpClient.isOpen()) {
            sftpClient = SftpClientFactory.instance().createSftpClient(session);
        }
        return sftpClient;
    }

    private void resetClient() {
        if (sftpClient != null) {
            try { sftpClient.close(); } catch (IOException ignored) {}
            sftpClient = null;
        }
    }

    private static String normalize(String path) {
        if (path == null || path.trim().isEmpty()) return "/";
        String p = path.trim();
        while (p.length() > 1 && p.endsWith("/")) p = p.substring(0, p.length() - 1);
        return p;
    }
}
