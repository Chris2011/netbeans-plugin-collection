package io.github.chris2011.netbeans.plugins.ftp.client.shared;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteException;

import java.awt.Dimension;
import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.NotificationDisplayer;

/**
 * Central place to turn remote failures into readable messages and show them.
 * Server replies carried by {@link RemoteException} are always displayed.
 */
public final class RemoteErrors {

    private static final Logger LOG = Logger.getLogger(RemoteErrors.class.getName());

    private RemoteErrors() {
    }

    /**
     * Builds a user readable description including the server reply.
     */
    public static String describe(Throwable t) {
        if (t == null) {
            return "Unknown error";
        }
        RemoteException remote = findCause(t, RemoteException.class);
        if (remote != null) {
            StringBuilder sb = new StringBuilder(nonEmpty(remote.getMessage(), "Error"));
            if (!remote.getServerMessage().isEmpty()) {
                sb.append("\n\nServer response:\n").append(remote.getServerMessage());
            }
            return sb.toString();
        }
        UnknownHostException uhe = findCause(t, UnknownHostException.class);
        if (uhe != null) {
            return "Unknown host: " + uhe.getMessage();
        }
        if (findCause(t, ConnectException.class) != null) {
            return "Connection refused: " + rootMessage(t);
        }
        if (findCause(t, NoRouteToHostException.class) != null) {
            return "Host unreachable: " + rootMessage(t);
        }
        if (findCause(t, SocketTimeoutException.class) != null) {
            return "Timeout: the server does not respond (" + rootMessage(t) + ")";
        }
        // Collect distinct messages of the cause chain
        Set<String> messages = new LinkedHashSet<>();
        for (Throwable c = t; c != null; c = c.getCause()) {
            String msg = c.getMessage();
            if (msg != null && !msg.isBlank()) {
                boolean covered = messages.stream().anyMatch(m -> m.contains(msg));
                if (!covered) {
                    messages.add(msg.trim());
                }
            }
            if (c.getCause() == c) {
                break;
            }
        }
        if (messages.isEmpty()) {
            return t.getClass().getSimpleName();
        }
        return String.join("\n", messages);
    }

    /**
     * Shows an error dialog (thread safe) and logs the failure.
     *
     * @param title  dialog title
     * @param action what was attempted, e.g. "Upload of x failed"
     * @param t      the failure
     */
    public static void show(String title, String action, Throwable t) {
        LOG.log(Level.INFO, action, t);
        String text = (action == null || action.isBlank() ? "" : action + "\n\n") + describe(t);
        showMessage(title, text, NotifyDescriptor.ERROR_MESSAGE);
    }

    /**
     * Shows an error and additionally posts a balloon notification.
     */
    public static void showAndNotify(String title, String action, Throwable t) {
        show(title, action, t);
        SwingUtilities.invokeLater(() -> NotificationDisplayer.getDefault().notify(
            title,
            FtpIcons.getNotificationIcon(),
            action != null ? action : describe(t),
            null,
            NotificationDisplayer.Priority.HIGH));
    }

    /**
     * Shows a message dialog (thread safe).
     */
    public static void showMessage(String title, String text, int messageType) {
        Runnable r = () -> {
            JTextArea area = new JTextArea(text);
            area.setEditable(false);
            area.setLineWrap(true);
            area.setWrapStyleWord(true);
            area.setOpaque(false);
            area.setBorder(null);
            area.setFont(UIManager.getFont("Label.font"));
            area.setColumns(50);
            Object message = area;
            if (text.length() > 600 || text.lines().count() > 15) {
                JScrollPane sp = new JScrollPane(area);
                sp.setPreferredSize(new Dimension(560, 300));
                message = sp;
            }
            NotifyDescriptor nd = new NotifyDescriptor.Message(message, messageType);
            nd.setTitle(title);
            DialogDisplayer.getDefault().notify(nd);
        };
        if (SwingUtilities.isEventDispatchThread()) {
            r.run();
        } else {
            SwingUtilities.invokeLater(r);
        }
    }

    private static <T extends Throwable> T findCause(Throwable t, Class<T> type) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (type.isInstance(c)) {
                return type.cast(c);
            }
            if (c.getCause() == c) {
                break;
            }
        }
        return null;
    }

    private static String rootMessage(Throwable t) {
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return nonEmpty(root.getMessage(), root.getClass().getSimpleName());
    }

    private static String nonEmpty(String s, String fallback) {
        return s == null || s.isBlank() ? fallback : s;
    }
}
