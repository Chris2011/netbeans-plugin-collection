package io.github.chris2011.netbeans.plugins.android.layout;

import java.awt.EventQueue;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.function.IntConsumer;
import org.netbeans.api.progress.ProgressHandle;
import org.openide.util.RequestProcessor;

/** Runs a download or a build for a design panel, with progress that can be cancelled. */
final class LongWork {

    private static final RequestProcessor RP = new RequestProcessor("Android layout setup", 2, true);

    interface Work {

        /** @param progress is told how many of the steps are done; ends the work after a cancel */
        void run(IntConsumer progress) throws IOException;
    }

    private LongWork() {
    }

    /** @param steps 0 when nobody knows how long it takes */
    static void run(String title, DesignPanel panel, int steps, Work work, Runnable afterwards) {
        panel.setBusy(true);
        RequestProcessor.Task[] task = new RequestProcessor.Task[1];
        ProgressHandle progress = ProgressHandle.createHandle(title, () -> task[0].cancel());
        task[0] = RP.create(() -> {
            if (steps > 0) {
                progress.start(steps);
            } else {
                progress.start();
            }
            try {
                work.run(step -> {
                    if (Thread.interrupted()) {
                        throw new CancellationException();
                    }
                    if (steps > 0) {
                        progress.progress(Math.min(step, steps));
                    }
                });
                EventQueue.invokeLater(afterwards);
            } catch (IOException ex) { // the message of a subclass is often only the name of a host or a file
                EventQueue.invokeLater(() -> panel.showState(List.of(ex.getClass() == IOException.class ? ex.getMessage() : ex.toString())));
            } catch (CancellationException ex) {
                EventQueue.invokeLater(afterwards); // shows the download button again
            } finally {
                progress.finish();
                EventQueue.invokeLater(() -> panel.setBusy(false));
            }
        });
        task[0].schedule(0);
    }
}
