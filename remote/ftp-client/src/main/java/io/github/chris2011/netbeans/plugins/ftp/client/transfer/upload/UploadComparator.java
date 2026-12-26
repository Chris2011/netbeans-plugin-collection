package io.github.chris2011.netbeans.plugins.ftp.client.transfer.upload;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.util.RequestProcessor;

/**
 * Compares local folders with the server. Runs a background scan over the whole tree
 * (breadth first); folders the user expands are compared with priority. Folders that do not
 * exist on the server are resolved without any server request.
 */
final class UploadComparator {

    private static final Logger LOG = Logger.getLogger(UploadComparator.class.getName());
    private static final RequestProcessor RP = new RequestProcessor("UploadComparator", 1);

    private final FtpClient client;
    private final Runnable onChange;
    private final LinkedBlockingDeque<UploadItem> queue = new LinkedBlockingDeque<>();
    private final AtomicBoolean cancelled = new AtomicBoolean();
    private final AtomicInteger pending = new AtomicInteger();
    private final RequestProcessor.Task task;

    UploadComparator(FtpClient client, Runnable onChange) {
        this.client = client;
        this.onChange = onChange;
        this.task = RP.create(this::work);
    }

    /** Starts the full background comparison below {@code root}. */
    void start(UploadItem root) {
        enqueue(root, false);
    }

    /** Compares the given folder as soon as possible (user expanded it). */
    void prioritize(UploadItem item) {
        if (item.directory && !item.compared && item.remoteExists) {
            enqueue(item, true);
        }
    }

    void cancel() {
        cancelled.set(true);
        queue.clear();
    }

    /** @return number of folders still waiting for comparison */
    int pendingCount() {
        return Math.max(0, pending.get());
    }

    private void enqueue(UploadItem item, boolean first) {
        if (cancelled.get()) {
            return;
        }
        if (first) {
            queue.addFirst(item);
        } else {
            queue.addLast(item);
        }
        pending.incrementAndGet();
        task.schedule(0);
    }

    private void work() {
        UploadItem item;
        while (!cancelled.get() && (item = queue.pollFirst()) != null) {
            try {
                if (!item.compared) {
                    compare(item);
                }
            } catch (IOException e) {
                LOG.log(Level.INFO, "Comparison of " + item.remotePath + " failed", e);
                item.status = UploadItem.Status.FAILED;
                item.detail = e.getMessage();
                item.compared = true;
                updateAncestors(item);
            } finally {
                pending.decrementAndGet();
            }
            onChange.run();
        }
    }

    /**
     * Compares the direct children of a folder with the server and queues existing sub folders.
     * Synchronous; also used by the upload before transferring an uncompared folder.
     */
    void compare(UploadItem dir) throws IOException {
        synchronized (dir.compareLock) {
            if (dir.compared) {
                return;
            }
            List<UploadItem> kids = dir.children();
            if (!dir.remoteExists) {
                for (UploadItem kid : kids) {
                    kid.markMissing();
                    kid.applyDefaultSelection();
                }
            } else {
                Map<String, FtpFile> remote = new HashMap<>();
                for (FtpFile f : client.listFiles(dir.remotePath)) {
                    remote.put(f.getName(), f);
                }
                for (UploadItem kid : kids) {
                    kid.applyRemote(remote.get(kid.name));
                }
            }
            dir.compared = true;
            for (UploadItem kid : kids) {
                if (kid.directory && kid.remoteExists && !kid.compared) {
                    enqueue(kid, false);
                }
            }
            // before the lock is released: another thread returns as soon as it sees "compared"
            dir.recomputeDirectoryStatus();
        }
        updateAncestors(dir);
    }

    private static void updateAncestors(UploadItem item) {
        for (UploadItem p = item.parent; p != null; p = p.parent) {
            if (!p.recomputeDirectoryStatus() && !p.isRoot()) {
                break;
            }
        }
    }
}
