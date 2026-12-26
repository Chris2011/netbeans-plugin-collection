package io.github.chris2011.netbeans.plugins.ftp.client.remote;


import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;

import java.beans.PropertyChangeListener;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Per-connection singleton wrapper for RemoteClient instances.
 * Manages client lifecycle and delegates operations to protocol-specific implementations.
 * The protocol clients are thread safe (operations are serialized per connection).
 */
public class FtpClient {

    public static final String PROP_CONNECTED = "connected";
    public static final String PROP_DISCONNECTED = "disconnected";

    private static final Map<String, FtpClient> instances = new HashMap<>();

    private final FtpConnection connection;
    private volatile RemoteClient client;
    private final List<PropertyChangeListener> pendingListeners = new CopyOnWriteArrayList<>();

    private static final Logger LOG = Logger.getLogger(FtpClient.class.getName());

    private FtpClient(FtpConnection connection) {
        this.connection = connection;
    }

    public static synchronized FtpClient getInstance(FtpConnection connection) {
        String key = connection.getId(); // Use connection ID as key (more stable than name)
        FtpClient instance = instances.get(key);

        if (instance == null) {
            instance = new FtpClient(connection);
            instances.put(key, instance);
        } else if (instance.connection != connection) {
            // Update connection details if they changed
            instance.updateConnection(connection);
        }

        return instance;
    }

    public static synchronized FtpClient findInstance(FtpConnection connection) {
        return instances.get(connection.getId());
    }

    public static void removeInstance(FtpConnection connection) {
        FtpClient instance;
        synchronized (FtpClient.class) {
            instance = instances.remove(connection.getId());
        }
        if (instance != null) {
            instance.disconnect();
        }
    }

    private void updateConnection(FtpConnection newConnection) {
        this.connection.setName(newConnection.getName());
        this.connection.setHost(newConnection.getHost());
        this.connection.setPort(newConnection.getPort());
        this.connection.setUsername(newConnection.getUsername());
        this.connection.setPassword(newConnection.getPassword());
        this.connection.setPassiveMode(newConnection.isPassiveMode());
        this.connection.setProtocol(newConnection.getProtocol());
        this.connection.setWebUrl(newConnection.getWebUrl());
        this.connection.setWebRoot(newConnection.getWebRoot());
    }

    public synchronized boolean connect() throws IOException {
        if (isConnected()) {
            return true;
        }

        RemoteClient old = client;
        if (old != null) {
            // Stale client (e.g. dropped by the server) - release its resources first
            for (PropertyChangeListener listener : pendingListeners) {
                old.removePropertyChangeListener(listener);
            }
            old.disconnect();
        }

        // Create appropriate client based on protocol (connection settings may have changed)
        RemoteClient newClient = RemoteClientFactory.createClient(connection);
        for (PropertyChangeListener listener : pendingListeners) {
            newClient.addPropertyChangeListener(listener);
        }
        client = newClient;
        return newClient.connect();
    }

    public void disconnect() {
        RemoteClient c = client;
        if (c != null) {
            c.disconnect();
        }
    }

    public boolean isConnected() {
        RemoteClient c = client;
        return c != null && c.isConnected();
    }

    private RemoteClient requireClient() throws IOException {
        RemoteClient c = client;
        if (c == null) {
            throw new IOException("Not connected");
        }
        return c;
    }

    public List<FtpFile> listFiles(String path) throws IOException {
        return requireClient().listFiles(path);
    }

    public boolean changeDirectory(String path) throws IOException {
        return requireClient().changeDirectory(path);
    }

    public String getCurrentDirectory() throws IOException {
        return requireClient().getCurrentDirectory();
    }

    public boolean downloadFile(String remotePath, OutputStream outputStream) throws IOException {
        return requireClient().downloadFile(remotePath, outputStream);
    }

    public boolean uploadFile(String remotePath, InputStream inputStream) throws IOException {
        return requireClient().uploadFile(remotePath, inputStream);
    }

    public void createDirectory(String path) throws IOException {
        requireClient().createDirectory(path);
    }

    public void rename(String from, String to) throws IOException {
        requireClient().rename(from, to);
    }

    public void deleteFile(String path) throws IOException {
        requireClient().deleteFile(path);
    }

    public void deleteDirectory(String path) throws IOException {
        requireClient().deleteDirectory(path);
    }

    public boolean deletesDirectoriesRecursively() {
        RemoteClient c = client;
        return c != null && c.deletesDirectoriesRecursively();
    }

    public boolean supportsAppend() {
        RemoteClient c = client;
        return c != null && c.supportsAppend();
    }

    public void appendFile(String remotePath, InputStream inputStream) throws IOException {
        requireClient().appendFile(remotePath, inputStream);
    }

    public boolean supportsCommandExecution() {
        RemoteClient c = client;
        return c != null && c.supportsCommandExecution();
    }

    public CommandResult executeCommand(String command) throws IOException {
        return requireClient().executeCommand(command);
    }

    /**
     * Opens a second connection for a long transfer (upload, download, recursive delete), so
     * browsing on this connection is not blocked meanwhile. Falls back to this client if the
     * server refuses another connection (some allow only one per user). Close with
     * {@link #closeTransferClient(FtpClient)}.
     */
    public FtpClient openTransferClient() {
        if (connection.getProtocol().requiresOAuth()) {
            return this; // HTTP API, no blocking channel; a new session would mean a new login
        }
        // A copy of the connection: its connect/disconnect events do not reach the UI
        FtpClient session = new FtpClient(new FtpConnection(connection));
        try {
            session.connect();
            return session;
        } catch (IOException e) {
            LOG.log(Level.INFO, "No second connection for transfer, using the main one: {0}", e.getMessage());
            return this;
        }
    }

    /**
     * Closes a client returned by {@link #openTransferClient()} (no-op for this client itself).
     */
    public void closeTransferClient(FtpClient session) {
        if (session != null && session != this) {
            session.disconnect();
        }
    }

    public FtpConnection getConnection() {
        return connection;
    }

    public void addPropertyChangeListener(PropertyChangeListener listener) {
        if (!pendingListeners.contains(listener)) {
            pendingListeners.add(listener);
            RemoteClient c = client;
            if (c != null) {
                c.addPropertyChangeListener(listener);
            }
        }
    }

    public void removePropertyChangeListener(PropertyChangeListener listener) {
        pendingListeners.remove(listener);
        RemoteClient c = client;
        if (c != null) {
            c.removePropertyChangeListener(listener);
        }
    }

}
