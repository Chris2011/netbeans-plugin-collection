package io.github.chris2011.netbeans.plugins.ftp.client.remote.sftp;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnectionManager;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.CommandResult;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteException;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.RemoteErrors;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteClient;

import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.ChannelSftp;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.SftpATTRS;
import com.jcraft.jsch.SftpException;
import com.jcraft.jsch.UserInfo;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/**
 * SFTP client implementation using JSch. Supports remote command execution via an
 * SSH exec channel (used for packing/unpacking archives).
 */
public class SftpClient implements RemoteClient {

    private static final Logger LOG = Logger.getLogger(SftpClient.class.getName());

    private static final int CONNECT_TIMEOUT_MS = 15_000;
    private static final int KEEP_ALIVE_MS = 30_000;
    /** Maximum runtime of a remote command (packing large folders can take a while). */
    private static final long COMMAND_TIMEOUT_MS = 60L * 60L * 1000L;

    private final FtpConnection connection;
    private final PropertyChangeSupport pcs;
    private Session session;
    private ChannelSftp sftpChannel;
    private volatile boolean connected = false;

    public SftpClient(FtpConnection connection) {
        this.connection = connection;
        this.pcs = new PropertyChangeSupport(this);
    }

    @Override
    public synchronized boolean connect() throws IOException {
        if (isConnected()) {
            return true;
        }

        try {
            JSch jsch = new JSch();

            // Load (and create if necessary) the known_hosts file so accepted host keys are persisted
            File sshDir = new File(System.getProperty("user.home"), ".ssh");
            File knownHosts = new File(sshDir, "known_hosts");
            try {
                if (!knownHosts.exists()) {
                    sshDir.mkdirs();
                    knownHosts.createNewFile();
                }
                jsch.setKnownHosts(knownHosts.getAbsolutePath());
            } catch (IOException | JSchException e) {
                LOG.log(Level.INFO, "Cannot use known_hosts file {0}: {1}", new Object[]{knownHosts, e.getMessage()});
            }

            // Offer default private keys (unencrypted keys only, encrypted ones are skipped)
            for (String keyName : new String[]{"id_ed25519", "id_ecdsa", "id_rsa"}) {
                File key = new File(sshDir, keyName);
                if (key.isFile()) {
                    try {
                        jsch.addIdentity(key.getAbsolutePath());
                    } catch (JSchException e) {
                        LOG.log(Level.FINE, "Skipping key {0}: {1}", new Object[]{key, e.getMessage()});
                    }
                }
            }

            session = jsch.getSession(connection.getUsername(), connection.getHost(), connection.getPort());
            if (connection.getPassword() != null && !connection.getPassword().isEmpty()) {
                session.setPassword(connection.getPassword());
            }

            // Set user info for interactive prompts (host key verification, password, etc.)
            session.setUserInfo(new SftpUserInfo());

            java.util.Properties config = new java.util.Properties();
            config.put("StrictHostKeyChecking", "ask");
            // Password first if one is configured (servers limit the number of attempts)
            boolean hasPassword = connection.getPassword() != null && !connection.getPassword().isEmpty();
            config.put("PreferredAuthentications", hasPassword
                ? "password,keyboard-interactive,publickey"
                : "publickey,keyboard-interactive,password");
            session.setConfig(config);
            session.setServerAliveInterval(KEEP_ALIVE_MS);
            session.setServerAliveCountMax(3);

            session.connect(CONNECT_TIMEOUT_MS);

            sftpChannel = (ChannelSftp) session.openChannel("sftp");
            sftpChannel.connect(CONNECT_TIMEOUT_MS);

            connected = true;
            connection.setConnected(true);

            // Fire event to notify all listeners
            pcs.firePropertyChange(PROP_CONNECTED, false, true);
            FtpConnectionManager.getInstance().fireConnectionStateChanged(connection);
            return true;

        } catch (JSchException e) {
            closeQuietly();
            throw new RemoteException("SFTP connection failed", translateJSch(e), e);
        }
    }

    private static String translateJSch(JSchException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        if (msg.contains("Auth fail") || msg.contains("Auth cancel")) {
            return "Login failed (wrong username, password or key): " + msg;
        }
        if (msg.contains("reject HostKey") || msg.contains("HostKey has been changed")) {
            return "Host key was not accepted: " + msg;
        }
        return msg;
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
        if (sftpChannel != null && sftpChannel.isConnected()) {
            sftpChannel.disconnect();
        }
        if (session != null && session.isConnected()) {
            session.disconnect();
        }
    }

    @Override
    public boolean isConnected() {
        return connected && session != null && session.isConnected()
            && sftpChannel != null && sftpChannel.isConnected();
    }

    @Override
    public synchronized List<FtpFile> listFiles(String path) throws IOException {
        requireConnected();
        if (path == null || path.isEmpty()) {
            path = "/";
        }

        try {
            Vector<ChannelSftp.LsEntry> files = sftpChannel.ls(path);
            List<FtpFile> result = new ArrayList<>();

            for (ChannelSftp.LsEntry entry : files) {
                String fileName = entry.getFilename();
                if (fileName.equals(".") || fileName.equals("..")) {
                    continue;
                }
                String fullPath = RemoteClient.childPath(path, fileName);
                SftpATTRS attrs = entry.getAttrs();
                boolean isDirectory = attrs.isDir();
                if (attrs.isLink()) {
                    // Follow symbolic links so linked directories can be opened
                    try {
                        isDirectory = sftpChannel.stat(fullPath).isDir();
                    } catch (SftpException e) {
                        // Broken link - show as file
                    }
                }
                long size = attrs.getSize();
                // Convert Unix timestamp (seconds) to LocalDateTime
                LocalDateTime modifiedTime = LocalDateTime.ofInstant(
                    Instant.ofEpochSecond(Integer.toUnsignedLong(attrs.getMTime())),
                    ZoneId.systemDefault()
                );
                result.add(new FtpFile(fileName, fullPath, isDirectory, size, modifiedTime,
                    attrs.getPermissionsString()));
            }
            return result;

        } catch (SftpException e) {
            throw sftpError("Could not read directory: " + path, e);
        }
    }

    @Override
    public synchronized boolean changeDirectory(String path) throws IOException {
        requireConnected();
        try {
            sftpChannel.cd(path);
            return true;
        } catch (SftpException e) {
            return false;
        }
    }

    @Override
    public synchronized String getCurrentDirectory() throws IOException {
        requireConnected();
        try {
            return sftpChannel.pwd();
        } catch (SftpException e) {
            throw sftpError("Current directory unknown", e);
        }
    }

    @Override
    public synchronized boolean downloadFile(String remotePath, OutputStream outputStream) throws IOException {
        requireConnected();
        try {
            sftpChannel.get(remotePath, outputStream);
            return true;
        } catch (SftpException e) {
            throw sftpError("Download failed: " + remotePath, e);
        }
    }

    @Override
    public synchronized boolean uploadFile(String remotePath, InputStream inputStream) throws IOException {
        requireConnected();
        try {
            sftpChannel.put(inputStream, remotePath, ChannelSftp.OVERWRITE);
            return true;
        } catch (SftpException e) {
            throw sftpError("Upload failed: " + remotePath, e);
        }
    }

    @Override
    public boolean supportsAppend() {
        return true;
    }

    @Override
    public synchronized void appendFile(String remotePath, InputStream inputStream) throws IOException {
        requireConnected();
        try {
            sftpChannel.put(inputStream, remotePath, ChannelSftp.APPEND);
        } catch (SftpException e) {
            throw sftpError("Could not resume upload: " + remotePath, e);
        }
    }

    @Override
    public synchronized void createDirectory(String path) throws IOException {
        requireConnected();
        try {
            sftpChannel.mkdir(path);
        } catch (SftpException e) {
            throw sftpError("Could not create directory: " + path, e);
        }
    }

    @Override
    public synchronized void deleteFile(String path) throws IOException {
        requireConnected();
        try {
            sftpChannel.rm(path);
        } catch (SftpException e) {
            throw sftpError("Delete failed: " + path, e);
        }
    }

    @Override
    public synchronized void deleteDirectory(String path) throws IOException {
        requireConnected();
        try {
            sftpChannel.rmdir(path);
        } catch (SftpException e) {
            throw sftpError("Could not delete directory: " + path, e);
        }
    }

    @Override
    public synchronized void rename(String from, String to) throws IOException {
        requireConnected();
        try {
            sftpChannel.rename(from, to);
        } catch (SftpException e) {
            throw sftpError("Move failed: " + from + " -> " + to, e);
        }
    }

    @Override
    public boolean supportsCommandExecution() {
        return true;
    }

    /**
     * Runs a command through an SSH exec channel. Not synchronized on purpose: the exec
     * channel is independent of the SFTP channel, so browsing stays responsive.
     */
    @Override
    public CommandResult executeCommand(String command) throws IOException {
        Session s = session;
        if (!connected || s == null || !s.isConnected()) {
            throw new IOException("Not connected to the SFTP server");
        }
        ChannelExec channel = null;
        try {
            channel = (ChannelExec) s.openChannel("exec");
            channel.setCommand(command);
            channel.setInputStream(null);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ByteArrayOutputStream err = new ByteArrayOutputStream();
            channel.setOutputStream(out, true);
            channel.setErrStream(err, true);
            channel.connect(CONNECT_TIMEOUT_MS);

            long deadline = System.currentTimeMillis() + COMMAND_TIMEOUT_MS;
            while (!channel.isClosed()) {
                if (System.currentTimeMillis() > deadline) {
                    throw new RemoteException("The command timed out", command);
                }
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("Command cancelled", e);
                }
            }
            return new CommandResult(channel.getExitStatus(),
                out.toString(StandardCharsets.UTF_8),
                err.toString(StandardCharsets.UTF_8));
        } catch (JSchException e) {
            throw new RemoteException("The command could not be run", translateJSch(e), e);
        } finally {
            if (channel != null) {
                channel.disconnect();
            }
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
            if (connected) {
                // Session dropped by the server
                disconnect();
                throw new RemoteException("Connection to the SFTP server lost", "Session closed");
            }
            throw new IOException("Not connected to the SFTP server");
        }
    }

    private static RemoteException sftpError(String action, SftpException e) {
        String reason;
        switch (e.id) {
            case ChannelSftp.SSH_FX_NO_SUCH_FILE:
                reason = "File or directory does not exist";
                break;
            case ChannelSftp.SSH_FX_PERMISSION_DENIED:
                reason = "Permission denied";
                break;
            case ChannelSftp.SSH_FX_OP_UNSUPPORTED:
                reason = "Operation not supported by the server";
                break;
            case ChannelSftp.SSH_FX_NO_CONNECTION:
            case ChannelSftp.SSH_FX_CONNECTION_LOST:
                reason = "Connection lost";
                break;
            default:
                reason = "SFTP error";
        }
        String detail = e.getMessage() == null ? "" : e.getMessage();
        return new RemoteException(action, reason + " (code " + e.id + "): " + detail, e);
    }

    /**
     * UserInfo implementation for handling SSH prompts (host key verification, passwords, etc.)
     */
    private class SftpUserInfo implements UserInfo {

        @Override
        public String getPassphrase() {
            return null; // Encrypted keys are not supported
        }

        @Override
        public String getPassword() {
            return connection.getPassword();
        }

        @Override
        public boolean promptPassword(String message) {
            return connection.getPassword() != null && !connection.getPassword().isEmpty();
        }

        @Override
        public boolean promptPassphrase(String message) {
            return false;
        }

        @Override
        public boolean promptYesNo(String message) {
            // Called for host key verification
            final boolean[] result = new boolean[1];
            Runnable ask = () -> {
                int response = JOptionPane.showConfirmDialog(
                    null,
                    message + "\n\nConnect anyway?",
                    "Verify SSH host key",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
                );
                result[0] = (response == JOptionPane.YES_OPTION);
            };
            try {
                if (SwingUtilities.isEventDispatchThread()) {
                    ask.run();
                } else {
                    SwingUtilities.invokeAndWait(ask);
                }
                return result[0];
            } catch (Exception e) {
                return false;
            }
        }

        @Override
        public void showMessage(String message) {
            RemoteErrors.showMessage("SSH message", message, JOptionPane.INFORMATION_MESSAGE);
        }
    }
}
