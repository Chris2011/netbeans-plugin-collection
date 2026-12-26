package io.github.chris2011.netbeans.plugins.ftp.client.services;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnectionDialog;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnectionManager;
import io.github.chris2011.netbeans.plugins.ftp.client.explorer.FtpExplorerTopComponent;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.FtpIcons;

import java.awt.Image;
import java.awt.event.ActionEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import org.netbeans.api.progress.ProgressHandle;
import org.openide.awt.NotificationDisplayer;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.Children;
import org.openide.nodes.Node;
import org.openide.util.RequestProcessor;
import org.openide.util.WeakListeners;
import org.openide.util.lookup.Lookups;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

public class FtpConnectionNode extends AbstractNode {

    private static final RequestProcessor RP = new RequestProcessor("FtpConnectionNode", 10);

    private final FtpConnection connection;

    private final Action openExplorerAction = new OpenExplorerAction();
    private final Action connectAndOpenAction = new ConnectAndOpenAction();
    private final PropertyChangeListener connectionListener = this::onConnectionPropertyChange;

    public FtpConnectionNode(FtpConnection connection) {
        super(Children.LEAF, Lookups.singleton(connection));
        this.connection = connection;
        setName(connection.getName());
        setDisplayName(connection.getDisplayName());
        connection.addPropertyChangeListener(WeakListeners.propertyChange(connectionListener, connection));
        updatePresentation();
    }

    @Override
    public Action[] getActions(boolean context) {
        if (connection.isConnected()) {
            return new Action[]{
                openExplorerAction,
                new DisconnectAction(),
                null,
                new EditConnectionAction(),
                new RemoveConnectionAction()
            };
        } else {
            return new Action[]{
                connectAndOpenAction,
                null,
                new EditConnectionAction(),
                new RemoveConnectionAction()
            };
        }
    }

    @Override
    public Action getPreferredAction() {
        return connection.isConnected() ? openExplorerAction : connectAndOpenAction;
    }

    @Override
    public Image getIcon(int type) {
        Image icon = FtpIcons.getConnectionImage(connection.isConnected());
        return icon != null ? icon : super.getIcon(type);
    }

    @Override
    public Image getOpenedIcon(int type) {
        return getIcon(type);
    }

    @Override
    public String getHtmlDisplayName() {
        boolean connected = connection.isConnected();
        String statusColor = connected ? "#388E3C" : "#757575";
        String statusText = connected ? "(connected)" : "(disconnected)";

        return connection.getName() + " <font color='" + statusColor + "'>" + statusText + "</font>";
    }

    @Override
    public boolean canDestroy() {
        return true; // Allow deletion via DEL key
    }

    @Override
    public void destroy() throws java.io.IOException {
        // Show confirmation dialog
        int result = JOptionPane.showConfirmDialog(
            null,
            "Do you really want to remove the connection '" + connection.getName() + "'?",
            "Remove Connection",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.QUESTION_MESSAGE
        );

        if (result != JOptionPane.YES_OPTION) {
            return; // User cancelled
        }

        // Close any open explorer windows
        TopComponent tc = WindowManager.getDefault().findTopComponent(FtpExplorerTopComponent.preferredIdFor(connection));
        if (tc instanceof FtpExplorerTopComponent) {
            tc.close();
        }

        // Remove singleton instance
        RP.post(() -> FtpClient.removeInstance(connection));
        FtpConnectionManager.getInstance().removeConnection(connection);

        super.destroy();
    }

    private void updatePresentation() {
        boolean connected = connection.isConnected();

        setName(connection.getName());
        setDisplayName(connection.getName()); // Plain text fallback

        // Set tooltip with detailed status
        setShortDescription(connection.getDisplayName() + (connected ? " is connected" : " is disconnected"));

        // Fire events to refresh the display
        fireDisplayNameChange(null, connection.getName());
        fireIconChange();
        fireOpenedIconChange();
        firePropertySetsChange(null, null); // Refresh actions
    }

    private void onConnectionPropertyChange(PropertyChangeEvent event) {
        if (FtpConnection.PROP_CONNECTED.equals(event.getPropertyName())) {
            SwingUtilities.invokeLater(this::updatePresentation);
        }

    }

    private class OpenExplorerAction extends AbstractAction {

        public OpenExplorerAction() {
            putValue(NAME, "Open Explorer");
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            FtpExplorerTopComponent.openForConnection(connection);
        }
    }

    private class ConnectAndOpenAction extends AbstractAction {

        public ConnectAndOpenAction() {
            putValue(NAME, "Connect");
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            // Check if this is a saved connection that needs password verification
            if (connection.hasStoredPassword()) {
                // Show password dialog for verification
                FtpConnectionDialog dialog = new FtpConnectionDialog(connection, true); // true = password only mode
                if (dialog.showDialog()) {
                    String enteredPassword = dialog.getEnteredPassword();
                    FtpConnectionManager manager = FtpConnectionManager.getInstance();

                    if (manager.verifyPassword(connection, enteredPassword)) {
                        // Password correct, set it and open explorer
                        connection.setPassword(enteredPassword);
                        openOrReconnectExplorer();
                    } else {
                        // Wrong password
                        javax.swing.JOptionPane.showMessageDialog(
                            null,
                            "Incorrect password for connection: " + connection.getName(),
                            "Authentication Failed",
                            javax.swing.JOptionPane.ERROR_MESSAGE
                        );
                    }
                }
            } else if (needsPasswordPrompt()) {
                // Password is not stored (only its hash or nothing) - ask for it
                FtpConnectionDialog dialog = new FtpConnectionDialog(connection, true);
                if (dialog.showDialog()) {
                    connection.setPassword(dialog.getEnteredPassword());
                    openOrReconnectExplorer();
                }
            } else {
                openOrReconnectExplorer();
            }
        }

        private boolean needsPasswordPrompt() {
            if (connection.getProtocol().requiresOAuth()) {
                return false;
            }
            String user = connection.getUsername();
            if (user == null || user.isBlank() || "anonymous".equalsIgnoreCase(user)) {
                return false;
            }
            String pw = connection.getPassword();
            return pw == null || pw.isEmpty();
        }

        private void openOrReconnectExplorer() {
            // Open or find the TopComponent
            TopComponent tc = FtpExplorerTopComponent.openForConnection(connection);

            // If it's an FtpExplorerTopComponent, trigger the connection
            if (tc instanceof FtpExplorerTopComponent) {
                FtpExplorerTopComponent ftpTc = (FtpExplorerTopComponent) tc;
                // Use SwingUtilities.invokeLater to ensure the TopComponent is fully initialized
                SwingUtilities.invokeLater(() -> {
                    ftpTc.connectToServer();
                });
            }
        }
    }

    private class EditConnectionAction extends AbstractAction {

        public EditConnectionAction() {
            putValue(NAME, "Edit Connection...");
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            FtpConnectionDialog dialog = new FtpConnectionDialog(connection);
            if (dialog.showDialog()) {
                FtpConnection updatedConnection = dialog.getConnection();
                FtpConnectionManager manager = FtpConnectionManager.getInstance();
                if (updatedConnection != null) {
                    String previousName = connection.getName();
                    applyUpdates(updatedConnection);
                    manager.updateConnection(connection, previousName);
                    TopComponent tc = WindowManager.getDefault()
                        .findTopComponent(FtpExplorerTopComponent.preferredIdFor(connection));
                    if (tc instanceof FtpExplorerTopComponent) {
                        ((FtpExplorerTopComponent) tc).refreshConnectionMetadata();
                    }
                    updatePresentation();
                }
            }
        }

        private void applyUpdates(FtpConnection updatedConnection) {
            connection.setName(updatedConnection.getName());
            connection.setHost(updatedConnection.getHost());
            connection.setPort(updatedConnection.getPort());
            connection.setUsername(updatedConnection.getUsername());
            connection.setPassword(updatedConnection.getPassword());
            connection.setPassiveMode(updatedConnection.isPassiveMode());
            connection.setProtocol(updatedConnection.getProtocol());
            connection.setSavePassword(updatedConnection.isSavePassword());
            connection.setWebUrl(updatedConnection.getWebUrl());
            connection.setWebRoot(updatedConnection.getWebRoot());
        }

    }

    private class DisconnectAction extends AbstractAction {

        public DisconnectAction() {
            putValue(NAME, "Disconnect");
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            if (connection.isConnected()) {
                // Disconnect off the EDT (logout is a network round trip); events update the UI
                FtpClient client = FtpClient.getInstance(connection);
                RP.post(client::disconnect);
            }
        }
    }

    private class RemoveConnectionAction extends AbstractAction {

        public RemoveConnectionAction() {
            putValue(NAME, "Remove Connection");
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            // Show confirmation dialog
            int result = JOptionPane.showConfirmDialog(
                null,
                "Do you really want to remove the connection '" + connection.getName() + "'?",
                "Remove Connection",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE
            );

            if (result != JOptionPane.YES_OPTION) {
                return; // User cancelled
            }

            // Close any open explorer windows
            TopComponent tc = WindowManager.getDefault().findTopComponent(FtpExplorerTopComponent.preferredIdFor(connection));
            if (tc instanceof FtpExplorerTopComponent) {
                tc.close();
            }

            // Remove singleton instance
            RP.post(() -> FtpClient.removeInstance(connection));
            FtpConnectionManager.getInstance().removeConnection(connection);
        }
    }
}
