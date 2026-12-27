package io.github.chris2011.netbeans.plugins.nbsshfs.ui;

import io.github.chris2011.netbeans.plugins.nbsshfs.connection.ConnectionProfile;
import io.github.chris2011.netbeans.plugins.nbsshfs.connection.RemoteConnectionConfig;
import io.github.chris2011.netbeans.plugins.nbsshfs.connection.RemoteConnectionManager;
import java.io.IOException;
import java.util.List;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.session.ClientSession;
import org.netbeans.api.progress.ProgressHandle;

/**
 * Handles the full SSH authentication flow:
 * shows connection dialog, authenticates, hands session to RemoteConnectionManager.
 */
final class SshAuthenticator {

    record ConnectionParams(String host, int port, String username, String password) {}

    /** Shows the connection dialog on the EDT and returns the params, or null if cancelled. */
    static ConnectionParams showConnectionDialog() {
        List<ConnectionProfile> profiles = RemoteConnectionConfig.load();
        ConnectionProfile last = profiles.isEmpty() ? null : profiles.get(0);

        JTextField hostField = new JTextField(last != null ? last.host : "", 20);
        JTextField portField = new JTextField(last != null ? String.valueOf(last.port) : "22", 5);
        JTextField userField = new JTextField(last != null ? last.username : "", 10);
        JPasswordField passField = new JPasswordField(10);

        JPanel panel = buildConnectionPanel(hostField, portField, userField, passField, last);

        int result = JOptionPane.showConfirmDialog(
                null, panel, "Connect to Remote Host",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

        if (result != JOptionPane.OK_OPTION) return null;

        String host = hostField.getText().trim();
        if (host.isEmpty()) {
            JOptionPane.showMessageDialog(null, "Host must not be empty.", "Error", JOptionPane.ERROR_MESSAGE);
            return null;
        }
        String user = userField.getText().trim();
        if (user.isEmpty()) {
            JOptionPane.showMessageDialog(null, "Username must not be empty.", "Error", JOptionPane.ERROR_MESSAGE);
            return null;
        }
        int port = 22;
        try { port = Integer.parseInt(portField.getText().trim()); } catch (NumberFormatException ignored) {}

        return new ConnectionParams(host, port, user, new String(passField.getPassword()));
    }

    /**
     * Authenticates via SSH on the current (background) thread.
     * Returns the password used, or null if the user cancelled.
     */
    static String authenticate(ConnectionParams params, ProgressHandle progress) throws IOException {
        SshClient client = SshClient.setUpDefaultClient();
        client.start();

        progress.progress("Opening SSH connection...");
        ClientSession session = client.connect(params.username(), params.host(), params.port())
                .verify(15_000).getSession();

        String password = params.password();
        if (password.isEmpty()) {
            progress.progress("Waiting for password...");
            final String[] pw = {null};
            try {
                SwingUtilities.invokeAndWait(() ->
                    pw[0] = promptPassword(params.username(), params.host()));
            } catch (Exception ex) {
                session.close(); client.stop();
                return null;
            }
            if (pw[0] == null) { session.close(); client.stop(); return null; }
            password = pw[0];
        }

        progress.progress("Authenticating...");
        session.addPasswordIdentity(password);
        session.auth().verify(15_000);

        RemoteConnectionManager.getInstance()
                .setSession(session, client, params.host(), params.username());

        return password;
    }

    static String promptPassword(String username, String host) {
        JPasswordField pw = new JPasswordField(20);
        int r = JOptionPane.showConfirmDialog(
                null, pw,
                "Password for " + username + "@" + host,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        return r == JOptionPane.OK_OPTION ? new String(pw.getPassword()) : null;
    }

    // -------------------------------------------------------------------------

    private static JPanel buildConnectionPanel(JTextField hostField, JTextField portField,
                                               JTextField userField, JPasswordField passField,
                                               ConnectionProfile last) {
        JPanel panel = new JPanel(new java.awt.GridBagLayout());
        java.awt.GridBagConstraints lc = labelConstraints();
        java.awt.GridBagConstraints fc = fieldConstraints();

        int row = 0;
        panel.add(new JLabel("Host:"),     at(lc, row)); panel.add(hostField, at(fc, row++));
        panel.add(new JLabel("Port:"),     at(lc, row)); panel.add(portField, at(fc, row++));
        panel.add(new JLabel("Username:"), at(lc, row)); panel.add(userField, at(fc, row++));
        panel.add(new JLabel("Password:"), at(lc, row)); panel.add(passField, at(fc, row++));

        if (last != null) {
            panel.add(new JLabel(""),
                    at(lc, row));
            panel.add(new JLabel("<html><i style='color:gray'>Last: " + last + "</i></html>"),
                    at(fc, row));
        }
        return panel;
    }

    private static java.awt.GridBagConstraints at(java.awt.GridBagConstraints c, int row) {
        c.gridy = row;
        return c;
    }

    private static java.awt.GridBagConstraints labelConstraints() {
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.anchor = java.awt.GridBagConstraints.WEST;
        c.insets = new java.awt.Insets(2, 4, 2, 4);
        return c;
    }

    private static java.awt.GridBagConstraints fieldConstraints() {
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.fill     = java.awt.GridBagConstraints.HORIZONTAL;
        c.weightx  = 1.0;
        c.insets   = new java.awt.Insets(2, 0, 2, 4);
        c.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        return c;
    }
}
