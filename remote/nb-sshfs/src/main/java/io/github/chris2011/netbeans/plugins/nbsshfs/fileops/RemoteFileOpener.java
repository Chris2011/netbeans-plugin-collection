package io.github.chris2011.netbeans.plugins.nbsshfs.fileops;

import io.github.chris2011.netbeans.plugins.nbsshfs.connection.RemoteConnectionManager;
import io.github.chris2011.netbeans.plugins.nbsshfs.internal.NotificationUtils;
import io.github.chris2011.netbeans.plugins.nbsshfs.internal.TempFileUtils;
import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.Preferences;
import javax.swing.SwingUtilities;
import org.openide.cookies.OpenCookie;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.util.NbPreferences;
import org.openide.util.RequestProcessor;

public final class RemoteFileOpener {

    public static final String PREF_SHOW_SAVE_NOTIFICATION = "showRemoteSaveNotification";

    private static final Logger LOG = Logger.getLogger(RemoteFileOpener.class.getName());
    private static final RequestProcessor RP = new RequestProcessor("RemoteFileOpener", 4);
    private static final ConcurrentHashMap<String, FileObject> openedFiles = new ConcurrentHashMap<>();

    private RemoteFileOpener() {}

    public static Preferences prefs() {
        return NbPreferences.forModule(RemoteFileOpener.class);
    }

    public static boolean isShowSaveNotification() {
        return prefs().getBoolean(PREF_SHOW_SAVE_NOTIFICATION, true);
    }

    /** Opens a remote file in the NetBeans editor. Downloads to stable temp path first. */
    public static void openFile(RemoteFileObject remoteFile) {
        FileObject existing = openedFiles.get(remoteFile.getPath());
        if (existing != null && existing.isValid()) {
            bringToFront(remoteFile.getPath(), existing);
            return;
        }

        RP.post(() -> downloadAndOpen(remoteFile));
    }

    // -------------------------------------------------------------------------

    private static void bringToFront(String remotePath, FileObject fo) {
        SwingUtilities.invokeLater(() -> {
            try {
                DataObject dob = DataObject.find(fo);
                OpenCookie oc = dob.getLookup().lookup(OpenCookie.class);
                if (oc != null) { oc.open(); return; }
            } catch (Exception ignored) {}
            openedFiles.remove(remotePath);
        });
    }

    private static void downloadAndOpen(RemoteFileObject remoteFile) {
        RemoteConnectionManager mgr = RemoteConnectionManager.getInstance();
        try {
            String appDir = "nb-sshfs/" + TempFileUtils.sanitizeHost(mgr.getUsername(), mgr.getHost());
            Path tempFile = TempFileUtils.stableFile(appDir, remoteFile.getPath());

            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            if (!mgr.downloadFile(remoteFile.getPath(), baos)) {
                NotificationUtils.showError(
                        "Failed to download: " + remoteFile.getName(),
                        "Download operation failed. Check file permissions.");
                return;
            }

            try (FileOutputStream fos = new FileOutputStream(tempFile.toFile())) {
                fos.write(baos.toByteArray());
            }

            SwingUtilities.invokeLater(() -> openInEditor(remoteFile, tempFile));

        } catch (IOException ex) {
            LOG.log(Level.WARNING, "Error downloading: " + remoteFile.getName(), ex);
            NotificationUtils.showError("Error downloading: " + remoteFile.getName(), ex);
        }
    }

    private static void openInEditor(RemoteFileObject remoteFile, Path tempFile) {
        try {
            FileUtil.refreshFor(tempFile.toFile());
            FileObject fo = FileUtil.toFileObject(tempFile.toFile());
            if (fo == null) {
                NotificationUtils.showError("Cannot locate temp file", tempFile.toString());
                return;
            }
            openedFiles.put(remoteFile.getPath(), fo);
            DataObject dob = DataObject.find(fo);
            OpenCookie oc = dob.getLookup().lookup(OpenCookie.class);
            if (oc != null) {
                oc.open();
                fo.addFileChangeListener(
                        new RemoteFileSaveListener(fo, remoteFile, isShowSaveNotification()));
            } else {
                NotificationUtils.showError(
                        "No editor for: " + remoteFile.getName(), "File type not supported.");
            }
        } catch (Exception ex) {
            LOG.log(Level.WARNING, "Failed to open: " + remoteFile.getName(), ex);
            NotificationUtils.showError("Failed to open: " + remoteFile.getName(), ex);
        }
    }
}
