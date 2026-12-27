package io.github.chris2011.netbeans.plugins.nbsshfs.fileops;

import io.github.chris2011.netbeans.plugins.nbsshfs.connection.RemoteConnectionManager;
import io.github.chris2011.netbeans.plugins.nbsshfs.icons.RemoteIcons;
import io.github.chris2011.netbeans.plugins.nbsshfs.internal.NotificationUtils;
import java.nio.file.Files;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.SwingUtilities;
import org.openide.awt.NotificationDisplayer;
import org.openide.filesystems.FileChangeAdapter;
import org.openide.filesystems.FileEvent;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.RequestProcessor;

/** Listens for local file saves and uploads changes to the remote host. */
final class RemoteFileSaveListener extends FileChangeAdapter {

    private static final Logger LOG = Logger.getLogger(RemoteFileSaveListener.class.getName());
    private static final RequestProcessor RP = new RequestProcessor("RemoteFileSaveListener", 4);

    private final FileObject    localFile;
    private final RemoteFileObject remoteFile;
    private final boolean       showNotification;

    RemoteFileSaveListener(FileObject localFile, RemoteFileObject remoteFile, boolean showNotification) {
        this.localFile        = localFile;
        this.remoteFile       = remoteFile;
        this.showNotification = showNotification;
    }

    @Override
    public void fileChanged(FileEvent fe) {
        RP.post(() -> {
            RemoteConnectionManager mgr = RemoteConnectionManager.getInstance();
            try {
                byte[] content = Files.readAllBytes(FileUtil.toFile(localFile).toPath());
                if (mgr.uploadFile(remoteFile.getPath(), content)) {
                    if (showNotification) notifySuccess(mgr);
                } else if (!mgr.isConnected()) {
                    // SftpOperations already fired notifyDisconnected() → ReconnectHandler will appear
                    NotificationUtils.showError(
                            "Remote save failed: " + remoteFile.getName(),
                            "Connection lost. Reconnect to retry saving.");
                } else {
                    NotificationUtils.showError(
                            "Remote save failed: " + remoteFile.getName(),
                            "Upload failed. Check connection and permissions.");
                }
            } catch (Exception ex) {
                LOG.log(Level.WARNING, "Save error: " + remoteFile.getName(), ex);
                NotificationUtils.showError("Save error: " + remoteFile.getName(), ex);
            }
        });
    }

    private void notifySuccess(RemoteConnectionManager mgr) {
        SwingUtilities.invokeLater(() ->
            NotificationDisplayer.getDefault().notify(
                "Remote file saved",
                RemoteIcons.getNotificationIcon(),
                remoteFile.getName() + " saved to " + mgr.getUsername() + "@" + mgr.getHost(),
                null,
                NotificationDisplayer.Priority.LOW));
    }
}
