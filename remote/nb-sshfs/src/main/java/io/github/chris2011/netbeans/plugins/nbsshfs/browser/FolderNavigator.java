package io.github.chris2011.netbeans.plugins.nbsshfs.browser;

import io.github.chris2011.netbeans.plugins.nbsshfs.connection.RemoteConnectionManager;
import io.github.chris2011.netbeans.plugins.nbsshfs.fileops.RemoteFileObject;
import io.github.chris2011.netbeans.plugins.nbsshfs.internal.PathUtils;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.SwingWorker;

/**
 * Handles remote directory navigation asynchronously.
 * Calls back on the EDT via the supplied consumers.
 */
class FolderNavigator {

    private String currentPath = "/";

    interface Callbacks {
        void onLoadStart(String path);
        void onLoadDone(String path, List<RemoteFileObject> entries);
        void onLoadError(String message);
    }

    String getCurrentPath() { return currentPath; }

    void navigate(String rawPath, Callbacks cb) {
        String target = resolve(rawPath);
        cb.onLoadStart(target);

        new SwingWorker<List<RemoteFileObject>, Void>() {
            @Override protected List<RemoteFileObject> doInBackground() {
                return RemoteConnectionManager.getInstance().listFiles(target);
            }
            @Override protected void done() {
                try {
                    currentPath = target;
                    cb.onLoadDone(target, get());
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    cb.onLoadError(cause.getMessage());
                }
            }
        }.execute();
    }

    void navigateUp(Callbacks cb) {
        navigate(PathUtils.parent(currentPath), cb);
    }

    void navigateInto(String name, Callbacks cb) {
        navigate(PathUtils.join(currentPath, name), cb);
    }

    // -------------------------------------------------------------------------

    private String resolve(String raw) {
        if (raw == null || raw.isEmpty()) return "/";
        String p = raw.trim();
        if (!p.startsWith("/")) p = PathUtils.join(currentPath, p);
        return PathUtils.normalize(p);
    }
}
