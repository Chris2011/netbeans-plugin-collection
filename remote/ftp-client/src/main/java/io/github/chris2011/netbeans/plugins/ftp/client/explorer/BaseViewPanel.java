package io.github.chris2011.netbeans.plugins.ftp.client.explorer;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.RemoteErrors;

import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import org.openide.awt.StatusDisplayer;
import org.openide.util.RequestProcessor;

public abstract class BaseViewPanel extends JPanel {

    /** Remote listings never run on the EDT. */
    protected static final RequestProcessor RP = new RequestProcessor("FtpViewLoader", 2);

    /** Explorer window this view belongs to; set by {@link #attach(FtpExplorerTopComponent)}. */
    protected FtpExplorerTopComponent parentComponent;

    /**
     * Views are created by the form of {@link FtpExplorerTopComponent} (no-arg constructor,
     * so the GUI builder can instantiate them) and attached afterwards.
     */
    public void attach(FtpExplorerTopComponent parent) {
        this.parentComponent = parent;
        onAttach();
    }

    /** Hook for setup that needs the explorer window (e.g. drag and drop). */
    protected void onAttach() {
    }

    public abstract void refresh();

    public abstract void clear();

    /**
     * Reloads the given directory wherever it is shown, keeping the current navigation.
     */
    public abstract void refreshPath(String path);

    /**
     * @return the directory the user is currently looking at (target for uploads)
     */
    public abstract String getCurrentDirectory();

    /**
     * Reloads everything that is shown (e.g. after toggling hidden files), keeping the navigation.
     */
    public abstract void reloadAll();

    /**
     * Lists a directory for display: hidden entries (name starting with ".") are left out
     * unless the user wants to see them.
     */
    protected List<FtpFile> listFiles(String path) throws IOException {
        List<FtpFile> files = parentComponent.listFiles(path);
        if (parentComponent.isShowHidden()) {
            return files;
        }
        List<FtpFile> visible = new java.util.ArrayList<>(files.size());
        for (FtpFile f : files) {
            if (!f.getName().startsWith(".")) {
                visible.add(f);
            }
        }
        return visible;
    }

    /**
     * @return false as long as the view is not attached (e.g. while the GUI builder renders it)
     */
    protected boolean isConnected() {
        return parentComponent != null && parentComponent.isConnected();
    }

    /**
     * Lists a directory in the background and delivers the result on the EDT.
     * Failures are shown to the user including the server reply.
     */
    protected void listAsync(String path, Consumer<List<FtpFile>> onSuccess, Runnable onFailure) {
        StatusDisplayer.getDefault().setStatusText("Loading " + path + " …");
        RP.post(() -> {
            try {
                List<FtpFile> files = listFiles(path);
                SwingUtilities.invokeLater(() -> {
                    StatusDisplayer.getDefault().setStatusText("");
                    onSuccess.accept(files);
                });
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    StatusDisplayer.getDefault().setStatusText("Error loading " + path);
                    if (onFailure != null) {
                        onFailure.run();
                    }
                });
                if (isConnected()) {
                    RemoteErrors.show("Read directory", "Could not read directory " + path, e);
                }
            }
        });
    }
}
