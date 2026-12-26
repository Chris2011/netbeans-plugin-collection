package io.github.chris2011.netbeans.plugins.ftp.client.remote.smb;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnectionManager;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteException;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteClient;

import com.hierynomus.msdtyp.AccessMask;
import com.hierynomus.msfscc.FileAttributes;
import com.hierynomus.msfscc.fileinformation.FileIdBothDirectoryInformation;
import com.hierynomus.mserref.NtStatus;
import com.hierynomus.mssmb2.SMB2CreateDisposition;
import com.hierynomus.mssmb2.SMB2CreateOptions;
import com.hierynomus.mssmb2.SMB2ShareAccess;
import com.hierynomus.mssmb2.SMBApiException;
import com.hierynomus.smbj.SMBClient;
import com.hierynomus.smbj.auth.AuthenticationContext;
import com.hierynomus.smbj.connection.Connection;
import com.hierynomus.smbj.session.Session;
import com.hierynomus.smbj.share.DiskShare;
import com.hierynomus.smbj.share.File;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * SMB/CIFS client implementation using SMBJ.
 * <p>
 * Host format: {@code hostname} or {@code hostname/share}. User may be given as
 * {@code DOMAIN\\user}. Remote paths are presented as {@code /dir/file} relative to the share.
 */
public class SmbClient implements RemoteClient {

    private final FtpConnection connection;
    private final PropertyChangeSupport pcs;
    private SMBClient smbClient;
    private Connection smbConnection;
    private Session smbSession;
    private DiskShare share;
    private volatile boolean connected = false;
    private String currentDirectory = "/";

    public SmbClient(FtpConnection connection) {
        this.connection = connection;
        this.pcs = new PropertyChangeSupport(this);
    }

    @Override
    public synchronized boolean connect() throws IOException {
        if (isConnected()) {
            return true;
        }

        try {
            smbClient = new SMBClient();

            // Format can be: "hostname" or "hostname/sharename"
            String[] parts = connection.getHost().split("/", 2);
            String hostname = parts[0];
            String shareName = parts.length > 1 ? parts[1].replaceAll("/+$", "") : null;

            smbConnection = smbClient.connect(hostname, connection.getPort());

            String user = connection.getUsername() == null ? "" : connection.getUsername();
            String domain = null;
            int sep = user.indexOf('\\');
            if (sep > 0) {
                domain = user.substring(0, sep);
                user = user.substring(sep + 1);
            }
            String password = connection.getPassword() == null ? "" : connection.getPassword();
            AuthenticationContext authContext = new AuthenticationContext(user, password.toCharArray(), domain);
            smbSession = smbConnection.authenticate(authContext);

            if (shareName == null || shareName.isEmpty()) {
                // No share specified: try common Synology/NAS share names
                String[] commonShares = {"home", "homes", "public", "share", "data"};
                for (String tryShare : commonShares) {
                    try {
                        share = (DiskShare) smbSession.connectShare(tryShare);
                        break;
                    } catch (Exception e) {
                        // Try next share name
                    }
                }
                if (share == null) {
                    throw new RemoteException("No accessible share found",
                        "Please enter the share as hostname/share, e.g. 192.168.1.100/home");
                }
            } else {
                share = (DiskShare) smbSession.connectShare(shareName);
            }

            connected = true;
            connection.setConnected(true);

            // Fire event to notify all listeners
            pcs.firePropertyChange(PROP_CONNECTED, false, true);
            FtpConnectionManager.getInstance().fireConnectionStateChanged(connection);
            return true;

        } catch (Exception e) {
            closeQuietly();
            throw smbError("SMB connection failed", e);
        }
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
        try {
            if (share != null) {
                share.close();
            }
        } catch (Exception e) {
            // Ignore cleanup errors
        }
        try {
            if (smbSession != null) {
                smbSession.close();
            }
        } catch (Exception e) {
            // Ignore cleanup errors
        }
        try {
            if (smbConnection != null) {
                smbConnection.close();
            }
        } catch (Exception e) {
            // Ignore cleanup errors
        }
        if (smbClient != null) {
            smbClient.close();
        }
        share = null;
        smbSession = null;
        smbConnection = null;
        smbClient = null;
    }

    @Override
    public boolean isConnected() {
        return connected && smbConnection != null && smbConnection.isConnected();
    }

    @Override
    public synchronized List<FtpFile> listFiles(String path) throws IOException {
        requireConnected();
        String dir = toSmbPath(path);
        String displayDir = toDisplayPath(dir);

        try {
            List<FtpFile> result = new ArrayList<>();
            for (FileIdBothDirectoryInformation fileInfo : share.list(dir)) {
                String fileName = fileInfo.getFileName();
                if (fileName.equals(".") || fileName.equals("..")) {
                    continue;
                }
                boolean isDirectory = (fileInfo.getFileAttributes()
                    & FileAttributes.FILE_ATTRIBUTE_DIRECTORY.getValue()) != 0;
                long size = fileInfo.getEndOfFile();
                LocalDateTime modifiedTime = LocalDateTime.ofInstant(
                    Instant.ofEpochMilli(fileInfo.getLastWriteTime().toEpochMillis()),
                    ZoneId.systemDefault()
                );
                result.add(new FtpFile(fileName, RemoteClient.childPath(displayDir, fileName),
                    isDirectory, size, modifiedTime));
            }
            return result;
        } catch (Exception e) {
            throw smbError("Could not read directory: " + displayDir, e);
        }
    }

    @Override
    public synchronized boolean changeDirectory(String path) throws IOException {
        requireConnected();
        try {
            String dir = toSmbPath(path);
            if (dir.isEmpty() || share.folderExists(dir)) {
                currentDirectory = toDisplayPath(dir);
                return true;
            }
            return false;
        } catch (Exception e) {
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
        try (File file = share.openFile(
                toSmbPath(remotePath),
                EnumSet.of(AccessMask.GENERIC_READ),
                EnumSet.of(FileAttributes.FILE_ATTRIBUTE_NORMAL),
                EnumSet.of(SMB2ShareAccess.FILE_SHARE_READ),
                SMB2CreateDisposition.FILE_OPEN,
                EnumSet.of(SMB2CreateOptions.FILE_NON_DIRECTORY_FILE));
             InputStream inputStream = file.getInputStream()) {
            inputStream.transferTo(outputStream);
            return true;
        } catch (Exception e) {
            throw smbError("Download failed: " + remotePath, e);
        }
    }

    @Override
    public synchronized boolean uploadFile(String remotePath, InputStream inputStream) throws IOException {
        return write(remotePath, inputStream, SMB2CreateDisposition.FILE_OVERWRITE_IF, false);
    }

    @Override
    public boolean supportsAppend() {
        return true;
    }

    @Override
    public synchronized void appendFile(String remotePath, InputStream inputStream) throws IOException {
        write(remotePath, inputStream, SMB2CreateDisposition.FILE_OPEN_IF, true);
    }

    private boolean write(String remotePath, InputStream inputStream, SMB2CreateDisposition disposition,
            boolean append) throws IOException {
        requireConnected();
        try (File file = share.openFile(
                toSmbPath(remotePath),
                EnumSet.of(AccessMask.GENERIC_READ, AccessMask.GENERIC_WRITE),
                EnumSet.of(FileAttributes.FILE_ATTRIBUTE_NORMAL),
                EnumSet.of(SMB2ShareAccess.FILE_SHARE_READ),
                disposition,
                EnumSet.of(SMB2CreateOptions.FILE_NON_DIRECTORY_FILE));
             OutputStream outputStream = file.getOutputStream(append)) {
            inputStream.transferTo(outputStream);
            return true;
        } catch (Exception e) {
            throw smbError((append ? "Could not resume upload: " : "Upload failed: ")
                + remotePath, e);
        }
    }

    @Override
    public synchronized void createDirectory(String path) throws IOException {
        requireConnected();
        try {
            share.mkdir(toSmbPath(path));
        } catch (Exception e) {
            throw smbError("Could not create directory: " + path, e);
        }
    }

    @Override
    public synchronized void deleteFile(String path) throws IOException {
        requireConnected();
        try {
            share.rm(toSmbPath(path));
        } catch (Exception e) {
            throw smbError("Delete failed: " + path, e);
        }
    }

    @Override
    public synchronized void deleteDirectory(String path) throws IOException {
        requireConnected();
        try {
            share.rmdir(toSmbPath(path), true);
        } catch (Exception e) {
            throw smbError("Could not delete directory: " + path, e);
        }
    }

    @Override
    public boolean deletesDirectoriesRecursively() {
        return true;
    }

    @Override
    public synchronized void rename(String from, String to) throws IOException {
        requireConnected();
        try (com.hierynomus.smbj.share.DiskEntry entry = share.open(
                toSmbPath(from),
                EnumSet.of(AccessMask.DELETE, AccessMask.GENERIC_READ),
                null,
                SMB2ShareAccess.ALL,
                SMB2CreateDisposition.FILE_OPEN,
                null)) {
            entry.rename(toSmbPath(to), false);
        } catch (Exception e) {
            throw smbError("Move failed: " + from + " -> " + to, e);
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
            throw new IOException("Not connected to the SMB server");
        }
    }

    /**
     * "/dir/file" -> "dir\file" (SMB paths are relative to the share, no leading separator)
     */
    private static String toSmbPath(String path) {
        if (path == null) {
            return "";
        }
        String p = path.replace('\\', '/');
        while (p.startsWith("/")) {
            p = p.substring(1);
        }
        while (p.endsWith("/")) {
            p = p.substring(0, p.length() - 1);
        }
        return p.replace('/', '\\');
    }

    private static String toDisplayPath(String smbPath) {
        return "/" + smbPath.replace('\\', '/');
    }

    private static RemoteException smbError(String action, Exception e) {
        if (e instanceof RemoteException re) {
            return re;
        }
        for (Throwable c = e; c != null; c = c.getCause()) {
            if (c instanceof SMBApiException api) {
                NtStatus status = api.getStatus();
                String text = switch (status) {
                    case STATUS_ACCESS_DENIED -> "Permission denied";
                    case STATUS_OBJECT_NAME_NOT_FOUND, STATUS_OBJECT_PATH_NOT_FOUND -> "File or directory does not exist";
                    case STATUS_OBJECT_NAME_COLLISION -> "Already exists";
                    case STATUS_LOGON_FAILURE -> "Login failed";
                    case STATUS_BAD_NETWORK_NAME -> "Share does not exist";
                    case STATUS_DISK_FULL -> "Disk full";
                    case STATUS_SHARING_VIOLATION -> "File is in use by another process";
                    default -> "SMB error";
                };
                return new RemoteException(action, text + " (" + status.name() + ")", e);
            }
            if (c.getCause() == c) {
                break;
            }
        }
        return new RemoteException(action, e.getMessage(), e);
    }
}
