package io.github.chris2011.netbeans.plugins.android.devices;

import java.io.IOException;
import org.netbeans.api.progress.ProgressHandle;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.RequestProcessor;

/** Runs what the user asked for in the background, with progress, and shows what went wrong. */
final class DeviceTasks {

    private static final RequestProcessor RP = new RequestProcessor("Android devices", 4);

    interface Work {
        void run() throws IOException;
    }

    private DeviceTasks() {
    }

    static void run(String title, Work work, Runnable afterwards) {
        RP.post(() -> {
            ProgressHandle progress = ProgressHandle.createHandle(title);
            progress.start();
            try {
                work.run();
            } catch (IOException ex) {
                DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(ex.getMessage(), NotifyDescriptor.ERROR_MESSAGE));
            } finally {
                progress.finish();
                afterwards.run();
            }
        });
    }
}
