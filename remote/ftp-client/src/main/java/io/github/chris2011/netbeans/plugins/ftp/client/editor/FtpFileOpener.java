package io.github.chris2011.netbeans.plugins.ftp.client.editor;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.FtpIcons;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.RemoteErrors;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.SwingUtilities;
import org.openide.awt.NotificationDisplayer;
import org.openide.cookies.OpenCookie;
import org.openide.filesystems.FileChangeAdapter;
import org.openide.filesystems.FileEvent;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.util.RequestProcessor;

/**
 * Downloads a remote file into a temporary file, opens it in the editor and uploads it
 * again whenever it is saved.
 */
public class FtpFileOpener {

    private static final RequestProcessor RP = new RequestProcessor("FtpFileOpener", 1);

    public static void openFile(FtpFile ftpFile, FtpClient ftpClient) {
        RP.post(() -> {
            Path tempFile;
            try {
                Path tempDir = Files.createTempDirectory("ftp-client-");
                tempDir.toFile().deleteOnExit();
                tempFile = tempDir.resolve(ftpFile.getName());
                try (OutputStream out = Files.newOutputStream(tempFile)) {
                    ftpClient.downloadFile(ftpFile.getPath(), out);
                }
                tempFile.toFile().deleteOnExit();
            } catch (IOException ex) {
                RemoteErrors.showAndNotify("Download failed",
                    "Could not download " + ftpFile.getName() + " from the server", ex);
                return;
            }

            Path downloaded = tempFile;
            SwingUtilities.invokeLater(() -> {
                try {
                    FileObject fileObj = FileUtil.toFileObject(downloaded.toFile());
                    if (fileObj == null) {
                        throw new IOException("Temporary file not found: " + downloaded);
                    }
                    DataObject dataObj = DataObject.find(fileObj);
                    OpenCookie openCookie = dataObj.getLookup().lookup(OpenCookie.class);
                    if (openCookie == null) {
                        throw new IOException("No editor is available for this file type");
                    }
                    openCookie.open();
                    setupAutoSave(fileObj, ftpFile, ftpClient, downloaded);

                    NotificationDisplayer.getDefault().notify(
                        "File Opened",
                        FtpIcons.getNotificationIcon(),
                        "Opened " + ftpFile.getName() + " from remote server",
                        null,
                        NotificationDisplayer.Priority.LOW
                    );
                } catch (IOException ex) {
                    RemoteErrors.showAndNotify("Open failed",
                        "Could not open " + ftpFile.getName() + " in the editor", ex);
                }
            });
        });
    }

    private static void setupAutoSave(FileObject fileObj, FtpFile ftpFile, FtpClient ftpClient, Path tempFile) {
        AtomicBoolean uploadScheduled = new AtomicBoolean();
        fileObj.addFileChangeListener(new FileChangeAdapter() {
            @Override
            public void fileChanged(FileEvent fe) {
                // Coalesce bursts of change events into one upload
                if (!uploadScheduled.compareAndSet(false, true)) {
                    return;
                }
                RP.post(() -> {
                    uploadScheduled.set(false);
                    upload(ftpFile, ftpClient, tempFile);
                }, 200);
            }
        });
    }

    private static void upload(FtpFile ftpFile, FtpClient ftpClient, Path tempFile) {
        if (!Files.exists(tempFile)) {
            return;
        }
        if (!ftpClient.isConnected()) {
            RemoteErrors.showAndNotify("Save failed",
                "Could not save " + ftpFile.getName() + " to the server",
                new IOException("Disconnected. Please reconnect and save again."));
            return;
        }
        try (InputStream in = Files.newInputStream(tempFile)) {
            ftpClient.uploadFile(ftpFile.getPath(), in);
            SwingUtilities.invokeLater(() -> NotificationDisplayer.getDefault().notify(
                "File Saved",
                FtpIcons.getNotificationIcon(),
                "Auto-saved " + ftpFile.getName() + " to remote server",
                null
            ));
        } catch (IOException ex) {
            RemoteErrors.showAndNotify("Save failed",
                "Could not save " + ftpFile.getName() + " to the server", ex);
        }
    }
}
