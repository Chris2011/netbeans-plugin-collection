package io.github.chris2011.netbeans.plugins.nbsshfs.browser;

import io.github.chris2011.netbeans.plugins.nbsshfs.fileops.RemoteFileObject;
import io.github.chris2011.netbeans.plugins.nbsshfs.icons.RemoteIcons;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Modal dialog for browsing a remote SFTP filesystem and selecting a folder.
 * Navigation logic is delegated to {@link FolderNavigator}.
 */
public final class RemoteFolderBrowserDialog extends JDialog {

    private final FolderNavigator navigator = new FolderNavigator();

    private final JTextField pathField = new JTextField();
    private final DefaultListModel<RemoteFileObject> listModel = new DefaultListModel<>();
    private final JList<RemoteFileObject> dirList = new JList<>(listModel);
    private final JLabel statusLabel = new JLabel(" ");
    private final JButton openBtn   = new JButton("Open");
    private final JButton upBtn     = new JButton("Up");
    private final JButton cancelBtn = new JButton("Cancel");

    private String selectedPath = null;

    private final List<RemoteFileObject> allEntries = new ArrayList<>();
    private boolean suppressFilter = false;
    private String  lastTabPrefix  = null; // for double-Tab detection (shell style)

    private final FolderNavigator.Callbacks callbacks = new FolderNavigator.Callbacks() {
        @Override public void onLoadStart(String path) {
            setStatus("Loading " + path + " ...");
            openBtn.setEnabled(false);
            upBtn.setEnabled(false);
        }
        @Override public void onLoadDone(String path, List<RemoteFileObject> entries) {
            allEntries.clear();
            allEntries.addAll(entries);
            listModel.clear();
            int dirs = 0, files = 0;
            for (RemoteFileObject e : entries) {
                listModel.addElement(e);
                if (e.isDirectory()) dirs++; else files++;
            }
            suppressFilter = true;
            pathField.setText(path);
            pathField.setCaretPosition(path.length());
            suppressFilter = false;
            setStatus(dirs + " folder" + (dirs != 1 ? "s" : "") + ", " + files + " file" + (files != 1 ? "s" : ""));
            openBtn.setEnabled(true);
            upBtn.setEnabled(!"/".equals(path));
            pathField.requestFocusInWindow();
        }
        @Override public void onLoadError(String message) {
            setStatus("Error: " + message);
            openBtn.setEnabled(true);
            upBtn.setEnabled(!"/".equals(navigator.getCurrentPath()));
        }
    };

    public RemoteFolderBrowserDialog(java.awt.Frame parent, String startPath) {
        super(parent, "Select Remote Folder", true);
        buildUi();
        navigator.navigate(startPath != null && !startPath.isEmpty() ? startPath : "/", callbacks);
    }

    public String getSelectedPath() { return selectedPath; }

    // -------------------------------------------------------------------------

    private void buildUi() {
        setLayout(new BorderLayout(4, 4));
        setPreferredSize(new Dimension(560, 420));

        JPanel topPanel = new JPanel(new BorderLayout(4, 0));
        topPanel.setBorder(BorderFactory.createEmptyBorder(6, 6, 2, 6));
        topPanel.add(new JLabel("Path:"), BorderLayout.WEST);
        topPanel.add(pathField, BorderLayout.CENTER);
        topPanel.add(upBtn, BorderLayout.EAST);
        add(topPanel, BorderLayout.NORTH);

        dirList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        dirList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean isSelected, boolean cellHasFocus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(
                        list, value, index, isSelected, cellHasFocus);
                if (value instanceof RemoteFileObject) {
                    RemoteFileObject e = (RemoteFileObject) value;
                    label.setText(e.isDirectory() ? e.getName() + "/" : e.getName());
                    java.awt.Image img = e.isDirectory()
                            ? RemoteIcons.getFolderImage(false)
                            : RemoteIcons.getFileIconByName(e.getName());
                    if (img != null) label.setIcon(new ImageIcon(img));
                }
                return label;
            }
        });
        JScrollPane scroll = new JScrollPane(dirList);
        scroll.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
        add(scroll, BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel(new BorderLayout(4, 0));
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(2, 6, 6, 6));
        bottomPanel.add(statusLabel, BorderLayout.CENTER);
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        btnPanel.add(openBtn);
        btnPanel.add(cancelBtn);
        bottomPanel.add(btnPanel, BorderLayout.EAST);
        add(bottomPanel, BorderLayout.SOUTH);

        // Prevent Tab from moving focus to the next component
        pathField.setFocusTraversalKeysEnabled(false);

        pathField.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_ENTER:
                        confirm(); e.consume(); break;
                    case KeyEvent.VK_TAB:
                        tabComplete(); e.consume(); break;
                    case KeyEvent.VK_DOWN:
                        moveListSelection(1); e.consume(); break;
                    case KeyEvent.VK_UP:
                        moveListSelection(-1); e.consume(); break;
                    case KeyEvent.VK_BACK_SPACE:
                        String text = pathField.getText();
                        if (text.isEmpty() || text.equals(navigator.getCurrentPath())) {
                            navigator.navigateUp(callbacks); e.consume();
                        }
                        break;
                }
            }

            @Override public void keyTyped(KeyEvent e) {
                char c = e.getKeyChar();
                if (c == '/' || c == '\\') {
                    // Navigate into the folder that's currently typed/selected
                    e.consume();
                    navigateIntoTyped();
                }
            }
        });

        pathField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e)  { if (!suppressFilter) { lastTabPrefix = null; applyFilter(); } }
            @Override public void removeUpdate(DocumentEvent e)  { if (!suppressFilter) { lastTabPrefix = null; applyFilter(); } }
            @Override public void changedUpdate(DocumentEvent e) {}
        });

        dirList.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) navigateIntoSelected();
            }
        });

        dirList.addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER)     { navigateIntoSelected(); e.consume(); }
                else if (e.getKeyCode() == KeyEvent.VK_BACK_SPACE) { navigator.navigateUp(callbacks); e.consume(); }
            }
        });

        upBtn.addActionListener(e -> navigator.navigateUp(callbacks));
        openBtn.addActionListener(e -> confirm());
        cancelBtn.addActionListener(e -> { selectedPath = null; dispose(); });

        getRootPane().setDefaultButton(null);
        pack();
        setLocationRelativeTo(getParent());
    }

    private void applyFilter() {
        String text = pathField.getText();
        int slash = text.lastIndexOf('/');
        String prefix = slash < 0 ? text : text.substring(slash + 1);
        String dir    = slash <= 0 ? "/" : text.substring(0, slash);
        if (!dir.equals(navigator.getCurrentPath()) && slash > 0) return;

        String lower = prefix.toLowerCase();
        listModel.clear();
        int firstMatch = -1;
        for (RemoteFileObject entry : allEntries) {
            if (lower.isEmpty() || entry.getName().toLowerCase().startsWith(lower)) {
                listModel.addElement(entry);
                if (firstMatch < 0) firstMatch = listModel.getSize() - 1;
            }
        }
        if (firstMatch >= 0) {
            dirList.setSelectedIndex(firstMatch);
            dirList.ensureIndexIsVisible(firstMatch);
        }
    }

    private void tabComplete() {
        // Collect current matches from the visible list model
        List<RemoteFileObject> matches = new ArrayList<>();
        for (int i = 0; i < listModel.getSize(); i++) matches.add(listModel.getElementAt(i));
        if (matches.isEmpty()) return;

        // Current typed prefix (the part after the last slash)
        String text   = pathField.getText();
        int    slash  = text.lastIndexOf('/');
        String typed  = slash < 0 ? text : text.substring(slash + 1);

        if (matches.size() == 1) {
            // Unique match — complete it
            lastTabPrefix = null;
            completeSingle(matches.get(0));
            return;
        }

        // Multiple matches — compute longest common prefix of their names
        String lcp = longestCommonPrefix(matches);
        String base = navigator.getCurrentPath().equals("/")
                ? "/" : navigator.getCurrentPath() + "/";

        if (lcp.length() > typed.length()) {
            // We can extend the input further — fill in the common prefix
            lastTabPrefix = null;
            suppressFilter = true;
            pathField.setText(base + lcp);
            pathField.setCaretPosition((base + lcp).length());
            suppressFilter = false;
            applyFilter();  // re-filter with the new prefix
            return;
        }

        // Already at the common prefix — second Tab press: cycle through matches in the list
        if (typed.equals(lastTabPrefix)) {
            // Advance list selection
            int cur  = dirList.getSelectedIndex();
            int next = (cur + 1) % listModel.getSize();
            dirList.setSelectedIndex(next);
            dirList.ensureIndexIsVisible(next);
        } else {
            // First Tab at this prefix — just highlight the first match, don't navigate
            lastTabPrefix = typed;
            dirList.setSelectedIndex(0);
            dirList.ensureIndexIsVisible(0);
        }
    }

    /** Completes a single unambiguous match into the path field. */
    private void completeSingle(RemoteFileObject entry) {
        String base = navigator.getCurrentPath().equals("/")
                ? "/" : navigator.getCurrentPath() + "/";
        if (entry.isDirectory()) {
            navigateIntoWithSlash(entry.getName());
        } else {
            suppressFilter = true;
            String completed = base + entry.getName();
            pathField.setText(completed);
            pathField.setCaretPosition(completed.length());
            suppressFilter = false;
        }
    }

    /** Returns the longest common prefix of the names of the given entries. */
    private static String longestCommonPrefix(List<RemoteFileObject> entries) {
        if (entries.isEmpty()) return "";
        String first = entries.get(0).getName();
        int len = first.length();
        for (RemoteFileObject e : entries) {
            String n = e.getName();
            int i = 0;
            while (i < len && i < n.length()
                    && Character.toLowerCase(first.charAt(i)) == Character.toLowerCase(n.charAt(i))) i++;
            len = i;
        }
        return first.substring(0, len);
    }

    /** Navigates into a directory and appends trailing slash to the path field. */
    private void navigateIntoWithSlash(String name) {
        FolderNavigator.Callbacks withSlash = new FolderNavigator.Callbacks() {
            @Override public void onLoadStart(String p)                              { callbacks.onLoadStart(p); }
            @Override public void onLoadError(String msg)                            { callbacks.onLoadError(msg); }
            @Override public void onLoadDone(String p, List<RemoteFileObject> list)  {
                callbacks.onLoadDone(p, list);
                lastTabPrefix = null;
                suppressFilter = true;
                String ws = p.endsWith("/") ? p : p + "/";
                pathField.setText(ws);
                pathField.setCaretPosition(ws.length());
                suppressFilter = false;
            }
        };
        navigator.navigateInto(name, withSlash);
    }

    /**
     * Called when the user types '/' or '\'.
     * Resolves the folder name currently in the text field (or the selected list item)
     * and navigates into it.
     */
    private void navigateIntoTyped() {
        String text = pathField.getText().trim();
        // Strip any trailing slash the user just typed (we re-add it after load)
        String stripped = text.endsWith("/") || text.endsWith("\\")
                ? text.substring(0, text.length() - 1) : text;
        String current = navigator.getCurrentPath();

        // Determine which folder name to enter
        String folderName = null;
        if (stripped.startsWith(current.equals("/") ? "/" : current + "/")) {
            // The field contains currentPath + "/" + name
            folderName = stripped.substring(
                    current.equals("/") ? 1 : current.length() + 1);
        } else {
            // Fall back to the selected list item
            RemoteFileObject sel = dirList.getSelectedValue();
            if (sel == null && !listModel.isEmpty()) sel = listModel.getElementAt(0);
            if (sel != null && sel.isDirectory()) folderName = sel.getName();
        }

        if (folderName == null || folderName.isEmpty()) return;

        navigateIntoWithSlash(folderName);
    }

    private void navigateIntoSelected() {
        RemoteFileObject sel = dirList.getSelectedValue();
        if (sel != null && sel.isDirectory()) navigator.navigateInto(sel.getName(), callbacks);
    }

    private void moveListSelection(int delta) {
        int idx  = dirList.getSelectedIndex();
        int next = Math.max(0, Math.min(idx + delta, listModel.getSize() - 1));
        if (next >= 0) { dirList.setSelectedIndex(next); dirList.ensureIndexIsVisible(next); }
    }

    private void confirm() {
        String p = navigator.getCurrentPath();
        selectedPath = (p.length() > 1 && p.endsWith("/")) ? p.substring(0, p.length() - 1) : p;
        dispose();
    }

    private void setStatus(String msg) {
        SwingUtilities.invokeLater(() -> statusLabel.setText(msg));
    }
}
