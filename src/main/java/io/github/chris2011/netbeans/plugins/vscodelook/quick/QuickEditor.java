package io.github.chris2011.netbeans.plugins.vscodelook.quick;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import io.github.chris2011.netbeans.plugins.vscodelook.structure.Grammars;
import java.awt.EventQueue;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JOptionPane;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.filechooser.FileSystemView;
import org.netbeans.api.editor.completion.Completion;

/**
 * A small editor that opens at once, a program of its own with one window and a tab for each file: {@link QuickEditorSetup} puts it into "Open
 * with" of Windows. While NetBeans runs and this window is not open, the file goes there instead; its button starts NetBeans with the file.
 * The editor in it is that of NetBeans, with its modules but without the IDE around it; what the IDE's languages know of a
 * file comes from tree-sitter ({@link QuickCode}).
 */
public class QuickEditor extends javax.swing.JFrame {

    /** System properties {@link QuickEditorSetup} starts it with, besides {@link Grammars#QUICK_DIR}. */
    static final String NETBEANS = "vscodelook.quick.netbeans";
    static final String USERDIR = "vscodelook.quick.userdir";
    static final String DARK = "vscodelook.quick.dark";
    static final String FONT = "vscodelook.quick.font";
    /** In the folder of the Quick Editor: NetBeans writes it when its window is there. */
    static final String READY = "ready";

    /** The launcher's exit code when a running NetBeans took the file (CLIHandler.Status.CONNECTED). */
    private static final int TAKEN = -252;

    private Timer opening;

    public static void main(String[] args) {
        if (args.length == 0) {
            System.exit(2);
        }
        Path path = Path.of(args[0]).toAbsolutePath().normalize();
        try {
            if (QuickInstance.give(path) || isNetBeansRunning() && handOver(path, 0)) {
                return;
            }
            QuickPlatform.findFonts();
            if (!QuickInstance.begin(path)) {
                return;
            }
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(null, "Could not open " + path + "\n" + ex.getMessage(), "Quick Editor", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
        QuickEditor[] window = new QuickEditor[1];
        start(path, () -> {
            window[0] = new QuickEditor();
            window[0].open(path);
        });
        try {
            QuickInstance.listen(file -> window[0].open(file));
        } catch (IOException ex) { // each further file says that this one does not answer
            Logger.getLogger(QuickEditor.class.getName()).log(Level.WARNING, null, ex);
        }
        QuickPlatform.warmUp();
    }

    /** Everything before the window, which {@code show} makes on the event thread. */
    static void start(Path first, Runnable show) {
        QuickPlatform.setUpAddresses();
        QuickPlatform.use(QuickPlatform.mimeType(first.getFileName().toString()));
        EventQueue.invokeLater(() -> {
            setUpLook(Boolean.getBoolean(DARK));
            show.run();
        });
    }

    /** The look of the IDE: FlatLaf with the same file of settings. */
    static void setUpLook(boolean dark) {
        String userdir = System.getProperty(USERDIR);
        File look = userdir == null ? null : new File(userdir, "config/LookAndFeel");
        if (look != null && look.isDirectory()) {
            FlatLaf.registerCustomDefaultsSource(look);
        }
        if (dark) {
            FlatDarkLaf.setup();
        } else {
            FlatLightLaf.setup();
        }
        UIManager.put("nb.dark.theme", dark); // what NetBeans' own look and feels say
    }

    QuickEditor() {
        initComponents();
        netbeansButton.setVisible(System.getProperty(NETBEANS) != null);
        tabs.putClientProperty("JTabbedPane.tabClosable", true);
        tabs.putClientProperty("JTabbedPane.tabCloseToolTipText", "Close (Ctrl+W)");
        tabs.putClientProperty("JTabbedPane.tabCloseCallback", (BiConsumer<JTabbedPane, Integer>) (t, i) -> close(tab(i)));
    }

    /** Shows the file: in the tab it has already, or in a new one. This window comes to the front. */
    void open(Path path) {
        QuickTab tab = null;
        for (int i = 0; i < tabs.getTabCount(); i++) {
            tab = isSame(tab(i).file.path, path) ? tab(i) : tab;
        }
        if (tab == null) {
            try {
                tab = add(TextFile.read(path));
            } catch (IOException | OutOfMemoryError ex) {
                JOptionPane.showMessageDialog(isVisible() ? this : null, "Could not open " + path + "\n" + ex, "Quick Editor",
                        JOptionPane.ERROR_MESSAGE);
                exitWithoutTabs();
                return;
            }
        }
        tabs.setSelectedComponent(tab);
        if (isVisible()) {
            setExtendedState(getExtendedState() & ~ICONIFIED);
            toFront();
        } else {
            setLocationRelativeTo(null);
            setVisible(true);
            EventQueue.invokeLater(this::showIcon); // after the window is there: asking Windows for it takes a moment
        }
        tab.text.requestFocusInWindow();
        Completion.get().hideAll(); // it follows the editor from its first use on
    }

    QuickTab add(TextFile file) {
        QuickTab tab = new QuickTab(file, this::update);
        tab.key(KeyEvent.VK_W, 0, () -> close(tab));
        tab.key(KeyEvent.VK_F4, 0, () -> close(tab));
        for (int next : new int[] {KeyEvent.VK_TAB, KeyEvent.VK_PAGE_DOWN}) {
            tab.key(next, 0, () -> select(1));
        }
        tab.key(KeyEvent.VK_TAB, InputEvent.SHIFT_DOWN_MASK, () -> select(-1));
        tab.key(KeyEvent.VK_PAGE_UP, 0, () -> select(-1));
        tabs.addTab(file.path.getFileName().toString(), null, tab, file.path.toString());
        return tab;
    }

    private void showIcon() {
        String netbeans = System.getProperty(NETBEANS);
        Icon icon = netbeans == null ? null : FileSystemView.getFileSystemView().getSystemIcon(new File(netbeans), 32, 32);
        if (icon instanceof ImageIcon) {
            setIconImage(((ImageIcon) icon).getImage());
        }
    }

    private static boolean isSame(Path a, Path b) {
        try {
            return a.equals(b) || Files.isSameFile(a, b);
        } catch (IOException ex) { // one of them was deleted
            return false;
        }
    }

    private QuickTab tab(int index) {
        return (QuickTab) tabs.getComponentAt(index);
    }

    /** Null: none is open. */
    QuickTab selected() {
        return (QuickTab) tabs.getSelectedComponent();
    }

    private void select(int step) {
        tabs.setSelectedIndex(Math.floorMod(tabs.getSelectedIndex() + step, tabs.getTabCount()));
    }

    /** Title and buttons for the selected tab, and the names of all. */
    private void update() {
        for (int i = 0; i < tabs.getTabCount(); i++) {
            tabs.setTitleAt(i, (tab(i).modified ? "\u25CF " : "") + tab(i).file.path.getFileName());
        }
        QuickTab tab = selected();
        if (tab != null) {
            saveButton.setEnabled(tab.modified && !tab.goesToNetBeans);
            netbeansButton.setEnabled(opening == null);
            status.setText(tab.status);
            setTitle((tab.modified ? "\u25CF " : "") + tab.file.path.getFileName() + " - " + tab.file.path.getParent());
        }
    }

    private void close(QuickTab tab) {
        if (!tab.goesToNetBeans && tab.mayLeave()) {
            remove(tab);
        }
    }

    private void remove(QuickTab tab) {
        tabs.remove(tab);
        exitWithoutTabs();
    }

    private void exitWithoutTabs() {
        if (tabs.getTabCount() == 0) {
            exit();
        }
    }

    /** Unless another program just gave this one a file. */
    private void exit() {
        if (QuickInstance.end()) {
            dispose();
            System.exit(0);
        }
    }

    // ---- NetBeans ---------------------------------------------------------------------------------------

    /** NetBeans holds a lock on this file as long as it runs, the same its own launcher looks at. */
    static boolean isNetBeansRunning() {
        Path lock = Path.of(System.getProperty(USERDIR, ""), "lock");
        if (!Files.isRegularFile(lock)) {
            return false;
        }
        try (FileChannel c = FileChannel.open(lock, StandardOpenOption.WRITE); FileLock l = c.tryLock(333, 1, false)) {
            return l == null;
        } catch (IOException ex) {
            return false;
        }
    }

    /**
     * NetBeans' launcher with the file, at {@code line} (from 1; 0: anywhere). The JDK is the one of NetBeans, which runs
     * this editor, too: left alone the launcher may find another one that does not know the options of netbeans.conf.
     */
    private static Process launch(Path path, int line) throws IOException {
        return new ProcessBuilder(System.getProperty(NETBEANS), "--jdkhome", System.getProperty("java.home"),
                "--userdir", System.getProperty(USERDIR), "--open", path + (line > 0 ? ":" + line : ""))
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
    }

    /** Gives the file to the NetBeans that runs; false: it did not take it in time. */
    private static boolean handOver(Path path, int line) {
        try {
            Process p = launch(path, line);
            if (p.waitFor(10, TimeUnit.SECONDS)) {
                return p.exitValue() == TAKEN;
            }
            p.destroy(); // still starting, or busy: the file opens here
            return false;
        } catch (IOException ex) {
            return false;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Starts NetBeans with the selected file at the line of the cursor; its tab goes when the window of NetBeans is there. */
    private void openInNetBeans() {
        QuickTab tab = selected();
        if (tab == null || !tab.mayLeave()) {
            return;
        }
        long start = System.currentTimeMillis();
        Path path = tab.file.path;
        int line = tab.line();
        Process p;
        try {
            p = launch(path, line);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Could not start NetBeans\n" + ex, "Quick Editor", JOptionPane.ERROR_MESSAGE);
            return;
        }
        tab.modified = false; // saved, or not wanted
        tab.goesToNetBeans = true;
        tab.text.setEditable(false); // the file is NetBeans' now
        File ready = new File(System.getProperty(Grammars.QUICK_DIR, ""), READY);
        opening = new Timer(300, e -> {
            boolean taken = !p.isAlive() && p.exitValue() == TAKEN;
            boolean started = !taken && ready.lastModified() >= start;
            if (!taken && !started && p.isAlive()) {
                return;
            }
            opening.stop();
            opening = null;
            if (started) {
                try {
                    launch(path, line); // again: the start page of NetBeans came to the front after the file
                } catch (IOException ex) {
                    // the file is open, only not in front
                }
            }
            if (taken || started) {
                remove(tab);
            } else { // it could not start
                tab.goesToNetBeans = false;
                tab.text.setEditable(!tab.file.isBinary());
                tab.setStatus("NetBeans did not open the file");
            }
            update();
        });
        opening.start();
        tab.setStatus("Opening in NetBeans\u2026");
    }

    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        toolBar = new javax.swing.JToolBar();
        netbeansButton = new javax.swing.JButton();
        saveButton = new javax.swing.JButton();
        filler = new javax.swing.Box.Filler(new java.awt.Dimension(0, 0), new java.awt.Dimension(0, 0), new java.awt.Dimension(32767, 0));
        status = new javax.swing.JLabel();
        tabs = new javax.swing.JTabbedPane();

        setDefaultCloseOperation(javax.swing.WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            public void windowClosing(java.awt.event.WindowEvent evt) {
                closing(evt);
            }
        });

        toolBar.setBorder(javax.swing.BorderFactory.createEmptyBorder(6, 8, 6, 12));
        toolBar.setFloatable(false);

        netbeansButton.setText("Open in NetBeans");
        netbeansButton.setToolTipText("Start the IDE with this file");
        netbeansButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                netbeansClicked(evt);
            }
        });
        toolBar.add(netbeansButton);

        saveButton.setText("Save");
        saveButton.setToolTipText("Save (Ctrl+S)");
        saveButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                saveClicked(evt);
            }
        });
        toolBar.add(saveButton);
        toolBar.add(filler);
        toolBar.add(status);

        getContentPane().add(toolBar, java.awt.BorderLayout.NORTH);

        tabs.setTabLayoutPolicy(javax.swing.JTabbedPane.SCROLL_TAB_LAYOUT);
        tabs.setFocusable(false);
        tabs.addChangeListener(new javax.swing.event.ChangeListener() {
            public void stateChanged(javax.swing.event.ChangeEvent evt) {
                tabChanged(evt);
            }
        });
        tabs.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mousePressed(java.awt.event.MouseEvent evt) {
                tabPressed(evt);
            }
        });
        getContentPane().add(tabs, java.awt.BorderLayout.CENTER);

        setSize(new java.awt.Dimension(1000, 700));
    }// </editor-fold>//GEN-END:initComponents

    private void closing(java.awt.event.WindowEvent evt) {//GEN-FIRST:event_closing
        for (int i = 0; i < tabs.getTabCount(); i++) {
            if (tab(i).modified) {
                tabs.setSelectedIndex(i);
                if (!tab(i).mayLeave()) {
                    return;
                }
            }
        }
        exit();
    }//GEN-LAST:event_closing

    private void netbeansClicked(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_netbeansClicked
        openInNetBeans();
    }//GEN-LAST:event_netbeansClicked

    private void saveClicked(java.awt.event.ActionEvent evt) {//GEN-FIRST:event_saveClicked
        selected().save();
        selected().text.requestFocusInWindow();
    }//GEN-LAST:event_saveClicked

    private void tabChanged(javax.swing.event.ChangeEvent evt) {//GEN-FIRST:event_tabChanged
        update();
        if (selected() != null) {
            selected().text.requestFocusInWindow();
        }
    }//GEN-LAST:event_tabChanged

    private void tabPressed(java.awt.event.MouseEvent evt) {//GEN-FIRST:event_tabPressed
        int i = tabs.indexAtLocation(evt.getX(), evt.getY());
        if (i >= 0 && SwingUtilities.isMiddleMouseButton(evt)) {
            close(tab(i));
        }
    }//GEN-LAST:event_tabPressed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    javax.swing.Box.Filler filler;
    javax.swing.JButton netbeansButton;
    javax.swing.JButton saveButton;
    javax.swing.JLabel status;
    javax.swing.JTabbedPane tabs;
    javax.swing.JToolBar toolBar;
    // End of variables declaration//GEN-END:variables
}
