package io.github.chris2011.netbeans.plugins.ftp.client.explorer;

import io.github.chris2011.netbeans.plugins.ftp.client.archive.RemoteArchiver;
import io.github.chris2011.netbeans.plugins.ftp.client.editor.FtpFileOpener;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import io.github.chris2011.netbeans.plugins.ftp.client.transfer.upload.UploadManager;

import java.util.List;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;

/**
 * Context menu shared by the Miller column and tree views.
 */
public final class RemoteFileActions {

    private RemoteFileActions() {
    }

    /**
     * @param tc         explorer window
     * @param currentDir directory shown in the list where the menu was opened
     * @param selection  selected entries of that directory (may be empty)
     */
    public static JPopupMenu createMenu(FtpExplorerTopComponent tc, String currentDir, List<FtpFile> selection) {
        JPopupMenu menu = new JPopupMenu();
        boolean connected = tc.isConnected();

        if (selection.size() == 1 && selection.get(0).isFile()) {
            FtpFile file = selection.get(0);
            JMenuItem open = new JMenuItem("Open");
            open.addActionListener(e -> FtpFileOpener.openFile(file, tc.getFtpClient()));
            open.setEnabled(connected);
            menu.add(open);
            menu.addSeparator();
        }

        String uploadTarget = selection.size() == 1 && selection.get(0).isDirectory()
            ? selection.get(0).getPath() : currentDir;
        JMenuItem upload = new JMenuItem("Upload to “" + displayName(uploadTarget) + "” …");
        upload.addActionListener(e -> UploadManager.chooseAndUpload(tc, tc.getFtpClient(), uploadTarget,
            tc::refreshPath));
        upload.setEnabled(connected);
        menu.add(upload);

        menu.addSeparator();

        JMenuItem pack = new JMenuItem(selection.size() > 1 ? "Pack (" + selection.size() + " items) …" : "Pack …");
        pack.addActionListener(e -> RemoteArchiver.compress(tc.getFtpClient(), currentDir, selection, tc::refreshPath));
        pack.setEnabled(connected && !selection.isEmpty());
        menu.add(pack);

        JMenuItem unpack = new JMenuItem("Unpack");
        boolean single = selection.size() == 1 && selection.get(0).isFile();
        unpack.addActionListener(e -> RemoteArchiver.extract(tc.getFtpClient(), selection.get(0), tc::refreshPath));
        unpack.setEnabled(connected && single && RemoteArchiver.isArchive(selection.get(0).getName()));
        menu.add(unpack);

        menu.addSeparator();

        JMenuItem delete = new JMenuItem(selection.size() > 1 ? "Delete (" + selection.size() + " items) …" : "Delete …");
        delete.setAccelerator(javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_DELETE, 0));
        delete.addActionListener(e -> deleteSelection(tc, selection));
        delete.setEnabled(connected && !selection.isEmpty());
        menu.add(delete);

        menu.addSeparator();

        JMenuItem refresh = new JMenuItem("Refresh");
        refresh.addActionListener(e -> tc.refreshPath(currentDir));
        refresh.setEnabled(connected);
        menu.add(refresh);

        return menu;
    }

    /** Delete with confirmation (EDT). */
    public static void deleteSelection(FtpExplorerTopComponent tc, List<FtpFile> selection) {
        List<FtpFile> files = new java.util.ArrayList<>();
        for (FtpFile f : selection) {
            if (!f.isRoot()) {
                files.add(f);
            }
        }
        io.github.chris2011.netbeans.plugins.ftp.client.transfer.RemoteTransfers.confirmAndDelete(
            tc, tc.getFtpClient(), files, tc::refreshPath);
    }

    private static String displayName(String path) {
        if (path == null || path.equals("/") || path.isEmpty()) {
            return "/";
        }
        String p = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
        return p.substring(p.lastIndexOf('/') + 1);
    }
}
