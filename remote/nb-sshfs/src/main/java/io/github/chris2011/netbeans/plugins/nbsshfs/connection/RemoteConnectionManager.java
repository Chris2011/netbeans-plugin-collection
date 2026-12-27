package io.github.chris2011.netbeans.plugins.nbsshfs.connection;

import io.github.chris2011.netbeans.plugins.nbsshfs.fileops.RemoteFileObject;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.session.ClientSession;
import org.apache.sshd.common.session.Session;
import org.apache.sshd.common.session.SessionListener;

/**
 * Singleton holding the active SSH session and delegating file operations
 * to {@link SftpOperations}.
 *
 * Observers registered via {@link #addDisconnectListener} are notified whenever
 * the connection drops — either passively (TCP closed by the server/network) or
 * actively (an SFTP operation fails because the session is gone).
 */
public final class RemoteConnectionManager {

    public interface DisconnectListener {
        /** Called on an arbitrary thread when the session has been lost. */
        void onDisconnected(String username, String host, int port);
    }

    public interface ConnectListener {
        /** Called on an arbitrary thread after a new session is established. */
        void onConnected(String username, String host);
    }

    private static final RemoteConnectionManager INSTANCE = new RemoteConnectionManager();

    private SshClient      client;
    private ClientSession  session;
    private SftpOperations sftp;
    private String         host;
    private String         username;
    private int            port = 22;

    private final CopyOnWriteArrayList<DisconnectListener> disconnectListeners =
            new CopyOnWriteArrayList<>();
    private final CopyOnWriteArrayList<ConnectListener> connectListeners =
            new CopyOnWriteArrayList<>();

    private RemoteConnectionManager() {}

    public static RemoteConnectionManager getInstance() { return INSTANCE; }

    public synchronized String  getHost()     { return host; }
    public synchronized String  getUsername() { return username; }
    public synchronized int     getPort()     { return port; }
    public synchronized boolean isConnected() {
        return session != null && session.isOpen();
    }

    public void addDisconnectListener(DisconnectListener l)    { disconnectListeners.add(l); }
    public void removeDisconnectListener(DisconnectListener l) { disconnectListeners.remove(l); }
    public void addConnectListener(ConnectListener l)          { connectListeners.add(l); }
    public void removeConnectListener(ConnectListener l)       { connectListeners.remove(l); }

    public void setSession(ClientSession newSession, SshClient newClient,
                           String newHost, String newUsername) {
        setSession(newSession, newClient, newHost, newUsername, 22);
    }

    public void setSession(ClientSession newSession, SshClient newClient,
                           String newHost, String newUsername, int newPort) {
        synchronized (this) {
            disconnect();
            this.session  = newSession;
            this.client   = newClient;
            this.host     = newHost;
            this.username = newUsername;
            this.port     = newPort;
            this.sftp     = new SftpOperations(newSession, this::notifyDisconnected);

            // Passive detection: MINA fires sessionClosed() when TCP drops
            newSession.addSessionListener(new SessionListener() {
                @Override public void sessionClosed(Session s) { notifyDisconnected(); }
            });
        }
        // Notify connect listeners outside the lock
        for (ConnectListener l : connectListeners) {
            try { l.onConnected(newUsername, newHost); } catch (Exception ignored) {}
        }
    }

    public synchronized void disconnect() {
        if (sftp != null)    { sftp.close();    sftp    = null; }
        if (session != null) { closeQuietly(session); session = null; }
        if (client != null)  { client.stop();   client  = null; }
    }

    // ---- Delegate file ops to SftpOperations --------------------------------

    public List<RemoteFileObject> listFiles(String path) {
        SftpOperations ops = sftp();
        return ops == null ? Collections.emptyList() : ops.listFiles(path);
    }

    public boolean downloadFile(String remotePath, OutputStream out) {
        SftpOperations ops = sftp();
        return ops != null && ops.downloadFile(remotePath, out);
    }

    public boolean uploadFile(String remotePath, byte[] data) {
        SftpOperations ops = sftp();
        return ops != null && ops.uploadFile(remotePath, data);
    }

    // -------------------------------------------------------------------------

    /** Called when the connection is lost — from SftpOperations, SessionListener, or the tree. */
    public void notifyDisconnected() {
        String u; String h; int p;
        synchronized (this) {
            u = username != null ? username : "";
            h = host     != null ? host     : "";
            p = port;
            if (session != null) disconnect();
        }
        for (DisconnectListener l : disconnectListeners) {
            try { l.onDisconnected(u, h, p); } catch (Exception ignored) {}
        }
    }

    private synchronized SftpOperations sftp() { return sftp; }

    private static void closeQuietly(ClientSession s) {
        try { s.close(); } catch (IOException ignored) {}
    }
}
