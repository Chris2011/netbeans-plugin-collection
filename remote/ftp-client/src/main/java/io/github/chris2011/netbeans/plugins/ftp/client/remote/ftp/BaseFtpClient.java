package io.github.chris2011.netbeans.plugins.ftp.client.remote.ftp;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnectionManager;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteException;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.RemoteErrors;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteClient;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.SocketException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPConnectionClosedException;
import org.apache.commons.net.ftp.FTPFile;
import org.apache.commons.net.ftp.FTPReply;
import org.apache.commons.net.ftp.FTPSClient;

/**
 * Base implementation for FTP and FTPS (explicit AUTH TLS) clients using Apache Commons Net.
 * <p>
 * All failures carry the FTP server reply ({@link RemoteException}). Connections that were
 * dropped by the server (e.g. idle timeout "421") are re-established transparently.
 */
public class BaseFtpClient implements RemoteClient {

    private static final Logger LOG = Logger.getLogger(BaseFtpClient.class.getName());

    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int SOCKET_TIMEOUT_MS = 60_000;
    /** Send NOOP before a transfer if the control connection was idle for longer than this. */
    private static final long IDLE_CHECK_MS = 20_000;

    protected final FtpConnection connection;
    protected final PropertyChangeSupport pcs;
    protected FTPClient ftpClient;
    protected volatile boolean connected = false;
    protected final boolean useSSL;

    private boolean mlsdSupported;
    private long lastActivity;

    public BaseFtpClient(FtpConnection connection, boolean useSSL) {
        this.connection = connection;
        this.pcs = new PropertyChangeSupport(this);
        this.useSSL = useSSL;
    }

    @Override
    public synchronized boolean connect() throws IOException {
        if (isConnected()) {
            return true;
        }
        try {
            openSession();
        } catch (IOException e) {
            closeQuietly();
            connected = false;
            connection.setConnected(false);
            throw e;
        }

        connected = true;
        connection.setConnected(true);

        // Fire event to notify all listeners
        pcs.firePropertyChange(PROP_CONNECTED, false, true);
        FtpConnectionManager.getInstance().fireConnectionStateChanged(connection);
        return true;
    }

    private FTPClient createFtpClient() throws IOException {
        FTPClient client = useSSL ? SessionReuseFtpsClient.create() : new FTPClient();
        client.setConnectTimeout(CONNECT_TIMEOUT_MS);
        client.setDefaultTimeout(SOCKET_TIMEOUT_MS);
        client.setDataTimeout(Duration.ofMillis(SOCKET_TIMEOUT_MS));
        client.setControlKeepAliveTimeout(Duration.ofSeconds(60));
        // Default copy buffer is 1 KB: slow, and with TLS one record per KB
        client.setBufferSize(64 * 1024);
        // File names in UTF-8 (like FileZilla); the default ISO-8859-1 breaks umlauts ("501 Invalid character")
        client.setControlEncoding("UTF-8");
        return client;
    }

    private void openSession() throws IOException {
        ftpClient = createFtpClient();
        ftpClient.connect(connection.getHost(), connection.getPort());

        if (!FTPReply.isPositiveCompletion(ftpClient.getReplyCode())) {
            throw new RemoteException("The FTP server refused the connection", replyText());
        }
        ftpClient.setSoTimeout(SOCKET_TIMEOUT_MS);

        String user = connection.getUsername();
        String password = connection.getPassword();
        if (user == null || user.isBlank()) {
            user = "anonymous";
            password = "anonymous@";
        }
        if (!ftpClient.login(user, password == null ? "" : password)) {
            throw new RemoteException("FTP login failed", replyText());
        }
        // Some servers (e.g. IIS, older FileZilla) need UTF-8 switched on; others ignore it
        ftpClient.sendCommand("OPTS", "UTF8 ON");

        if (ftpClient instanceof FTPSClient ftps) {
            // Protect the data channel as well; many servers refuse unprotected transfers (522)
            ftps.execPBSZ(0);
            ftps.execPROT("P");
        }

        if (connection.isPassiveMode()) {
            ftpClient.enterLocalPassiveMode();
        } else {
            ftpClient.enterLocalActiveMode();
        }

        if (!ftpClient.setFileType(FTP.BINARY_FILE_TYPE)) {
            throw new RemoteException("Could not switch to binary mode", replyText());
        }

        try {
            mlsdSupported = ftpClient.hasFeature("MLSD");
        } catch (IOException e) {
            mlsdSupported = false;
        }
        touch();
    }

    @Override
    public synchronized void disconnect() {
        boolean wasConnected = connected;
        closeQuietly();
        connected = false;
        connection.setConnected(false);

        if (wasConnected) {
            // Fire event to notify all listeners
            pcs.firePropertyChange(PROP_DISCONNECTED, true, false);
            FtpConnectionManager.getInstance().fireConnectionStateChanged(connection);
        }
    }

    private void closeQuietly() {
        if (ftpClient != null && ftpClient.isConnected()) {
            try {
                ftpClient.logout();
            } catch (IOException e) {
                // Ignore cleanup errors
            }
            try {
                ftpClient.disconnect();
            } catch (IOException e) {
                // Ignore cleanup errors
            }
        }
    }

    @Override
    public boolean isConnected() {
        return connected && ftpClient != null;
    }

    @Override
    public synchronized List<FtpFile> listFiles(String path) throws IOException {
        final String dir = (path == null || path.isEmpty()) ? "/" : path;
        return withReconnect(() -> doListFiles(dir));
    }

    private List<FtpFile> doListFiles(String path) throws IOException {
        FTPFile[] files;
        try {
            files = mlsdSupported ? ftpClient.mlistDir(path) : ftpClient.listFiles(path);
        } catch (org.apache.commons.net.ftp.parser.ParserInitializationException e) {
            // Fallback: Use simple file listing for unknown server types
            return listFilesSimple(path);
        } finally {
            touch();
        }

        if (!FTPReply.isPositiveCompletion(ftpClient.getReplyCode())) {
            throw new RemoteException("Could not read directory: " + path, replyText());
        }

        List<FtpFile> result = new ArrayList<>();
        if (files != null) {
            for (FTPFile file : files) {
                if (file == null || file.getName() == null) {
                    continue;
                }
                String name = file.getName();
                // MLSD may return full paths for some servers
                int slash = name.lastIndexOf('/');
                if (slash >= 0 && slash < name.length() - 1) {
                    file.setName(name.substring(slash + 1));
                    name = file.getName();
                }
                if (!name.equals(".") && !name.equals("..")) {
                    result.add(new FtpFile(path, file));
                }
            }
        }
        return result;
    }

    private List<FtpFile> listFilesSimple(String path) throws IOException {
        // Use listNames() as fallback - this gives us just file names
        String[] fileNames = ftpClient.listNames(path);
        touch();
        if (fileNames == null) {
            if (!FTPReply.isPositiveCompletion(ftpClient.getReplyCode())) {
                throw new RemoteException("Could not read directory: " + path, replyText());
            }
            return new ArrayList<>();
        }

        List<FtpFile> result = new ArrayList<>();
        for (String fileName : fileNames) {
            int slash = fileName.lastIndexOf('/', fileName.length() - 2);
            String plain = slash >= 0 ? fileName.substring(slash + 1) : fileName;
            if (!plain.equals(".") && !plain.equals("..") && !plain.isEmpty()) {
                // Simple heuristic: if it has no extension or ends with /, it's probably a directory
                boolean isDirectory = plain.endsWith("/") || (!plain.contains(".") && !plain.contains(" "));
                String cleanName = plain.endsWith("/") ? plain.substring(0, plain.length() - 1) : plain;
                result.add(new FtpFile(cleanName, RemoteClient.childPath(path, cleanName), isDirectory));
            }
        }
        return result;
    }

    @Override
    public synchronized boolean changeDirectory(String path) throws IOException {
        return withReconnect(() -> {
            boolean ok = ftpClient.changeWorkingDirectory(path);
            touch();
            return ok;
        });
    }

    @Override
    public synchronized String getCurrentDirectory() throws IOException {
        return withReconnect(() -> {
            String pwd = ftpClient.printWorkingDirectory();
            touch();
            if (pwd == null) {
                throw new RemoteException("Current directory unknown", replyText());
            }
            return pwd;
        });
    }

    @Override
    public synchronized boolean downloadFile(String remotePath, OutputStream outputStream) throws IOException {
        ensureAlive();
        try {
            if (!ftpClient.retrieveFile(remotePath, outputStream)) {
                throw new RemoteException("Download failed: " + remotePath, replyText());
            }
            return true;
        } catch (FTPConnectionClosedException e) {
            markDisconnected();
            throw new RemoteException("Connection closed by the server", replyText(), e);
        } finally {
            touch();
        }
    }

    @Override
    public synchronized boolean uploadFile(String remotePath, InputStream inputStream) throws IOException {
        ensureAlive();
        try {
            if (!ftpClient.storeFile(remotePath, inputStream)) {
                throw new RemoteException("Upload failed: " + remotePath, replyText());
            }
            return true;
        } catch (FTPConnectionClosedException e) {
            markDisconnected();
            throw new RemoteException("Connection closed by the server", replyText(), e);
        } finally {
            touch();
        }
    }

    @Override
    public boolean supportsAppend() {
        return true;
    }

    @Override
    public synchronized void appendFile(String remotePath, InputStream inputStream) throws IOException {
        ensureAlive();
        try {
            if (!ftpClient.appendFile(remotePath, inputStream)) {
                throw new RemoteException("Could not resume upload: " + remotePath, replyText());
            }
        } catch (FTPConnectionClosedException e) {
            markDisconnected();
            throw new RemoteException("Connection closed by the server", replyText(), e);
        } finally {
            touch();
        }
    }

    @Override
    public synchronized void createDirectory(String path) throws IOException {
        withReconnect(() -> {
            boolean ok = ftpClient.makeDirectory(path);
            touch();
            if (!ok) {
                throw new RemoteException("Could not create directory: " + path, replyText());
            }
            return null;
        });
    }

    @Override
    public synchronized void deleteFile(String path) throws IOException {
        withReconnect(() -> {
            boolean ok = ftpClient.deleteFile(path);
            touch();
            if (!ok) {
                throw new RemoteException("Delete failed: " + path, replyText());
            }
            return null;
        });
    }

    @Override
    public synchronized void deleteDirectory(String path) throws IOException {
        withReconnect(() -> {
            boolean ok = ftpClient.removeDirectory(path);
            touch();
            if (!ok) {
                throw new RemoteException("Could not delete directory: " + path, replyText());
            }
            return null;
        });
    }

    @Override
    public synchronized void rename(String from, String to) throws IOException {
        withReconnect(() -> {
            boolean ok = ftpClient.rename(from, to);
            touch();
            if (!ok) {
                throw new RemoteException("Move failed: " + from + " -> " + to, replyText());
            }
            return null;
        });
    }

    @Override
    public FtpConnection getConnection() {
        return connection;
    }

    @Override
    public void addPropertyChangeListener(PropertyChangeListener listener) {
        pcs.addPropertyChangeListener(listener);
    }

    @Override
    public void removePropertyChangeListener(PropertyChangeListener listener) {
        pcs.removePropertyChangeListener(listener);
    }


    // ------------------------------------------------------------------ helpers

    private interface FtpOperation<T> {
        T run() throws IOException;
    }

    /**
     * Runs an idempotent operation; if the server closed the control connection it is
     * re-established once and the operation repeated.
     */
    private <T> T withReconnect(FtpOperation<T> op) throws IOException {
        requireConnected();
        if (!ftpClient.isConnected()) {
            reopen();
        }
        try {
            return op.run();
        } catch (FTPConnectionClosedException | SocketException e) {
            LOG.log(Level.INFO, "FTP control connection lost, reconnecting: {0}", e.getMessage());
            reopen();
            return op.run();
        }
    }

    /**
     * Makes sure the control connection is alive before a (non repeatable) transfer.
     */
    private void ensureAlive() throws IOException {
        requireConnected();
        boolean alive = ftpClient.isConnected();
        if (alive && System.currentTimeMillis() - lastActivity > IDLE_CHECK_MS) {
            try {
                alive = ftpClient.sendNoOp();
            } catch (IOException e) {
                alive = false;
            }
        }
        if (!alive) {
            reopen();
        }
    }

    private void reopen() throws IOException {
        closeQuietly();
        try {
            openSession();
        } catch (IOException e) {
            markDisconnected();
            throw new RemoteException("Connection to the server lost, reconnecting failed",
                RemoteErrors.describe(e), e);
        }
    }

    private void markDisconnected() {
        disconnect();
    }

    private void requireConnected() throws IOException {
        if (!isConnected()) {
            throw new IOException("Not connected to the FTP server");
        }
    }

    private void touch() {
        lastActivity = System.currentTimeMillis();
    }

    private String replyText() {
        if (ftpClient == null) {
            return "";
        }
        String reply = ftpClient.getReplyString();
        return reply == null ? "" : reply.trim();
    }
}
