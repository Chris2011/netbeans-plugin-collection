package io.github.chris2011.netbeans.plugins.ftp.client.explorer;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.transfer.RemoteTransfers;
import io.github.chris2011.netbeans.plugins.ftp.client.transfer.upload.UploadManager;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.BackgroundCall;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.RemoteErrors;

import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import javax.swing.JComponent;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import org.netbeans.api.progress.ProgressHandle;

/**
 * Drag and drop for the remote views:
 * <ul>
 * <li>within/between explorer windows: move on the same server (Ctrl = copy), copy between servers</li>
 * <li>from the desktop / file manager / IDE into a view: upload (with comparison dialog)</li>
 * <li>from a view to the desktop / file manager / IDE: download when dropped</li>
 * </ul>
 */
public final class RemoteTransferHandler extends TransferHandler {

    private static final long serialVersionUID = 1L;

    /** Remote entries dragged from one of our views (same JVM). */
    static final DataFlavor REMOTE_FLAVOR = createRemoteFlavor();

    /** Selection of the drag that is currently running in this IDE (drag-over must not read the data). */
    private static volatile RemoteSelection activeDrag;

    private final FtpExplorerTopComponent explorer;
    private final Function<JComponent, List<FtpFile>> selection;
    private final Function<TransferSupport, String> dropDirectory;

    /**
     * @param selection     entries to drag from the given component
     * @param dropDirectory remote directory for the current drop location, or null if not droppable
     */
    public RemoteTransferHandler(FtpExplorerTopComponent explorer, Function<JComponent, List<FtpFile>> selection,
            Function<TransferSupport, String> dropDirectory) {
        this.explorer = explorer;
        this.selection = selection;
        this.dropDirectory = dropDirectory;
    }

    private static DataFlavor createRemoteFlavor() {
        try {
            return new DataFlavor(DataFlavor.javaJVMLocalObjectMimeType + ";class=" + RemoteSelection.class.getName(),
                "Remote files", RemoteSelection.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------------------ export (drag)

    @Override
    public int getSourceActions(JComponent c) {
        return COPY_OR_MOVE;
    }

    @Override
    protected Transferable createTransferable(JComponent c) {
        if (!explorer.isConnected()) {
            return null;
        }
        List<FtpFile> files = selection.apply(c);
        if (files == null || files.isEmpty()) {
            return null;
        }
        RemoteSelection sel = new RemoteSelection(explorer, new ArrayList<>(files));
        activeDrag = sel;
        return new RemoteFilesTransferable(sel);
    }

    @Override
    protected void exportDone(JComponent source, Transferable data, int action) {
        // Moves are executed by the drop target; drops outside only copy (download)
        activeDrag = null;
    }

    // ------------------------------------------------------------------ import (drop)

    @Override
    public boolean canImport(TransferSupport support) {
        if (!explorer.isConnected()) {
            return false;
        }
        boolean remote = support.isDataFlavorSupported(REMOTE_FLAVOR);
        if (!remote && !support.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
            return false;
        }
        String target = support.isDrop() ? dropDirectory.apply(support) : null;
        if (target == null) {
            return false;
        }
        if (remote) {
            RemoteSelection sel = remoteSelection(support);
            if (sel == null) {
                return false;
            }
            if (sameServer(sel) && RemoteTransfers.isInsideAny(target, sel.files())) {
                return false; // folder into itself
            }
            if (!sameServer(sel) && support.isDrop()) {
                support.setDropAction(COPY); // between servers always copy
            }
        } else if (support.isDrop() && (support.getSourceDropActions() & COPY) != 0) {
            // Files from outside are always copied (uploaded), never moved
            support.setDropAction(COPY);
        }
        support.setShowDropLocation(true);
        return true;
    }

    @Override
    public boolean importData(TransferSupport support) {
        if (!canImport(support)) {
            return false;
        }
        String target = dropDirectory.apply(support);
        try {
            if (support.isDataFlavorSupported(REMOTE_FLAVOR)) {
                RemoteSelection sel = remoteSelection(support);
                if (sel == null) {
                    return false;
                }
                boolean move = sameServer(sel) && support.getDropAction() == MOVE;
                // Show dialogs after the drop has finished (not inside the DnD callback)
                SwingUtilities.invokeLater(() -> remoteDrop(sel, target, move));
                return true;
            }
            @SuppressWarnings("unchecked")
            List<File> files = (List<File>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor);
            if (files == null || files.isEmpty()) {
                return false;
            }
            List<File> copy = new ArrayList<>(files);
            SwingUtilities.invokeLater(() ->
                UploadManager.upload(explorer.getFtpClient(), target, copy, explorer::refreshPath));
            return true;
        } catch (UnsupportedFlavorException | IOException e) {
            RemoteErrors.show("Drag & Drop", "Drop failed", e);
            return false;
        }
    }

    private void remoteDrop(RemoteSelection sel, String target, boolean move) {
        int count = sel.files().size();
        String what = count == 1 ? "“" + sel.files().get(0).getName() + "”" : count + " items";
        if (move) {
            int answer = JOptionPane.showConfirmDialog(explorer,
                "Move " + what + " to “" + target + "”?\n\n(Hold Ctrl while dragging to copy)",
                "Move", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) {
                return;
            }
            RemoteTransfers.move(explorer.getFtpClient(), sel.files(), target, dir -> {
                explorer.refreshPath(dir);
                if (sel.source() != explorer) {
                    sel.source().refreshPath(dir);
                }
            });
        } else {
            FtpClient source = sel.source().getFtpClient();
            RemoteTransfers.copy(source, sel.files(), explorer.getFtpClient(), target, explorer::refreshPath);
        }
    }

    private boolean sameServer(RemoteSelection sel) {
        return sel.source().getConnection().getId().equals(explorer.getConnection().getId());
    }

    private static RemoteSelection remoteSelection(TransferSupport support) {
        RemoteSelection sel = activeDrag;
        if (sel != null) {
            return sel;
        }
        try {
            return (RemoteSelection) support.getTransferable().getTransferData(REMOTE_FLAVOR);
        } catch (UnsupportedFlavorException | IOException | IllegalStateException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------ transferable

    record RemoteSelection(FtpExplorerTopComponent source, List<FtpFile> files) {
    }

    /**
     * Offers the remote entries to our own views and a lazily downloaded file list to
     * everybody else (desktop, Explorer, IDE). The download happens when the drop target
     * asks for the data, i.e. on drop.
     */
    private static final class RemoteFilesTransferable implements Transferable {

        private final RemoteSelection selection;
        private List<File> downloaded;
        private boolean downloading;

        RemoteFilesTransferable(RemoteSelection selection) {
            this.selection = selection;
        }

        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[]{REMOTE_FLAVOR, DataFlavor.javaFileListFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return REMOTE_FLAVOR.equals(flavor) || DataFlavor.javaFileListFlavor.equals(flavor);
        }

        @Override
        public synchronized Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException, IOException {
            if (REMOTE_FLAVOR.equals(flavor)) {
                return selection;
            }
            if (!DataFlavor.javaFileListFlavor.equals(flavor)) {
                throw new UnsupportedFlavorException(flavor);
            }
            if (downloaded == null) {
                if (downloading) {
                    // asked again from inside the event loop that keeps the IDE responsive
                    throw new IOException("A download is already running");
                }
                downloading = true;
                File tempDir = Files.createTempDirectory("ftp-dnd-").toFile();
                // The file manager may still copy after the drop: remove the files when the IDE exits
                Runtime.getRuntime().addShutdownHook(new Thread(() -> RemoteTransfers.deleteRecursively(tempDir)));
                AtomicBoolean cancelled = new AtomicBoolean();
                ProgressHandle handle = ProgressHandle.createHandle("Downloading for drag & drop", () -> {
                    cancelled.set(true);
                    return true;
                });
                handle.start();
                handle.switchToIndeterminate();
                try {
                    // Download in the background; the IDE stays responsive meanwhile
                    downloaded = BackgroundCall.call(() -> RemoteTransfers.download(
                        selection.source().getFtpClient(), selection.files(), tempDir, handle, cancelled));
                } catch (IOException e) {
                    if (!cancelled.get()) {
                        RemoteErrors.show("Download", "Could not download the files from the server", e);
                    }
                    throw e;
                } finally {
                    downloading = false;
                    handle.finish();
                }
            }
            return downloaded;
        }
    }
}
