package io.github.chris2011.netbeans.plugins.ftp.client.shared;

import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.io.IOException;
import java.util.concurrent.Callable;
import javax.swing.SwingUtilities;
import org.openide.util.RequestProcessor;

/**
 * Runs work that a caller has to wait for (e.g. the download when files are dropped onto the
 * desktop) without freezing the IDE: on the EDT a secondary event loop keeps repainting and
 * handling input (progress bar, cancel) while the work runs in the background.
 */
public final class BackgroundCall {

    private static final RequestProcessor RP = new RequestProcessor("BackgroundCall", 2);

    private BackgroundCall() {
    }

    public static <T> T call(Callable<T> work) throws IOException {
        if (!SwingUtilities.isEventDispatchThread()) {
            return run(work);
        }
        SecondaryLoop loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        Object[] result = new Object[1];
        Throwable[] failure = new Throwable[1];
        // Started from inside the loop, so exit() can never come before enter()
        SwingUtilities.invokeLater(() -> RP.post(() -> {
            try {
                result[0] = work.call();
            } catch (Throwable t) {
                failure[0] = t;
            } finally {
                loop.exit();
            }
        }));
        loop.enter();
        if (failure[0] instanceof IOException io) {
            throw io;
        }
        if (failure[0] instanceof RuntimeException re) {
            throw re;
        }
        if (failure[0] != null) {
            throw new IOException(failure[0]);
        }
        @SuppressWarnings("unchecked")
        T value = (T) result[0];
        return value;
    }

    private static <T> T run(Callable<T> work) throws IOException {
        try {
            return work.call();
        } catch (IOException | RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException(e);
        }
    }
}
