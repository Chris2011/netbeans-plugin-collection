package io.github.chris2011.netbeans.plugins.ftp.client;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnectionManager;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;

import io.github.chris2011.netbeans.plugins.ftp.client.explorer.FtpExplorerTopComponent;

import java.util.ArrayList;
import javax.swing.SwingUtilities;
import org.openide.modules.ModuleInstall;
import org.openide.util.RequestProcessor;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * Cleans up when the module is disabled or uninstalled without restarting the IDE:
 * closes the explorer windows and disconnects all connections, so no object of the
 * unloaded module stays referenced by the IDE.
 */
public class FtpModuleInstall extends ModuleInstall {

    private static final long serialVersionUID = 1L;

    @Override
    public void uninstalled() {
        Runnable closeExplorers = () -> {
            for (TopComponent tc : new ArrayList<>(WindowManager.getDefault().getRegistry().getOpened())) {
                if (tc instanceof FtpExplorerTopComponent) {
                    tc.close(); // also disconnects (in the background)
                }
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            closeExplorers.run();
        } else {
            try {
                SwingUtilities.invokeAndWait(closeExplorers);
            } catch (Exception e) {
                // best effort while unloading
            }
        }
        // Connections without an open window (logout is a network call - not on the EDT)
        RequestProcessor.getDefault().post(() -> {
            for (FtpConnection connection : new ArrayList<>(FtpConnectionManager.getInstance().getConnections())) {
                FtpClient.removeInstance(connection);
            }
        });
    }
}
