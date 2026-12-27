package io.github.chris2011.netbeans.plugins.nbsshfs.ui;

import io.github.chris2011.netbeans.plugins.nbsshfs.browser.RemoteFolderBrowserDialog;
import io.github.chris2011.netbeans.plugins.nbsshfs.connection.RemoteConnectionConfig;
import io.github.chris2011.netbeans.plugins.nbsshfs.ui.SshAuthenticator.ConnectionParams;
import java.awt.Frame;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import org.netbeans.api.progress.ProgressHandle;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.Exceptions;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;
import org.openide.util.RequestProcessor;
import org.openide.util.Utilities;
import org.openide.windows.WindowManager;

@NbBundle.Messages(value = {"ACT_Open=Open Remote Folder as Project"})
@ActionID(id = "io.github.chris2011.netbeans.plugins.nbsshfs.SshFsProjectToolsAction", category = "Project")
@ActionRegistration(displayName = "#ACT_Open", iconBase = "io/github/chris2011/netbeans/plugins/nbsshfs/remote.png", lazy = true)
@ActionReferences({
    @ActionReference(path = "Menu/File",      position = 300),
    @ActionReference(path = "Toolbars/File",  position = 300)
})
public final class OpenSshFsFolderAsProjectAction extends AbstractAction {

    public OpenSshFsFolderAsProjectAction() {
        this(Utilities.actionsGlobalContext());
    }

    public OpenSshFsFolderAsProjectAction(Lookup lkp) {
        putValue(NAME, NbBundle.getMessage(OpenSshFsFolderAsProjectAction.class, "ACT_Open"));
    }

    @Override
    public void actionPerformed(ActionEvent ae) {
        ConnectionParams params = SshAuthenticator.showConnectionDialog();
        if (params == null) return;
        RequestProcessor.getDefault().post(() -> connectAndOpen(params));
    }

    // -------------------------------------------------------------------------

    private void connectAndOpen(ConnectionParams params) {
        ProgressHandle progress = ProgressHandle.createHandle(
                "Connecting to " + params.username() + "@" + params.host() + "...");
        progress.start();
        try {
            String password = SshAuthenticator.authenticate(params, progress);
            if (password == null) return;

            RemoteConnectionConfig.upsert(params.host(), params.port(), params.username(), password, "/");

            String startPath = lastUsedPath(params.host(), params.username());
            final String[] selectedPath = {null};
            try {
                SwingUtilities.invokeAndWait(() -> {
                    Frame mainFrame = WindowManager.getDefault().getMainWindow();
                    RemoteFolderBrowserDialog browser =
                            new RemoteFolderBrowserDialog(mainFrame, startPath);
                    browser.setVisible(true);
                    selectedPath[0] = browser.getSelectedPath();
                });
            } catch (InterruptedException | java.lang.reflect.InvocationTargetException ex) {
                Exceptions.printStackTrace(ex);
                return;
            }

            if (selectedPath[0] == null) return;

            RemoteConnectionConfig.updateLastPath(
                    params.host(), params.port(), params.username(), selectedPath[0]);

            progress.progress("Opening project...");
            ProjectOpener.open(params.username(), params.host(), selectedPath[0]);

        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
            SwingUtilities.invokeLater(() ->
                JOptionPane.showMessageDialog(null,
                        "Connection failed: " + ex.getMessage(),
                        "SSH Error", JOptionPane.ERROR_MESSAGE));
        } finally {
            progress.finish();
        }
    }

    private static String lastUsedPath(String host, String username) {
        List<io.github.chris2011.netbeans.plugins.nbsshfs.connection.ConnectionProfile> saved =
                RemoteConnectionConfig.load();
        return saved.stream()
                .filter(p -> p.host.equals(host) && p.username.equals(username))
                .map(p -> p.lastPath)
                .findFirst().orElse("/");
    }

    @Override
    public Object clone() throws CloneNotSupportedException { return super.clone(); }
}
