package io.github.chris2011.netbeans.plugins.ftp.client.remote.webdav;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnectionManager;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteException;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteClient;

import com.github.sardine.DavResource;
import com.github.sardine.Sardine;
import com.github.sardine.SardineFactory;
import com.github.sardine.impl.SardineException;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * WebDAV client implementation using Sardine.
 * <p>
 * The host field may contain a base path, e.g. {@code cloud.example.com/remote.php/dav/files/me}.
 */
public class WebDavClient implements RemoteClient {

    private final FtpConnection connection;
    private final PropertyChangeSupport pcs;
    private Sardine sardine;
    private volatile boolean connected = false;
    private String currentDirectory = "/";
    private final String baseUrl;
    /** Path part of the server URL (without trailing slash), e.g. "/remote.php/dav" or "". */
    private final String basePath;

    public WebDavClient(FtpConnection connection) {
        this.connection = connection;
        this.pcs = new PropertyChangeSupport(this);

        String host = connection.getHost() == null ? "" : connection.getHost().trim();
        // Allow "https://host/path" as well as "host/path"
        int schemeEnd = host.indexOf("://");
        if (schemeEnd >= 0) {
            host = host.substring(schemeEnd + 3);
        }
        String path = "";
        int slash = host.indexOf('/');
        if (slash >= 0) {
            path = host.substring(slash);
            host = host.substring(0, slash);
        }
        while (path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }
        this.basePath = path;
        this.baseUrl = connection.getProtocol().getScheme() + "://" + host + ":" + connection.getPort();
    }

    @Override
    public synchronized boolean connect() throws IOException {
        if (isConnected()) {
            return true;
        }

        try {
            sardine = SardineFactory.begin(connection.getUsername(), connection.getPassword());
            if (connection.getUsername() != null && !connection.getUsername().isBlank()) {
                // Avoid a 401 round trip (and broken streaming uploads) on every request
                sardine.enablePreemptiveAuthentication(baseUrl.replaceFirst(":\\d+$", "")
                    .replaceFirst("^https?://", ""));
            }

            // Test connection (and credentials) by listing the root directory
            sardine.list(url("/"), 0);

            connected = true;
            connection.setConnected(true);

            // Fire event to notify all listeners
            pcs.firePropertyChange(PROP_CONNECTED, false, true);
            FtpConnectionManager.getInstance().fireConnectionStateChanged(connection);
            return true;

        } catch (IOException e) {
            shutdownQuietly();
            throw davError("WebDAV connection failed", e);
        }
    }

    @Override
    public synchronized void disconnect() {
        boolean wasConnected = connected;
        shutdownQuietly();
        connected = false;
        connection.setConnected(false);

        if (wasConnected) {
            // Fire event to notify all listeners
            pcs.firePropertyChange(PROP_DISCONNECTED, true, false);
            FtpConnectionManager.getInstance().fireConnectionStateChanged(connection);
        }
    }

    private void shutdownQuietly() {
        if (sardine != null) {
            try {
                sardine.shutdown();
            } catch (IOException e) {
                // Ignore cleanup errors
            }
        }
    }

    @Override
    public boolean isConnected() {
        return connected && sardine != null;
    }

    @Override
    public synchronized List<FtpFile> listFiles(String path) throws IOException {
        requireConnected();
        if (path == null || path.isEmpty()) {
            path = "/";
        }
        String dirPath = path.endsWith("/") ? path : path + "/";

        try {
            List<DavResource> resources = sardine.list(url(dirPath));
            List<FtpFile> result = new ArrayList<>();
            String selfPath = normalizeDir(basePath + dirPath);

            boolean selfSkipped = false;
            for (DavResource resource : resources) {
                // The collection itself is part of the PROPFIND response - skip it
                if (!selfSkipped && normalizeDir(decode(resource.getPath())).equals(selfPath)) {
                    selfSkipped = true;
                    continue;
                }
                String name = resource.getName();
                if (name == null || name.isEmpty()) {
                    continue;
                }
                boolean isDirectory = resource.isDirectory();
                Long contentLength = resource.getContentLength();
                long size = (contentLength != null && contentLength > 0) ? contentLength : 0;
                Date modifiedDate = resource.getModified();
                LocalDateTime modifiedTime = (modifiedDate != null)
                    ? LocalDateTime.ofInstant(modifiedDate.toInstant(), ZoneId.systemDefault())
                    : LocalDateTime.now();
                result.add(new FtpFile(name, dirPath + name, isDirectory, size, modifiedTime));
            }
            return result;

        } catch (IOException e) {
            throw davError("Could not read directory: " + path, e);
        }
    }

    @Override
    public synchronized boolean changeDirectory(String path) throws IOException {
        requireConnected();
        try {
            if (sardine.exists(url(path))) {
                currentDirectory = path;
                return true;
            }
            return false;
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public String getCurrentDirectory() throws IOException {
        requireConnected();
        return currentDirectory;
    }

    @Override
    public synchronized boolean downloadFile(String remotePath, OutputStream outputStream) throws IOException {
        requireConnected();
        try (InputStream inputStream = sardine.get(url(remotePath))) {
            inputStream.transferTo(outputStream);
            return true;
        } catch (IOException e) {
            throw davError("Download failed: " + remotePath, e);
        }
    }

    @Override
    public synchronized boolean uploadFile(String remotePath, InputStream inputStream) throws IOException {
        requireConnected();
        try {
            sardine.put(url(remotePath), inputStream);
            return true;
        } catch (IOException e) {
            throw davError("Upload failed: " + remotePath, e);
        }
    }

    @Override
    public synchronized void createDirectory(String path) throws IOException {
        requireConnected();
        try {
            sardine.createDirectory(url(path.endsWith("/") ? path : path + "/"));
        } catch (IOException e) {
            throw davError("Could not create directory: " + path, e);
        }
    }

    @Override
    public synchronized void deleteFile(String path) throws IOException {
        requireConnected();
        try {
            sardine.delete(url(path));
        } catch (IOException e) {
            throw davError("Delete failed: " + path, e);
        }
    }

    @Override
    public synchronized void deleteDirectory(String path) throws IOException {
        requireConnected();
        try {
            sardine.delete(url(path.endsWith("/") ? path : path + "/"));
        } catch (IOException e) {
            throw davError("Could not delete directory: " + path, e);
        }
    }

    @Override
    public boolean deletesDirectoriesRecursively() {
        return true;
    }

    @Override
    public synchronized void rename(String from, String to) throws IOException {
        requireConnected();
        try {
            sardine.move(url(from), url(to), false);
        } catch (IOException e) {
            throw davError("Move failed: " + from + " -> " + to, e);
        }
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

    private void requireConnected() throws IOException {
        if (!isConnected()) {
            throw new IOException("Not connected to the WebDAV server");
        }
    }

    /**
     * Builds an URL with every path segment percent-encoded (spaces, umlauts, #, ...).
     */
    private String url(String path) {
        String full = basePath + (path.startsWith("/") ? path : "/" + path);
        StringBuilder sb = new StringBuilder(baseUrl);
        String[] segments = full.split("/", -1);
        for (int i = 1; i < segments.length; i++) {
            sb.append('/');
            sb.append(URLEncoder.encode(segments[i], StandardCharsets.UTF_8).replace("+", "%20"));
        }
        if (sb.length() == baseUrl.length()) {
            sb.append('/');
        }
        return sb.toString();
    }

    private static String decode(String path) {
        if (path == null) {
            return "/";
        }
        try {
            return URLDecoder.decode(path.replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return path;
        }
    }

    private static String normalizeDir(String path) {
        String p = path.endsWith("/") ? path : path + "/";
        return p.replaceAll("/{2,}", "/");
    }

    private static RemoteException davError(String action, IOException e) {
        if (e instanceof RemoteException re) {
            return re;
        }
        if (e instanceof SardineException se) {
            String phrase = se.getResponsePhrase() == null ? "" : se.getResponsePhrase();
            return new RemoteException(action, "HTTP " + se.getStatusCode() + " " + phrase, e);
        }
        return new RemoteException(action, e.getMessage(), e);
    }
}
