package io.github.chris2011.netbeans.plugins.nbsshfs.ui;

import io.github.chris2011.netbeans.plugins.nbsshfs.connection.RemoteConnectionManager;
import io.github.chris2011.netbeans.plugins.nbsshfs.connection.RemoteConnectionManager.DisconnectListener;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.session.ClientSession;
import org.openide.util.RequestProcessor;

/**
 * Singleton that listens for SSH disconnects and offers the user a password
 * dialog to reconnect immediately.
 *
 * Register once at plugin startup via {@link #install()}.
 */
public final class ReconnectHandler implements DisconnectListener {

    private static final Logger LOG = Logger.getLogger(ReconnectHandler.class.getName());
    private static final RequestProcessor RP = new RequestProcessor("ReconnectHandler", 1);

    private static final ReconnectHandler INSTANCE = new ReconnectHandler();

    /** Guards against showing the dialog multiple times for the same disconnect event. */
    private final AtomicBoolean reconnecting = new AtomicBoolean(false);

    private ReconnectHandler() {}

    public static ReconnectHandler getInstance() { return INSTANCE; }

    /** Registers this handler with the connection manager. Call once at startup. */
    public static void install() {
        RemoteConnectionManager.getInstance().addDisconnectListener(INSTANCE);
    }

    @Override
    public void onDisconnected(String username, String host, int port) {
        if (!reconnecting.compareAndSet(false, true)) return; // already showing dialog

        SwingUtilities.invokeLater(() -> promptAndReconnect(username, host, port));
    }

    // -------------------------------------------------------------------------

    private void promptAndReconnect(String username, String host, int port) {
        JPasswordField pwField = new JPasswordField(20);
        String label = (username.isEmpty() && host.isEmpty())
                ? "SSH-Verbindung wurde unterbrochen."
                : "Verbindung zu " + username + "@" + host + " wurde unterbrochen.";
        int result = JOptionPane.showConfirmDialog(
                null,
                new Object[]{ label, "Passwort eingeben um neu zu verbinden:", pwField },
                "Verbindung unterbrochen",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE);

        if (result != JOptionPane.OK_OPTION) {
            reconnecting.set(false);
            return;
        }

        String password = new String(pwField.getPassword());
        RP.post(() -> doReconnect(username, host, port, password));
    }

    private void doReconnect(String username, String host, int port, String password) {
        try {
            SshClient client = SshClient.setUpDefaultClient();
            client.start();

            ClientSession session = client.connect(username, host, port)
                    .verify(15_000).getSession();
            session.addPasswordIdentity(password);
            session.auth().verify(15_000);

            RemoteConnectionManager.getInstance()
                    .setSession(session, client, host, username, port);

            reconnecting.set(false);
            notifySuccess(username, host);

        } catch (IOException ex) {
            LOG.log(Level.WARNING, "Reconnect failed for " + username + "@" + host, ex);
            reconnecting.set(false);
            SwingUtilities.invokeLater(() -> {
                int retry = JOptionPane.showConfirmDialog(
                        null,
                        "Verbinden fehlgeschlagen: " + ex.getMessage() + "\nNochmal versuchen?",
                        "Verbindung fehlgeschlagen",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.ERROR_MESSAGE);
                if (retry == JOptionPane.YES_OPTION) {
                    promptAndReconnect(username, host, port);
                }
            });
        }
    }

    private static void notifySuccess(String username, String host) {
        SwingUtilities.invokeLater(() ->
            JOptionPane.showMessageDialog(
                    null,
                    "Erfolgreich neu verbunden mit " + username + "@" + host,
                    "Verbindung wiederhergestellt",
                    JOptionPane.INFORMATION_MESSAGE));
    }
}
