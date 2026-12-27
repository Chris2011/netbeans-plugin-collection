package io.github.chris2011.netbeans.plugins.nbsshfs.internal;

import javax.swing.SwingUtilities;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

public final class NotificationUtils {

    private NotificationUtils() {}

    public static void showError(String title, String detail) {
        SwingUtilities.invokeLater(() -> {
            String msg = detail != null ? title + "\n\n" + detail : title;
            DialogDisplayer.getDefault().notify(
                    new NotifyDescriptor.Message(msg, NotifyDescriptor.ERROR_MESSAGE));
        });
    }

    public static void showError(String title, Throwable ex) {
        showError(title, ex != null ? ex.getMessage() : null);
    }

    public static void showInfo(String title, String detail) {
        SwingUtilities.invokeLater(() -> {
            String msg = detail != null ? title + "\n\n" + detail : title;
            DialogDisplayer.getDefault().notify(
                    new NotifyDescriptor.Message(msg, NotifyDescriptor.INFORMATION_MESSAGE));
        });
    }
}
