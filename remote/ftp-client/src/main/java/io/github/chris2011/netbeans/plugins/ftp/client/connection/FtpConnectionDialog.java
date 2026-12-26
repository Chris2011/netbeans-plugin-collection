package io.github.chris2011.netbeans.plugins.ftp.client.connection;

import java.awt.Dialog;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotificationLineSupport;
import org.openide.util.NbBundle.Messages;

/**
 * Shows {@link ConnectionPanel} (new/edit connection) or {@link PasswordPanel} (password of a
 * saved connection) in a NetBeans dialog.
 */
@Messages({
    "TITLE_NewConnection=New Connection",
    "TITLE_EditConnection=Edit Connection",
    "# {0} - connection name",
    "TITLE_Password=Password for {0}",
    "BTN_Connect=Connect",
    "BTN_Save=Save",
    "ERR_PasswordMissing=Please enter the password."
})
public class FtpConnectionDialog {

    private final FtpConnection connection;
    private final boolean passwordOnlyMode;
    private final ConnectionPanel connectionPanel;
    private final PasswordPanel passwordPanel;
    private boolean result;

    public FtpConnectionDialog() {
        this(null);
    }

    public FtpConnectionDialog(FtpConnection connection) {
        this(connection, false);
    }

    /**
     * @param passwordOnlyMode true: only ask for the password of {@code connection}
     */
    public FtpConnectionDialog(FtpConnection connection, boolean passwordOnlyMode) {
        this.connection = connection;
        this.passwordOnlyMode = passwordOnlyMode;
        if (passwordOnlyMode) {
            passwordPanel = new PasswordPanel();
            passwordPanel.setConnection(connection);
            connectionPanel = null;
        } else {
            connectionPanel = new ConnectionPanel();
            if (connection != null) {
                connectionPanel.setConnection(connection);
            }
            passwordPanel = null;
        }
    }

    /**
     * @return true if the user confirmed with valid input
     */
    public boolean showDialog() {
        String title;
        String okText;
        if (passwordOnlyMode) {
            title = Bundle.TITLE_Password(connection.getName());
            okText = Bundle.BTN_Connect();
        } else if (connection == null) {
            title = Bundle.TITLE_NewConnection();
            okText = Bundle.BTN_Connect();
        } else {
            title = Bundle.TITLE_EditConnection();
            okText = Bundle.BTN_Save();
        }
        JButton okButton = new JButton(okText);
        DialogDescriptor dd = new DialogDescriptor(
            passwordOnlyMode ? passwordPanel : connectionPanel, title, true,
            new Object[]{okButton, DialogDescriptor.CANCEL_OPTION}, okButton,
            DialogDescriptor.DEFAULT_ALIGN, null, null);
        // OK closes only after validation
        dd.setClosingOptions(new Object[]{DialogDescriptor.CANCEL_OPTION});
        NotificationLineSupport notifications = dd.createNotificationLineSupport();
        Dialog[] dialog = new Dialog[1];
        okButton.addActionListener(e -> {
            String error = validate();
            if (error != null) {
                notifications.setErrorMessage(error);
                return;
            }
            result = true;
            dialog[0].setVisible(false);
        });
        result = false;
        dialog[0] = DialogDisplayer.getDefault().createDialog(dd);
        if (passwordOnlyMode) {
            SwingUtilities.invokeLater(() -> passwordPanel.getInitialFocusComponent().requestFocusInWindow());
        }
        dialog[0].setVisible(true);
        dialog[0].dispose();
        return result;
    }

    private String validate() {
        if (passwordOnlyMode) {
            return passwordPanel.getPassword().isEmpty() ? Bundle.ERR_PasswordMissing() : null;
        }
        return connectionPanel.validateInput();
    }

    /**
     * @return a copy of the edited connection (same id as the original), or null if cancelled
     */
    public FtpConnection getConnection() {
        if (!result || connectionPanel == null) {
            return null;
        }
        FtpConnection conn = connection != null ? new FtpConnection(connection) : new FtpConnection();
        connectionPanel.applyTo(conn);
        return conn;
    }

    public String getEnteredPassword() {
        return passwordPanel != null ? passwordPanel.getPassword() : null;
    }
}
