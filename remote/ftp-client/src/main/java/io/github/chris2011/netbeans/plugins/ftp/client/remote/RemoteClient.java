package io.github.chris2011.netbeans.plugins.ftp.client.remote;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;

import java.beans.PropertyChangeListener;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;

/**
 * Common interface for all remote file system clients (FTP, SFTP, WebDAV, SMB, etc.)
 * <p>
 * Implementations report server side failures as {@link RemoteException} so the
 * server reply can be shown to the user.
 */
public interface RemoteClient {

    /**
     * Property name fired when connection is established
     */
    String PROP_CONNECTED = "connected";

    /**
     * Property name fired when connection is closed
     */
    String PROP_DISCONNECTED = "disconnected";

    /**
     * Connect to the remote server
     * @return true if connection successful
     * @throws IOException if connection fails
     */
    boolean connect() throws IOException;

    /**
     * Disconnect from the remote server
     */
    void disconnect();

    /**
     * Check if currently connected
     * @return true if connected
     */
    boolean isConnected();

    /**
     * List files in the specified path
     * @param path the remote path
     * @return list of files
     * @throws IOException if listing fails
     */
    List<FtpFile> listFiles(String path) throws IOException;

    /**
     * Change to the specified directory
     * @param path the remote path
     * @return true if successful
     * @throws IOException if operation fails
     */
    boolean changeDirectory(String path) throws IOException;

    /**
     * Get the current working directory
     * @return the current directory path
     * @throws IOException if operation fails
     */
    String getCurrentDirectory() throws IOException;

    /**
     * Download a file from the remote server
     * @param remotePath the path to the file on the remote server
     * @param outputStream the output stream to write the file content to
     * @return true if download successful
     * @throws IOException if download fails (with server reply)
     */
    boolean downloadFile(String remotePath, OutputStream outputStream) throws IOException;

    /**
     * Upload a file to the remote server, replacing an existing file.
     * @param remotePath the path where the file should be stored on the remote server
     * @param inputStream the input stream containing the file content
     * @return true if upload successful
     * @throws IOException if upload fails (with server reply)
     */
    boolean uploadFile(String remotePath, InputStream inputStream) throws IOException;

    /**
     * Create a directory. The parent directory must exist.
     * @param path the remote directory path
     * @throws IOException if the directory cannot be created (with server reply)
     */
    void createDirectory(String path) throws IOException;

    /**
     * Rename or move a file/directory on the server.
     * @param from existing remote path
     * @param to   new remote path (its parent directory must exist, target must not exist)
     * @throws IOException if the server refuses (with server reply)
     */
    void rename(String from, String to) throws IOException;

    /**
     * Delete a file.
     * @throws IOException if the server refuses (with server reply)
     */
    void deleteFile(String path) throws IOException;

    /**
     * Delete a directory. Unless {@link #deletesDirectoriesRecursively()} the directory must be empty.
     * @throws IOException if the server refuses (with server reply)
     */
    void deleteDirectory(String path) throws IOException;

    /**
     * @return true if {@link #deleteDirectory(String)} also removes the content
     */
    default boolean deletesDirectoriesRecursively() {
        return false;
    }

    /**
     * @return true if {@link #appendFile(String, InputStream)} is supported (resume of uploads)
     */
    default boolean supportsAppend() {
        return false;
    }

    /**
     * Append data to an existing remote file (used to resume interrupted uploads).
     */
    default void appendFile(String remotePath, InputStream inputStream) throws IOException {
        throw new RemoteException("Resuming uploads is not supported",
            getConnection().getProtocol().name());
    }

    /**
     * @return true if shell commands can be executed on the server
     */
    default boolean supportsCommandExecution() {
        return false;
    }

    /**
     * Execute a shell command on the server.
     */
    default CommandResult executeCommand(String command) throws IOException {
        throw new RemoteException("Server commands are not supported",
            getConnection().getProtocol().name());
    }

    /**
     * Get the connection configuration
     * @return the connection object
     */
    FtpConnection getConnection();

    /**
     * Add a property change listener
     * @param listener the listener
     */
    void addPropertyChangeListener(PropertyChangeListener listener);

    /**
     * Remove a property change listener
     * @param listener the listener
     */
    void removePropertyChangeListener(PropertyChangeListener listener);

    /**
     * Joins a directory path and a child name with exactly one slash.
     */
    static String childPath(String dir, String name) {
        if (dir == null || dir.isEmpty()) {
            return "/" + name;
        }
        return dir.endsWith("/") ? dir + name : dir + "/" + name;
    }
}
