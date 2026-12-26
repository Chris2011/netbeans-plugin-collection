package io.github.chris2011.netbeans.plugins.ftp.client.e2e;

import static io.github.chris2011.netbeans.plugins.ftp.client.e2e.E2ESupport.*;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.Protocol;
import io.github.chris2011.netbeans.plugins.ftp.client.explorer.FtpExplorerTopComponent;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import io.github.chris2011.netbeans.plugins.ftp.client.transfer.upload.UploadManager;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.Rectangle;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;
import org.netbeans.jemmy.operators.JListOperator;
import org.netbeans.jemmy.operators.JMenuItemOperator;
import org.netbeans.jemmy.operators.JTreeOperator;

/**
 * Explorer window (Miller columns, tree view, transfers) against an embedded FTP server on 127.0.0.1.
 * An EDT monitor fails the run when the UI is blocked for more than 500 ms.
 */
public final class ExplorerE2E {

    static final int RATE = 5 * 1024 * 1024; // server limit: 5 MB/s, so transfers take seconds
    static final long MAX_EDT_STALL_MS = 500;
    static volatile String step = "setup";
    static volatile long maxEdtStallMs;
    static volatile String maxEdtStallStep = "";
    static File serverRoot;
    static Path work;
    static FtpExplorerTopComponent tc;

    public static void main(String[] args) throws Throwable {
        work = prepare("work");
        int port = startServer();

        FtpConnection connection = new FtpConnection("E2E", "127.0.0.1", port, "anonymous", "e2e@test");
        connection.setProtocol(Protocol.FTP);
        connection.setPassiveMode(true);
        SwingUtilities.invokeAndWait(() -> {
            tc = new FtpExplorerTopComponent(connection);
            JFrame frame = new JFrame("FTP Client E2E");
            frame.add(tc);
            frame.setSize(1400, 800);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            showStepsIn(frame);
        });

        // measure from the first plugin action on: the harness itself boots the NetBeans core
        // (preferences, signed jars) on the EDT while the window is created, which the IDE has done long before
        SwingUtilities.invokeAndWait(() -> { });
        Thread.sleep(1500);
        startEdtMonitor();
        try {
            step("connect", ExplorerE2E::connect);
            step("hidden files", ExplorerE2E::hiddenFiles);
            step("navigate (umlauts)", ExplorerE2E::navigate);
            step("drag out without freeze", ExplorerE2E::dragOutWithoutFreeze);
            step("upload with comparison and resume", ExplorerE2E::uploadWithComparison);
            step("delete via context menu", ExplorerE2E::deleteViaContextMenu);
            step("tree view", ExplorerE2E::treeView);
        } finally {
            System.out.println("Max EDT stall: " + maxEdtStallMs + " ms (step: " + maxEdtStallStep + ")");
            if (maxEdtStallMs > MAX_EDT_STALL_MS) {
                fail("EDT blocked for " + maxEdtStallMs + " ms in step " + maxEdtStallStep);
            }
            finish("EXPLORER");
        }
    }

    static void step(String name, Check c) {
        step = name;
        check(name, c);
    }

    // ------------------------------------------------------------------ steps

    static Object connect() throws Exception {
        push(button("Connect"));
        waitFor("root column lists docs", () -> names(millerList(0)).contains("docs"), 15000);
        return null;
    }

    static Object hiddenFiles() throws Exception {
        assertTrue(names(millerList(0)).contains(".htaccess"), "hidden file shown by default");
        AbstractButton box = button("Hidden files");
        push(box);
        waitFor(".htaccess hidden", () -> !names(millerList(0)).contains(".htaccess")
            && names(millerList(0)).contains("docs"), 10000);
        push(box);
        waitFor(".htaccess shown again", () -> names(millerList(0)).contains(".htaccess"), 10000);
        return null;
    }

    static Object navigate() throws Exception {
        doubleClick(millerList(0), "docs");
        waitFor("docs column", () -> millerLists().size() >= 2 && names(millerList(1)).contains("readme.txt"), 10000);
        doubleClick(millerList(1), "sub");
        waitFor("sub column with umlaut file", () -> millerLists().size() >= 3
            && names(millerList(2)).contains("ä ö ü.txt"), 10000);
        return null;
    }

    /** Dropping files on the desktop downloads them; the IDE must stay responsive meanwhile. */
    @SuppressWarnings("unchecked")
    static Object dragOutWithoutFreeze() throws Throwable {
        JList<FtpFile> list = millerList(0);
        select(list, "big.bin");
        TransferHandler handler = onEdt(list::getTransferHandler);
        Method create = TransferHandler.class.getDeclaredMethod("createTransferable", JComponent.class);
        create.setAccessible(true);
        Transferable t = onEdt(() -> {
            try {
                return (Transferable) create.invoke(handler, list);
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        });
        AtomicReference<Object> result = new AtomicReference<>();
        long start = System.currentTimeMillis();
        // the file manager asks for the data on the EDT, exactly like here
        SwingUtilities.invokeLater(() -> {
            try {
                result.set(t.getTransferData(DataFlavor.javaFileListFlavor));
            } catch (Exception e) {
                result.set(e);
            }
        });
        // while downloading: browsing must work (other connection) and the UI must react
        Thread.sleep(500);
        assertTrue(result.get() == null, "download still running (rate limit)");
        long browse = System.currentTimeMillis();
        doubleClick(millerList(0), "docs");
        waitFor("browsing during download", () -> millerLists().size() >= 2
            && names(millerList(1)).contains("readme.txt"), 5000);
        long browseMs = System.currentTimeMillis() - browse - PAUSE;
        assertTrue(result.get() == null, "browsing finished before the download");
        waitFor("download finished", () -> result.get() != null, 30000);
        if (result.get() instanceof Exception e) {
            throw e;
        }
        List<File> files = (List<File>) result.get();
        assertTrue(files.size() == 1 && files.get(0).length() == 20L * 1024 * 1024, "downloaded big.bin complete: " + files);
        return "browsing during download " + browseMs + " ms, download " + (System.currentTimeMillis() - start) + " ms";
    }

    static Object uploadWithComparison() throws Throwable {
        Path local = work.resolve("local/site");
        Files.createDirectories(local.resolve("sub"));
        byte[] partial = new byte[2 * 1024 * 1024];
        new Random(7).nextBytes(partial);
        Files.writeString(local.resolve("done.txt"), "already there");
        Files.write(local.resolve("partial.bin"), partial);
        Files.writeString(local.resolve("new.txt"), "new");
        Files.writeString(local.resolve("sub").resolve("deep.txt"), "deep");
        // state of the server after a broken first upload
        File remoteSite = new File(serverRoot, "site");
        remoteSite.mkdirs();
        Files.writeString(remoteSite.toPath().resolve("done.txt"), "already there");
        Files.write(remoteSite.toPath().resolve("partial.bin"), Arrays.copyOf(partial, 500 * 1024));

        SwingUtilities.invokeLater(() -> UploadManager.upload(tc.getFtpClient(), "/",
            List.of(local.toFile()), tc::refreshPath));
        Dialog dialog = waitForDialog("Comparison", 10000);
        waitFor("comparison complete", () -> {
            String s = labelText(dialog, "Selected");
            return s != null && !s.contains("comparing") && s.contains("Missing: 2")
                && s.contains("Incomplete: 1") && s.contains("Transferred: 1");
        }, 15000);
        String summary = labelText(dialog, "Selected").replaceAll("<[^>]+>", "").replace("&nbsp;", " ");
        pause();
        push(button(dialog, "Upload"));
        waitFor("upload finished", () -> new File(remoteSite, "sub/deep.txt").exists()
            && new File(remoteSite, "new.txt").exists()
            && new File(remoteSite, "partial.bin").length() == partial.length, 20000);
        Thread.sleep(300);
        assertTrue(Arrays.equals(partial, Files.readAllBytes(remoteSite.toPath().resolve("partial.bin"))),
            "resumed file is identical to the local file");
        return summary;
    }

    static Object deleteViaContextMenu() throws Throwable {
        waitFor("root column", () -> names(millerList(0)).contains("big.bin"), 5000);
        JList<FtpFile> list = millerList(0);
        int index = names(list).indexOf("big.bin");
        Rectangle cell = onEdt(() -> list.getCellBounds(index, index));
        new JListOperator(list).clickForPopup(cell.x + 10, cell.y + cell.height / 2);
        JMenuItem delete = waitForValue("context menu", () -> find(JMenuItem.class,
            m -> m.isShowing() && m.getText().startsWith("Delete")), 5000);
        pause();
        new JMenuItemOperator(delete).push();
        Dialog confirm = waitForDialog("Delete", 5000);
        push(button(confirm, "Ja", "Yes"));
        waitFor("big.bin deleted on server", () -> !new File(serverRoot, "big.bin").exists(), 10000);
        waitFor("big.bin gone from view", () -> !names(millerList(0)).contains("big.bin"), 10000);
        return null;
    }

    static Object treeView() throws Throwable {
        push(button("Tree View"));
        JTree tree = waitForValue("tree", () -> find(JTree.class, JTree::isShowing), 5000);
        TreePath docs = waitForValue("docs node in tree", () -> onEdt(() -> {
            TreeModel m = tree.getModel();
            Object root = m.getRoot();
            for (int i = 0; i < m.getChildCount(root); i++) {
                Object c = m.getChild(root, i);
                if (c.toString().equals("docs")) {
                    return new TreePath(new Object[]{root, c});
                }
            }
            return null;
        }), 10000);
        new JTreeOperator(tree).selectPath(docs);
        JTable table = find(JTable.class, JTable::isShowing);
        waitFor("table shows docs", () -> onEdt(() -> {
            for (int r = 0; r < table.getRowCount(); r++) {
                if ("readme.txt".equals(table.getValueAt(r, 0))) {
                    return true;
                }
            }
            return false;
        }), 10000);
        return null;
    }

    // ------------------------------------------------------------------ server

    static int startServer() throws Exception {
        serverRoot = work.resolve("server").toFile();
        new File(serverRoot, "docs/sub").mkdirs();
        new File(serverRoot, ".git").mkdirs();
        Files.writeString(serverRoot.toPath().resolve("docs/readme.txt"), "Hallo\n");
        Files.writeString(serverRoot.toPath().resolve("docs/sub/ä ö ü.txt"), "Umlaute\n");
        Files.writeString(serverRoot.toPath().resolve(".htaccess"), "# hidden\n");
        Files.write(serverRoot.toPath().resolve("big.bin"), new byte[20 * 1024 * 1024]);
        return startAnonymousFtp(serverRoot, work, RATE);
    }

    // ------------------------------------------------------------------ EDT monitor

    static volatile long pingStart;
    static volatile boolean pingPending;

    static void startEdtMonitor() {
        // watchdog: shows what the EDT is doing while it does not answer
        Thread dog = new Thread(() -> {
            long dumpedFor = -1;
            while (true) {
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    return;
                }
                long started = pingStart;
                if (pingPending && started != dumpedFor && (System.nanoTime() - started) / 1_000_000 > 300) {
                    dumpedFor = started;
                    for (var e : Thread.getAllStackTraces().entrySet()) {
                        if (e.getKey().getName().startsWith("AWT-EventQueue")) {
                            System.out.println("      EDT STALL in step '" + step + "':");
                            Arrays.stream(e.getValue()).limit(25).forEach(f -> System.out.println("        at " + f));
                        }
                    }
                }
            }
        }, "edt-watchdog");
        dog.setDaemon(true);
        dog.start();
        Thread t = new Thread(() -> {
            while (true) {
                long start = System.nanoTime();
                pingStart = start;
                pingPending = true;
                try {
                    SwingUtilities.invokeAndWait(() -> { });
                    pingPending = false;
                    long ms = (System.nanoTime() - start) / 1_000_000;
                    if (ms > maxEdtStallMs) {
                        maxEdtStallMs = ms;
                        maxEdtStallStep = step;
                    }
                    Thread.sleep(20);
                } catch (Exception e) {
                    return;
                }
            }
        }, "edt-monitor");
        t.setDaemon(true);
        t.start();
    }

    // ------------------------------------------------------------------ helpers

    @SuppressWarnings({"unchecked", "rawtypes"})
    static List<JList<FtpFile>> millerLists() throws Exception {
        return onEdt(() -> {
            List<JList<FtpFile>> lists = new ArrayList<>();
            collect(tc, JList.class, l -> l.isShowing() && isInMillerColumn(l), (List) lists);
            lists.sort(Comparator.comparingInt(l -> l.getLocationOnScreen().x));
            return lists;
        });
    }

    static JList<FtpFile> millerList(int i) throws Exception {
        List<JList<FtpFile>> lists = millerLists();
        if (i >= lists.size()) {
            throw new IllegalStateException("no column " + i);
        }
        return lists.get(i);
    }

    static boolean isInMillerColumn(Component c) {
        for (Component p = c; p != null; p = p.getParent()) {
            if (p.getClass().getSimpleName().equals("MillerColumn")) {
                return true;
            }
        }
        return false;
    }

    static List<String> names(JList<FtpFile> list) throws Exception {
        return onEdt(() -> {
            List<String> names = new ArrayList<>();
            for (int i = 0; i < list.getModel().getSize(); i++) {
                names.add(list.getModel().getElementAt(i).getName());
            }
            return names;
        });
    }

    static void select(JList<FtpFile> list, String name) throws Exception {
        int index = names(list).indexOf(name);
        assertTrue(index >= 0, name + " in list");
        new JListOperator(list).clickOnItem(index, 1);
        pause();
    }

    static void doubleClick(JList<FtpFile> list, String name) throws Exception {
        int index = names(list).indexOf(name);
        assertTrue(index >= 0, name + " in list");
        new JListOperator(list).clickOnItem(index, 2);
        pause();
    }

    static String labelText(Dialog d, String contains) throws Exception {
        JLabel l = find(d, JLabel.class, x -> x.getText() != null && x.getText().contains(contains));
        return l == null ? null : onEdt(l::getText);
    }
}
