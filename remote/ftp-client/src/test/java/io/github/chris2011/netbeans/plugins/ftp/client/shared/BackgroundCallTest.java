package io.github.chris2011.netbeans.plugins.ftp.client.shared;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;
import org.junit.Test;

public class BackgroundCallTest {

    /** While the caller on the EDT waits, the EDT must keep handling events (no frozen IDE). */
    @Test
    public void edtKeepsRunningWhileWaiting() throws Exception {
        String[] result = new String[1];
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                CountDownLatch eventHandled = new CountDownLatch(1);
                result[0] = BackgroundCall.call(() -> {
                    // an event posted now can only run if the EDT is not blocked
                    SwingUtilities.invokeLater(eventHandled::countDown);
                    assertTrue("EDT was blocked", eventHandled.await(5, TimeUnit.SECONDS));
                    return "done";
                });
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        if (failure[0] != null) {
            throw new AssertionError(failure[0]);
        }
        assertEquals("done", result[0]);
    }

    @Test
    public void failureIsPassedOn() throws Exception {
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                BackgroundCall.call(() -> {
                    throw new IOException("boom");
                });
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        assertTrue(failure[0] instanceof IOException);
        assertEquals("boom", failure[0].getMessage());
    }

    @Test
    public void quickWorkDoesNotHang() throws Exception {
        String[] result = new String[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                result[0] = BackgroundCall.call(() -> "fast");
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
        assertEquals("fast", result[0]);
    }
}
