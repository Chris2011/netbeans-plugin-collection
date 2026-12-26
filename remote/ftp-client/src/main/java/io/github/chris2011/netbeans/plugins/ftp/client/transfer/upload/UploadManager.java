package io.github.chris2011.netbeans.plugins.ftp.client.transfer.upload;

import io.github.chris2011.netbeans.plugins.ftp.client.shared.FtpIcons;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.RemoteErrors;

import java.awt.Component;
import java.io.File;
import java.io.FileInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.prefs.Preferences;
import javax.swing.JFileChooser;
import javax.swing.SwingUtilities;
import org.netbeans.api.progress.ProgressHandle;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.NotificationDisplayer;
import org.openide.awt.StatusDisplayer;
import org.openide.util.NbPreferences;
import org.openide.util.RequestProcessor;

/**
 * Uploads local files and folders. If parts already exist on the server (e.g. after an
 * interrupted upload) a comparison tree is shown where missing/incomplete entries are
 * pre-selected and can be (de)selected with check boxes.
 */
public final class UploadManager {

    private static final RequestProcessor RP = new RequestProcessor("UploadManager", 2);
    private static final String PREF_LAST_DIR = "lastUploadDirectory";

    private UploadManager() {
    }

    /**
     * Lets the user pick local files/folders and uploads them into {@code remoteDir}.
     *
     * @param onFinished called with {@code remoteDir} after the upload (background thread)
     */
    public static void chooseAndUpload(Component parent, FtpClient client, String remoteDir, Consumer<String> onFinished) {
        if (!client.isConnected()) {
            RemoteErrors.showMessage("Upload", "Not connected.", NotifyDescriptor.WARNING_MESSAGE);
            return;
        }
        Preferences prefs = NbPreferences.forModule(UploadManager.class);
        JFileChooser chooser = new JFileChooser(prefs.get(PREF_LAST_DIR, System.getProperty("user.home")));
        chooser.setDialogTitle("Upload to " + remoteDir);
        chooser.setFileSelectionMode(JFileChooser.FILES_AND_DIRECTORIES);
        chooser.setMultiSelectionEnabled(true);
        chooser.setApproveButtonText("Upload");
        if (chooser.showOpenDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File[] selected = chooser.getSelectedFiles();
        if (selected == null || selected.length == 0) {
            return;
        }
        if (selected[0].getParentFile() != null) {
            prefs.put(PREF_LAST_DIR, selected[0].getParentFile().getAbsolutePath());
        }
        upload(client, remoteDir, Arrays.asList(selected), onFinished);
    }

    /**
     * Uploads the given local files/folders into {@code remoteDir}, showing the comparison
     * tree if something already exists on the server.
     */
    public static void upload(FtpClient client, String remoteDir, List<File> files, Consumer<String> onFinished) {
        UploadItem root = UploadItem.createRoot(remoteDir, files);
        RP.post(() -> {
            ProgressHandle handle = ProgressHandle.createHandle("Comparing with " + remoteDir);
            handle.start();
            handle.switchToIndeterminate();
            UploadComparator initial = new UploadComparator(client, () -> { });
            try {
                // Compare the top level only; this tells whether anything exists already
                initial.compare(root);
            } catch (IOException e) {
                RemoteErrors.show("Upload", "Could not read target directory " + remoteDir, e);
                finished(onFinished, remoteDir);
                return;
            } finally {
                initial.cancel();
                handle.finish();
            }
            boolean anyExists = root.children().stream().anyMatch(i -> i.remoteExists
                || i.status == UploadItem.Status.DIFFERENT);
            if (!anyExists) {
                // Nothing on the server yet - just upload everything
                transfer(client, root, false, onFinished);
            } else {
                SwingUtilities.invokeLater(() -> showCompareDialog(client, root, onFinished));
            }
        });
    }

    private static void showCompareDialog(FtpClient client, UploadItem root, Consumer<String> onFinished) {
        UploadComparePanel[] panelRef = new UploadComparePanel[1];
        UploadComparator comparator = new UploadComparator(client, () -> {
            if (panelRef[0] != null) {
                panelRef[0].changed();
            }
        });
        // Top level is compared already; queue the existing folders for the background scan
        for (UploadItem kid : root.children()) {
            if (kid.directory && kid.remoteExists && !kid.compared) {
                comparator.prioritize(kid);
            }
        }
        UploadComparePanel panel = new UploadComparePanel(root, comparator, client.supportsAppend());
        panelRef[0] = panel;

        String uploadOption = "Upload";
        String cancelOption = "Cancel";
        DialogDescriptor dd = new DialogDescriptor(panel, "Upload to " + root.remotePath + " – Comparison",
            true, new Object[]{uploadOption, cancelOption}, uploadOption, DialogDescriptor.DEFAULT_ALIGN, null, null);
        Object result;
        try {
            result = DialogDisplayer.getDefault().notify(dd);
        } finally {
            comparator.cancel();
            panel.dispose();
        }
        if (uploadOption.equals(result)) {
            boolean resume = panel.isResume();
            RP.post(() -> transfer(client, root, resume, onFinished));
        } else {
            finished(onFinished, root.remotePath);
        }
    }

    /** onFinished runs on every outcome: callers clean up temporary files there. */
    private static void finished(Consumer<String> onFinished, String remoteDir) {
        if (onFinished != null) {
            RP.post(() -> onFinished.accept(remoteDir));
        }
    }

    // ------------------------------------------------------------------ transfer

    private record Op(UploadItem item, boolean mkdir, long offset) {
    }

    private static void transfer(FtpClient mainClient, UploadItem root, boolean resume, Consumer<String> onFinished) {
        AtomicBoolean cancelled = new AtomicBoolean();
        ProgressHandle handle = ProgressHandle.createHandle("Upload to " + root.remotePath, () -> {
            cancelled.set(true);
            return true;
        });
        handle.start();
        handle.switchToIndeterminate();
        handle.progress("Preparing transfer …");

        // Own connection: browsing stays responsive while the upload runs
        FtpClient client = mainClient.openTransferClient();
        List<String> errors = new ArrayList<>();
        int uploadedFiles = 0;
        try {
            // 1. Build the plan (compares folders that have not been compared yet)
            List<Op> ops = new ArrayList<>();
            UploadComparator comparator = new UploadComparator(client, () -> { });
            try {
                plan(root, resume && client.supportsAppend(), ops, comparator, errors, cancelled);
            } finally {
                comparator.cancel();
            }
            if (cancelled.get()) {
                return;
            }
            long totalBytes = 0;
            for (Op op : ops) {
                if (!op.mkdir()) {
                    totalBytes += Math.max(0, op.item().localSize() - op.offset());
                }
            }
            if (ops.isEmpty()) {
                StatusDisplayer.getDefault().setStatusText("Nothing to transfer – everything is already on the server.");
                if (errors.isEmpty()) {
                    return;
                }
            }

            // Progress in KB to stay within int range
            int totalUnits = (int) Math.max(1, Math.min(Integer.MAX_VALUE, totalBytes / 1024));
            handle.switchToDeterminate(totalUnits);
            long[] done = {0};

            String failedDir = null;
            for (Op op : ops) {
                if (cancelled.get()) {
                    break;
                }
                UploadItem item = op.item();
                if (failedDir != null && item.remotePath.startsWith(failedDir)) {
                    continue; // parent folder could not be created
                }
                handle.progress(item.remotePath);
                try {
                    if (op.mkdir()) {
                        client.createDirectory(item.remotePath);
                        item.remoteExists = true;
                    } else {
                        uploadFile(client, op, cancelled, bytes -> {
                            done[0] += bytes;
                            handle.progress((int) Math.min(totalUnits, done[0] / 1024));
                        });
                        item.status = UploadItem.Status.COMPLETE;
                        item.remoteSize = item.localSize();
                        uploadedFiles++;
                    }
                } catch (InterruptedIOException e) {
                    break;
                } catch (IOException e) {
                    if (cancelled.get()) {
                        break; // the library wraps our cancel exception
                    }
                    item.status = UploadItem.Status.FAILED;
                    errors.add(item.remotePath + "\n    " + RemoteErrors.describe(e).replace("\n", "\n    "));
                    if (op.mkdir()) {
                        failedDir = item.remotePath + "/";
                    }
                    if (!client.isConnected()) {
                        errors.add("Connection lost – transfer aborted.");
                        break;
                    }
                }
            }
        } finally {
            mainClient.closeTransferClient(client);
            handle.finish();
            if (onFinished != null) {
                onFinished.accept(root.remotePath);
            }
        }

        String summary = uploadedFiles + " file(s) uploaded to " + root.remotePath
            + (cancelled.get() ? " (cancelled)" : "");
        StatusDisplayer.getDefault().setStatusText(summary);
        if (!errors.isEmpty()) {
            RemoteErrors.showMessage("Upload – errors",
                summary + ".\n\n" + errors.size() + " error(s) (server messages):\n\n"
                    + String.join("\n\n", errors)
                    + "\n\nUpload again to see what is still missing.",
                NotifyDescriptor.ERROR_MESSAGE);
        } else {
            SwingUtilities.invokeLater(() -> NotificationDisplayer.getDefault().notify(
                "Upload finished", FtpIcons.getNotificationIcon(), summary, null,
                NotificationDisplayer.Priority.LOW));
        }
    }

    /**
     * Collects the operations for all selected entries (folders before their content).
     */
    private static void plan(UploadItem dir, boolean resume, List<Op> ops, UploadComparator comparator,
            List<String> errors, AtomicBoolean cancelled) {
        if (cancelled.get()) {
            return;
        }
        if (!dir.isRoot()) {
            if (!dir.selected) {
                return;
            }
            if (dir.status == UploadItem.Status.DIFFERENT && !dir.remoteExists) {
                errors.add(dir.remotePath + "\n    skipped: " + dir.detail);
                return;
            }
            if (!dir.remoteExists) {
                ops.add(new Op(dir, true, 0));
            }
        }
        if (!dir.compared) {
            try {
                comparator.compare(dir);
            } catch (IOException e) {
                errors.add(dir.remotePath + "\n    " + RemoteErrors.describe(e).replace("\n", "\n    "));
                return;
            }
        }
        // A folder we are about to create: everything inside is missing
        boolean parentCreated = !dir.isRoot() && !dir.remoteExists;
        for (UploadItem kid : dir.children()) {
            if (parentCreated && !kid.userSet) {
                kid.markMissing();
                kid.selected = true;
            }
            if (kid.directory) {
                plan(kid, resume, ops, comparator, errors, cancelled);
            } else if (kid.selected) {
                if (kid.status == UploadItem.Status.DIFFERENT && kid.detail != null
                        && kid.detail.contains("folder")) {
                    errors.add(kid.remotePath + "\n    skipped: " + kid.detail);
                    continue;
                }
                long offset = 0;
                if (resume && kid.status == UploadItem.Status.INCOMPLETE
                        && kid.remoteSize > 0 && kid.remoteSize < kid.localSize()) {
                    offset = kid.remoteSize;
                }
                ops.add(new Op(kid, false, offset));
            }
        }
    }

    private interface ProgressSink {
        void transferred(long bytes);
    }

    private static void uploadFile(FtpClient client, Op op, AtomicBoolean cancelled, ProgressSink sink)
            throws IOException {
        UploadItem item = op.item();
        try (InputStream raw = new FileInputStream(item.local);
             InputStream in = new CountingInputStream(raw, cancelled, sink)) {
            if (op.offset() > 0) {
                long skipped = 0;
                while (skipped < op.offset()) {
                    long n = raw.skip(op.offset() - skipped);
                    if (n <= 0) {
                        throw new IOException("Local file is shorter than expected: " + item.local);
                    }
                    skipped += n;
                }
                client.appendFile(item.remotePath, in);
            } else {
                client.uploadFile(item.remotePath, in);
            }
        }
        if (cancelled.get()) {
            throw new InterruptedIOException("cancelled");
        }
    }

    /** Reports transferred bytes and aborts the transfer on cancel. */
    private static final class CountingInputStream extends FilterInputStream {

        private final AtomicBoolean cancelled;
        private final ProgressSink sink;

        CountingInputStream(InputStream in, AtomicBoolean cancelled, ProgressSink sink) {
            super(in);
            this.cancelled = cancelled;
            this.sink = sink;
        }

        @Override
        public int read() throws IOException {
            check();
            int b = super.read();
            if (b >= 0) {
                sink.transferred(1);
            }
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            check();
            int n = super.read(b, off, len);
            if (n > 0) {
                sink.transferred(n);
            }
            return n;
        }

        private void check() throws InterruptedIOException {
            if (cancelled.get()) {
                throw new InterruptedIOException("transfer cancelled");
            }
        }
    }
}
