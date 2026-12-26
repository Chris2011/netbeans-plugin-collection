package io.github.chris2011.netbeans.plugins.ftp.client.remote.gdrive;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnectionManager;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteException;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteClient;

import com.google.api.client.auth.oauth2.Credential;
import com.google.api.client.extensions.java6.auth.oauth2.AuthorizationCodeInstalledApp;
import com.google.api.client.extensions.jetty.auth.oauth2.LocalServerReceiver;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleClientSecrets;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.googleapis.json.GoogleJsonResponseException;
import com.google.api.client.http.InputStreamContent;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.client.util.store.FileDataStoreFactory;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.DriveScopes;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.FileList;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/**
 * Google Drive client implementation using Google Drive API v3 with OAuth2.
 * <p>
 * Drive is ID based; this client maps slash separated name paths ("/Folder/file.txt")
 * to file IDs and caches the mapping.
 */
public class GoogleDriveClient implements RemoteClient {

    private static final Logger LOG = Logger.getLogger(GoogleDriveClient.class.getName());

    private static final String APPLICATION_NAME = "NetBeans FTP Client";
    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();
    private static final String FOLDER_MIME = "application/vnd.google-apps.folder";
    private static final String GOOGLE_APPS_PREFIX = "application/vnd.google-apps.";
    // Use full drive access like Cyberduck (not just DRIVE_FILE which is restricted to app-created files)
    private static final List<String> SCOPES = Collections.singletonList(DriveScopes.DRIVE);

    private final FtpConnection connection;
    private final PropertyChangeSupport pcs;
    private Drive driveService;
    private volatile boolean connected = false;
    private String currentDirectory = "/";
    /** normalized path -> file id */
    private final Map<String, String> idCache = new ConcurrentHashMap<>();
    /** normalized path -> mime type */
    private final Map<String, String> mimeCache = new ConcurrentHashMap<>();

    public GoogleDriveClient(FtpConnection connection) {
        this.connection = connection;
        this.pcs = new PropertyChangeSupport(this);
    }

    @Override
    public synchronized boolean connect() throws IOException {
        if (isConnected()) {
            return true;
        }

        try {
            final NetHttpTransport httpTransport = GoogleNetHttpTransport.newTrustedTransport();
            Credential credential = getCredentials(httpTransport);

            driveService = new Drive.Builder(httpTransport, JSON_FACTORY, credential)
                .setApplicationName(APPLICATION_NAME)
                .build();

            // Test connection
            driveService.files().list()
                .setPageSize(1)
                .setFields("files(id, name)")
                .execute();

            idCache.clear();
            mimeCache.clear();
            idCache.put("/", "root");
            mimeCache.put("/", FOLDER_MIME);

            connected = true;
            connection.setConnected(true);

            // Fire event to notify all listeners
            pcs.firePropertyChange(PROP_CONNECTED, false, true);
            FtpConnectionManager.getInstance().fireConnectionStateChanged(connection);
            return true;

        } catch (Exception e) {
            LOG.log(Level.INFO, "Google Drive connection failed", e);
            driveService = null;
            throw driveError("Google Drive connection failed", e);
        }
    }

    private void showOAuthInfo() {
        SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
            null,
            "Google Drive login\n\n"
                + "Your browser opens for the login.\n"
                + "Please log in with your Google account and allow access.",
            "Google Drive Login",
            JOptionPane.INFORMATION_MESSAGE
        ));
    }

    private Credential getCredentials(final NetHttpTransport httpTransport) throws IOException {
        // "Installed application" flow: own OAuth client of the connection, else the built-in one
        GoogleOAuthClient client = GoogleOAuthClient.forConnection(connection);
        if (client == null) {
            throw new RemoteException("Google Drive connection is not set up",
                "Please enter the client ID and client secret of your own OAuth app in the connection settings "
                    + "(Google Cloud Console, type \"Desktop app\").");
        }
        String clientId = client.getClientId();
        GoogleClientSecrets.Details details = new GoogleClientSecrets.Details()
            .setClientId(clientId)
            .setClientSecret(client.getClientSecret());
        GoogleClientSecrets clientSecrets = new GoogleClientSecrets().setInstalled(details);

        java.io.File tokenDir = new java.io.File(System.getProperty("user.home"), ".netbeans-ftp-client/tokens");
        if (!tokenDir.exists() && !tokenDir.mkdirs()) {
            throw new IOException("Could not create token directory: " + tokenDir);
        }

        GoogleAuthorizationCodeFlow flow = new GoogleAuthorizationCodeFlow.Builder(
            httpTransport, JSON_FACTORY, clientSecrets, SCOPES)
            .setDataStoreFactory(new FileDataStoreFactory(tokenDir))
            .setAccessType("offline")
            .build();

        // One token per connection (several Google accounts) and client: a token only works with the client
        // that issued it, so changing the Client-ID asks for a new login instead of failing with invalid_grant
        String tokenKey = connection.getId() + "@" + clientId;
        // Only announce the browser login if there is no stored token yet
        if (flow.loadCredential(tokenKey) == null) {
            showOAuthInfo();
        }
        // Free port chosen automatically (a fixed port fails if it is in use)
        LocalServerReceiver receiver = new LocalServerReceiver.Builder().build();
        return new AuthorizationCodeInstalledApp(flow, receiver).authorize(tokenKey);
    }

    @Override
    public synchronized void disconnect() {
        boolean wasConnected = connected;
        connected = false;
        driveService = null;
        idCache.clear();
        mimeCache.clear();
        connection.setConnected(false);

        if (wasConnected) {
            // Fire event to notify all listeners
            pcs.firePropertyChange(PROP_DISCONNECTED, true, false);
            FtpConnectionManager.getInstance().fireConnectionStateChanged(connection);
        }
    }

    @Override
    public boolean isConnected() {
        return connected && driveService != null;
    }

    @Override
    public synchronized List<FtpFile> listFiles(String path) throws IOException {
        requireConnected();
        String dir = normalize(path);
        try {
            String folderId = resolveId(dir);
            List<FtpFile> ftpFiles = new ArrayList<>();
            String pageToken = null;
            do {
                FileList result = driveService.files().list()
                    .setQ("'" + escape(folderId) + "' in parents and trashed = false")
                    .setPageSize(1000)
                    .setPageToken(pageToken)
                    .setFields("nextPageToken, files(id, name, mimeType, size, modifiedTime)")
                    .execute();
                if (result.getFiles() != null) {
                    for (File file : result.getFiles()) {
                        String filePath = RemoteClient.childPath(dir, file.getName());
                        idCache.put(filePath, file.getId());
                        mimeCache.put(filePath, file.getMimeType());
                        ftpFiles.add(toFtpFile(file, filePath));
                    }
                }
                pageToken = result.getNextPageToken();
            } while (pageToken != null);
            return ftpFiles;
        } catch (IOException e) {
            throw driveError("Could not read directory: " + dir, e);
        }
    }

    private static FtpFile toFtpFile(File file, String filePath) {
        boolean isDirectory = FOLDER_MIME.equals(file.getMimeType());
        long size = file.getSize() != null ? file.getSize() : 0;
        com.google.api.client.util.DateTime modified = file.getModifiedTime();
        LocalDateTime modifiedTime = modified != null
            ? LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(modified.getValue()), ZoneId.systemDefault())
            : LocalDateTime.now();
        return new FtpFile(file.getName(), filePath, isDirectory, size, modifiedTime);
    }

    @Override
    public synchronized boolean changeDirectory(String path) throws IOException {
        requireConnected();
        try {
            String dir = normalize(path);
            resolveId(dir);
            currentDirectory = dir;
            return true;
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
        String path = normalize(remotePath);
        try {
            String fileId = resolveId(path);
            String mime = mimeCache.get(path);
            if (mime != null && mime.startsWith(GOOGLE_APPS_PREFIX)) {
                throw new RemoteException("Download failed: " + path,
                    "Google Docs/Sheets/Slides documents cannot be downloaded directly");
            }
            try (InputStream inputStream = driveService.files().get(fileId).executeMediaAsInputStream()) {
                inputStream.transferTo(outputStream);
            }
            return true;
        } catch (IOException e) {
            throw driveError("Download failed: " + path, e);
        }
    }

    @Override
    public synchronized boolean uploadFile(String remotePath, InputStream inputStream) throws IOException {
        requireConnected();
        String path = normalize(remotePath);
        try {
            String parentId = resolveId(parentOf(path));
            String fileName = nameOf(path);
            InputStreamContent content = new InputStreamContent("application/octet-stream", inputStream);

            File existing = findChild(parentId, fileName);
            File file;
            if (existing != null && !FOLDER_MIME.equals(existing.getMimeType())) {
                // Replace content instead of creating a duplicate file with the same name
                file = driveService.files().update(existing.getId(), new File(), content)
                    .setFields("id, name, mimeType")
                    .execute();
            } else {
                File metadata = new File();
                metadata.setName(fileName);
                metadata.setParents(Collections.singletonList(parentId));
                file = driveService.files().create(metadata, content)
                    .setFields("id, name, mimeType")
                    .execute();
            }
            idCache.put(path, file.getId());
            mimeCache.put(path, file.getMimeType() != null ? file.getMimeType() : "application/octet-stream");
            return true;
        } catch (IOException e) {
            throw driveError("Upload failed: " + path, e);
        }
    }

    @Override
    public synchronized void createDirectory(String path) throws IOException {
        requireConnected();
        String dir = normalize(path);
        try {
            String parentId = resolveId(parentOf(dir));
            File metadata = new File();
            metadata.setName(nameOf(dir));
            metadata.setMimeType(FOLDER_MIME);
            metadata.setParents(Collections.singletonList(parentId));
            File folder = driveService.files().create(metadata).setFields("id").execute();
            idCache.put(dir, folder.getId());
            mimeCache.put(dir, FOLDER_MIME);
        } catch (IOException e) {
            throw driveError("Could not create directory: " + dir, e);
        }
    }

    @Override
    public synchronized void deleteFile(String path) throws IOException {
        trash(path);
    }

    @Override
    public synchronized void deleteDirectory(String path) throws IOException {
        trash(path);
    }

    @Override
    public boolean deletesDirectoriesRecursively() {
        return true;
    }

    /** Google Drive: entries are moved to the trash, not deleted permanently. */
    private void trash(String path) throws IOException {
        requireConnected();
        String norm = normalize(path);
        try {
            File metadata = new File();
            metadata.setTrashed(true);
            driveService.files().update(resolveId(norm), metadata).setFields("id").execute();
            idCache.keySet().removeIf(k -> k.equals(norm) || k.startsWith(norm + "/"));
            mimeCache.keySet().removeIf(k -> k.equals(norm) || k.startsWith(norm + "/"));
        } catch (IOException e) {
            throw driveError("Delete failed: " + norm, e);
        }
    }

    @Override
    public synchronized void rename(String from, String to) throws IOException {
        requireConnected();
        String src = normalize(from);
        String dst = normalize(to);
        try {
            String id = resolveId(src);
            String oldParent = resolveId(parentOf(src));
            String newParent = resolveId(parentOf(dst));
            File metadata = new File();
            metadata.setName(nameOf(dst));
            Drive.Files.Update update = driveService.files().update(id, metadata).setFields("id, name, mimeType");
            if (!oldParent.equals(newParent)) {
                update.setAddParents(newParent).setRemoveParents(oldParent);
            }
            File moved = update.execute();
            // Forget cached ids below the old path
            idCache.keySet().removeIf(k -> k.equals(src) || k.startsWith(src + "/"));
            mimeCache.keySet().removeIf(k -> k.equals(src) || k.startsWith(src + "/"));
            idCache.put(dst, moved.getId());
            mimeCache.put(dst, moved.getMimeType());
        } catch (IOException e) {
            throw driveError("Move failed: " + src + " -> " + dst, e);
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

    // ------------------------------------------------------------------ helpers

    private void requireConnected() throws IOException {
        if (!isConnected()) {
            throw new IOException("Not connected to Google Drive");
        }
    }

    private String resolveId(String path) throws IOException {
        String norm = normalize(path);
        if ("/".equals(norm)) {
            return "root";
        }
        String cached = idCache.get(norm);
        if (cached != null) {
            return cached;
        }
        String parentId = resolveId(parentOf(norm));
        File child = findChild(parentId, nameOf(norm));
        if (child == null) {
            throw new RemoteException("Not found: " + norm, "Google Drive: file or folder does not exist");
        }
        idCache.put(norm, child.getId());
        mimeCache.put(norm, child.getMimeType());
        return child.getId();
    }

    private File findChild(String parentId, String name) throws IOException {
        FileList result = driveService.files().list()
            .setQ("'" + escape(parentId) + "' in parents and name = '" + escape(name) + "' and trashed = false")
            .setPageSize(10)
            .setFields("files(id, name, mimeType, size, modifiedTime)")
            .execute();
        List<File> files = result.getFiles();
        return files == null || files.isEmpty() ? null : files.get(0);
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("'", "\\'");
    }

    private static String normalize(String path) {
        if (path == null || path.isBlank()) {
            return "/";
        }
        String p = path.replaceAll("/{2,}", "/");
        if (!p.startsWith("/")) {
            p = "/" + p;
        }
        if (p.length() > 1 && p.endsWith("/")) {
            p = p.substring(0, p.length() - 1);
        }
        return p;
    }

    private static String parentOf(String norm) {
        int idx = norm.lastIndexOf('/');
        return idx <= 0 ? "/" : norm.substring(0, idx);
    }

    private static String nameOf(String norm) {
        return norm.substring(norm.lastIndexOf('/') + 1);
    }

    private static RemoteException driveError(String action, Exception e) {
        if (e instanceof RemoteException re) {
            return re;
        }
        if (e instanceof GoogleJsonResponseException gjre) {
            String detail = gjre.getDetails() != null ? gjre.getDetails().getMessage() : gjre.getStatusMessage();
            return new RemoteException(action, "HTTP " + gjre.getStatusCode() + ": " + detail, e);
        }
        return new RemoteException(action, e.getMessage(), e);
    }
}
