package io.github.chris2011.netbeans.plugins.ftp.client.transfer;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.Protocol;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.RemoteClient;
import io.github.chris2011.netbeans.plugins.ftp.client.transfer.upload.UploadManager;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.RemoteErrors;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;

import java.io.File;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.netbeans.api.progress.ProgressHandle;
import org.openide.NotifyDescriptor;
import org.openide.awt.StatusDisplayer;
import org.openide.util.RequestProcessor;

/**
 * Server side move, copy between directories/connections and recursive download
 * (used by drag and drop).
 */
public final class RemoteTransfers {

    private static final RequestProcessor RP = new RequestProcessor("RemoteTransfers", 2);

    private RemoteTransfers() {
    }

    /**
     * @return true if {@code targetDir} is one of the files or lies below one of them
     */
    public static boolean isInsideAny(String targetDir, List<FtpFile> files) {
        String target = normalize(targetDir);
        for (FtpFile f : files) {
            String p = normalize(f.getPath());
            if (f.isDirectory() && (target.equals(p) || target.startsWith(p.endsWith("/") ? p : p + "/"))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Moves files on the same server (rename). Entries that already exist in the target are skipped.
     *
     * @param refresh called (background thread) for every directory that changed
     */
    public static void move(FtpClient client, List<FtpFile> files, String targetDir, Consumer<String> refresh) {
        RP.post(() -> {
            ProgressHandle handle = ProgressHandle.createHandle("Moving to " + targetDir);
            handle.start(files.size());
            List<String> errors = new ArrayList<>();
            Set<String> changedDirs = new LinkedHashSet<>();
            int moved = 0;
            try {
                Set<String> existing = new HashSet<>();
                for (FtpFile f : client.listFiles(targetDir)) {
                    existing.add(f.getName());
                }
                int i = 0;
                for (FtpFile f : files) {
                    handle.progress(f.getName(), i++);
                    String parent = f.getParentPath() == null ? "/" : f.getParentPath();
                    if (normalize(parent).equals(normalize(targetDir))) {
                        continue; // already there
                    }
                    String dest = RemoteClient.childPath(targetDir, f.getName());
                    if (existing.contains(f.getName())) {
                        errors.add(dest + "\n    already exists – not moved");
                        continue;
                    }
                    try {
                        client.rename(f.getPath(), dest);
                        moved++;
                        changedDirs.add(parent);
                    } catch (IOException e) {
                        errors.add(f.getPath() + "\n    " + RemoteErrors.describe(e).replace("\n", "\n    "));
                    }
                }
            } catch (IOException e) {
                errors.add(targetDir + "\n    " + RemoteErrors.describe(e).replace("\n", "\n    "));
            } finally {
                handle.finish();
            }
            changedDirs.add(targetDir);
            for (String dir : changedDirs) {
                refresh.accept(dir);
            }
            StatusDisplayer.getDefault().setStatusText(moved + " item(s) moved to " + targetDir);
            if (!errors.isEmpty()) {
                RemoteErrors.showMessage("Move – errors",
                    moved + " item(s) moved, " + errors.size() + " error(s) (server messages):\n\n"
                        + String.join("\n\n", errors),
                    NotifyDescriptor.ERROR_MESSAGE);
            }
        });
    }

    /**
     * Copies files to another directory or another connection: download to a temporary
     * directory, then upload (with the comparison dialog if something already exists).
     */
    public static void copy(FtpClient source, List<FtpFile> files, FtpClient target, String targetDir,
            Consumer<String> refresh) {
        RP.post(() -> {
            File tempDir;
            List<File> local;
            AtomicBoolean cancelled = new AtomicBoolean();
            ProgressHandle handle = ProgressHandle.createHandle("Copying to " + targetDir, () -> {
                cancelled.set(true);
                return true;
            });
            handle.start();
            handle.switchToIndeterminate();
            try {
                tempDir = Files.createTempDirectory("ftp-copy-").toFile();
            } catch (IOException e) {
                handle.finish();
                RemoteErrors.show("Copy", "Could not create temporary directory", e);
                return;
            }
            try {
                local = download(source, files, tempDir, handle, cancelled);
            } catch (IOException e) {
                if (!cancelled.get()) {
                    RemoteErrors.show("Copy", "Could not download the files from the server", e);
                }
                deleteRecursively(tempDir);
                return;
            } finally {
                handle.finish();
            }
            File cleanup = tempDir;
            UploadManager.upload(target, targetDir, local, dir -> {
                refresh.accept(dir);
                deleteRecursively(cleanup);
            });
        });
    }

    /**
     * Asks for confirmation and deletes the entries on the server (folders including content).
     * Must be called on the EDT.
     *
     * @param refresh called (background thread) for every directory that changed
     */
    public static void confirmAndDelete(java.awt.Component parent, FtpClient client, List<FtpFile> files,
            Consumer<String> refresh) {
        if (files.isEmpty() || !client.isConnected()) {
            return;
        }
        long folders = files.stream().filter(f -> f.isDirectory() && !f.isSymbolicLink()).count();
        String what = files.size() == 1
            ? (folders == 1 ? "the folder" : "the file") + " “" + files.get(0).getName() + "”"
            : files.size() + " items" + (folders > 0 ? " (including " + folders + " folder(s))" : "");
        boolean trash = client.getConnection().getProtocol() == Protocol.GOOGLE_DRIVE;
        String message = "Really delete " + what + " on the server?"
            + (folders > 0 ? "\n\nFolders are deleted with all their contents." : "")
            + (trash ? "\n\nGoogle Drive: The items are moved to the trash."
                : "\n\nThis cannot be undone.");
        int answer = javax.swing.JOptionPane.showConfirmDialog(parent, message, "Delete",
            javax.swing.JOptionPane.YES_NO_OPTION, javax.swing.JOptionPane.WARNING_MESSAGE);
        if (answer == javax.swing.JOptionPane.YES_OPTION) {
            delete(client, new ArrayList<>(files), refresh);
        }
    }

    private static void delete(FtpClient client, List<FtpFile> files, Consumer<String> refresh) {
        RP.post(() -> {
            AtomicBoolean cancelled = new AtomicBoolean();
            ProgressHandle handle = ProgressHandle.createHandle("Deleting on the server", () -> {
                cancelled.set(true);
                return true;
            });
            handle.start();
            handle.switchToIndeterminate();
            List<String> errors = new ArrayList<>();
            Set<String> changedDirs = new LinkedHashSet<>();
            int[] deleted = {0};
            // Own connection: browsing stays responsive while a big folder is deleted
            FtpClient session = client.openTransferClient();
            try {
                for (FtpFile f : files) {
                    if (cancelled.get()) {
                        break;
                    }
                    if (deleteEntry(session, f, handle, cancelled, errors, deleted)) {
                        changedDirs.add(f.getParentPath() == null ? "/" : f.getParentPath());
                    }
                }
            } finally {
                client.closeTransferClient(session);
                handle.finish();
            }
            for (String dir : changedDirs) {
                refresh.accept(dir);
            }
            StatusDisplayer.getDefault().setStatusText(deleted[0] + " item(s) deleted"
                + (cancelled.get() ? " (cancelled)" : ""));
            if (!errors.isEmpty()) {
                RemoteErrors.showMessage("Delete – errors",
                    deleted[0] + " item(s) deleted, " + errors.size() + " error(s) (server messages):\n\n"
                        + String.join("\n\n", errors),
                    NotifyDescriptor.ERROR_MESSAGE);
            }
        });
    }

    /**
     * @return true if the entry was removed
     */
    private static boolean deleteEntry(FtpClient client, FtpFile f, ProgressHandle handle, AtomicBoolean cancelled,
            List<String> errors, int[] deleted) {
        if (cancelled.get()) {
            return false;
        }
        handle.progress(f.getPath());
        try {
            if (f.isSymbolicLink() || !f.isDirectory()) {
                // Links are removed themselves, never the content of their target
                client.deleteFile(f.getPath());
            } else {
                if (!client.deletesDirectoriesRecursively()) {
                    boolean allRemoved = true;
                    for (FtpFile child : client.listFiles(f.getPath())) {
                        allRemoved &= deleteEntry(client, child, handle, cancelled, errors, deleted);
                    }
                    if (!allRemoved || cancelled.get()) {
                        return false; // folder is not empty - its error is already reported
                    }
                }
                client.deleteDirectory(f.getPath());
            }
            deleted[0]++;
            return true;
        } catch (IOException e) {
            errors.add(f.getPath() + "\n    " + RemoteErrors.describe(e).replace("\n", "\n    "));
            return false;
        }
    }

    /**
     * Downloads files and folders (recursively) into {@code targetDir}.
     *
     * @return the top level local files, in the order of {@code files}
     */
    public static List<File> download(FtpClient client, List<FtpFile> files, File targetDir,
            ProgressHandle handle, AtomicBoolean cancelled) throws IOException {
        // Own connection: browsing stays responsive while the download runs
        FtpClient session = client.openTransferClient();
        try {
            List<File> result = new ArrayList<>();
            for (FtpFile f : files) {
                File local = downloadEntry(session, f, targetDir, handle, cancelled);
                if (local != null) {
                    result.add(local);
                }
            }
            return result;
        } catch (IOException e) {
            if (cancelled != null && cancelled.get()) {
                throw new InterruptedIOException("cancelled");
            }
            throw e;
        } finally {
            client.closeTransferClient(session);
        }
    }

    private static File downloadEntry(FtpClient client, FtpFile remote, File dir, ProgressHandle handle,
            AtomicBoolean cancelled) throws IOException {
        if (cancelled != null && cancelled.get()) {
            throw new InterruptedIOException("cancelled");
        }
        String name = safeName(remote.getName());
        if (name == null) {
            return null;
        }
        File local = new File(dir, name);
        if (handle != null) {
            handle.progress(remote.getPath());
        }
        if (remote.isDirectory()) {
            if (!local.isDirectory() && !local.mkdirs()) {
                throw new IOException("Could not create local directory: " + local);
            }
            for (FtpFile child : client.listFiles(remote.getPath())) {
                downloadEntry(client, child, local, handle, cancelled);
            }
        } else {
            try (OutputStream out = new CancellableOutputStream(Files.newOutputStream(local.toPath()), cancelled)) {
                client.downloadFile(remote.getPath(), out);
            }
        }
        return local;
    }

    /** Aborts a running download when the user cancels. */
    private static final class CancellableOutputStream extends java.io.FilterOutputStream {

        private final AtomicBoolean cancelled;

        CancellableOutputStream(OutputStream out, AtomicBoolean cancelled) {
            super(out);
            this.cancelled = cancelled;
        }

        @Override
        public void write(int b) throws IOException {
            check();
            out.write(b);
        }

        @Override
        public void write(byte[] b, int off, int len) throws IOException {
            check();
            out.write(b, off, len);
        }

        private void check() throws InterruptedIOException {
            if (cancelled != null && cancelled.get()) {
                throw new InterruptedIOException("cancelled");
            }
        }
    }

    /**
     * Server supplied names must not escape the target directory or contain characters the
     * local file system rejects.
     */
    static String safeName(String name) {
        if (name == null) {
            return null;
        }
        String n = name.replace('/', '_').replace('\\', '_').replaceAll("[:*?\"<>|\\p{Cntrl}]", "_").trim();
        if (n.isEmpty() || n.equals(".") || n.equals("..")) {
            return null;
        }
        return n;
    }

    public static void deleteRecursively(File dir) {
        if (dir == null || !dir.exists()) {
            return;
        }
        try (Stream<java.nio.file.Path> walk = Files.walk(dir.toPath())) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
        } catch (IOException e) {
            dir.deleteOnExit();
        }
    }

    private static String normalize(String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        return path.length() > 1 && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
    }
}
