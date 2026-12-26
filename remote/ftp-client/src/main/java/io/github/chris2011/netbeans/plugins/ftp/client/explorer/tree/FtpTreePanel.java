package io.github.chris2011.netbeans.plugins.ftp.client.explorer.tree;

import io.github.chris2011.netbeans.plugins.ftp.client.explorer.RemoteFileActions;
import io.github.chris2011.netbeans.plugins.ftp.client.explorer.RemoteTransferHandler;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.FtpIcons;

import io.github.chris2011.netbeans.plugins.ftp.client.editor.FtpFileOpener;
import io.github.chris2011.netbeans.plugins.ftp.client.explorer.BaseViewPanel;
import io.github.chris2011.netbeans.plugins.ftp.client.explorer.FtpExplorerTopComponent;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTree;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;

/**
 * Folder tree on the left, contents of the selected folder on the right.
 * All listings are loaded in the background.
 */
public class FtpTreePanel extends BaseViewPanel {

    private static final String LOADING = "Loading …";
    private static final Comparator<FtpFile> ORDER = Comparator
        .comparing((FtpFile f) -> !f.isDirectory())
        .thenComparing(FtpFile::getName, String.CASE_INSENSITIVE_ORDER);

    private final DefaultTreeModel treeModel;
    private final FtpFileTableModel tableModel;
    private final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");
    /** directory currently shown in the table */
    private String tablePath = "/";
    private int generation = 0;

    public FtpTreePanel() {
        initComponents();

        treeModel = new DefaultTreeModel(new DefaultMutableTreeNode("Disconnected"));
        tree.setModel(treeModel);
        tree.setRootVisible(true);
        tree.setCellRenderer(new FtpTreeCellRenderer());

        tableModel = new FtpFileTableModel();
        table.setModel(tableModel);
        table.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        table.setDefaultRenderer(Object.class, new FtpFileTableCellRenderer());
        setupColumnAlignment();

        wireEvents();
        installEnterKey();
        installDeleteKey();
        clear();
    }

    @Override
    protected void onAttach() {
        installDragAndDrop();
    }

    private void wireEvents() {
        tree.addTreeSelectionListener(e -> onTreeSelectionChanged());
        tree.addTreeWillExpandListener(new TreeWillExpandListener() {
            @Override
            public void treeWillExpand(TreeExpansionEvent event) {
                DefaultMutableTreeNode node = (DefaultMutableTreeNode) event.getPath().getLastPathComponent();
                loadChildrenIfNeeded(node, true);
            }

            @Override
            public void treeWillCollapse(TreeExpansionEvent event) {
            }
        });
        tree.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                maybeTreePopup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                maybeTreePopup(e);
            }
        });

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e)) {
                    FtpFile file = tableModel.getFileAt(table.rowAtPoint(e.getPoint()));
                    if (file == null) {
                        return;
                    }
                    if (file.isFile()) {
                        FtpFileOpener.openFile(file, parentComponent.getFtpClient());
                    } else {
                        selectDirectoryInTree(file);
                    }
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                maybeTablePopup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                maybeTablePopup(e);
            }
        });
    }

    @Override
    public void refresh() {
        if (!isConnected()) {
            return;
        }
        generation++;
        FtpFile rootFile = FtpFile.createRoot(parentComponent.getConnection().getDisplayName());
        DefaultMutableTreeNode rootNode = new DefaultMutableTreeNode(new FtpTreeNodeData(rootFile, "/"));
        rootNode.add(new DefaultMutableTreeNode(LOADING));
        treeModel.setRoot(rootNode);
        loadChildrenIfNeeded(rootNode, true);
        tree.expandRow(0);
        tree.setSelectionRow(0);
    }

    @Override
    public void clear() {
        generation++;
        treeModel.setRoot(new DefaultMutableTreeNode("Disconnected"));
        tableModel.setFiles(new ArrayList<>());
        tablePath = "/";
    }

    @Override
    public void refreshPath(String path) {
        if (!isConnected()) {
            return;
        }
        String normalized = normalize(path);
        DefaultMutableTreeNode node = findNode(normalized);
        if (node != null) {
            boolean expanded = tree.isExpanded(new TreePath(node.getPath()));
            node.removeAllChildren();
            node.add(new DefaultMutableTreeNode(LOADING));
            treeModel.nodeStructureChanged(node);
            loadChildrenIfNeeded(node, expanded);
        }
        if (normalize(tablePath).equals(normalized)) {
            loadDirectoryInTable(tablePath);
        }
    }

    @Override
    public void reloadAll() {
        if (!isConnected()) {
            return;
        }
        String shown = tablePath;
        refreshPath("/");
        if (!"/".equals(normalize(shown))) {
            loadDirectoryInTable(shown);
        }
    }

    @Override
    public String getCurrentDirectory() {
        return tablePath;
    }

    /**
     * Replaces the "Loading …" placeholder of a folder node with its sub folders.
     */
    private void loadChildrenIfNeeded(DefaultMutableTreeNode node, boolean expandAfter) {
        if (!(node.getUserObject() instanceof FtpTreeNodeData data)) {
            return;
        }
        if (node.getChildCount() != 1 || !LOADING.equals(node.getFirstChild().toString())) {
            return;
        }
        if (expandAfter) {
            data.expandAfterLoad = true;
        }
        if (data.loading) {
            return;
        }
        data.loading = true;
        int gen = generation;
        listAsync(data.getPath(), files -> {
            data.loading = false;
            if (gen != generation) {
                return;
            }
            node.removeAllChildren();
            List<FtpFile> sorted = new ArrayList<>(files);
            sorted.sort(ORDER);
            for (FtpFile file : sorted) {
                if (file.isDirectory()) {
                    DefaultMutableTreeNode child = new DefaultMutableTreeNode(new FtpTreeNodeData(file, file.getPath()));
                    child.add(new DefaultMutableTreeNode(LOADING));
                    node.add(child);
                }
            }
            treeModel.nodeStructureChanged(node);
            if (data.expandAfterLoad) {
                data.expandAfterLoad = false;
                tree.expandPath(new TreePath(node.getPath()));
            }
        }, () -> {
            data.loading = false;
            if (gen == generation) {
                node.removeAllChildren();
                treeModel.nodeStructureChanged(node);
            }
        });
    }

    private void onTreeSelectionChanged() {
        TreePath selectionPath = tree.getSelectionPath();
        if (selectionPath == null) {
            return;
        }
        DefaultMutableTreeNode node = (DefaultMutableTreeNode) selectionPath.getLastPathComponent();
        if (node.getUserObject() instanceof FtpTreeNodeData nodeData) {
            loadDirectoryInTable(nodeData.getPath());
            loadChildrenIfNeeded(node, false);
        }
    }

    private void loadDirectoryInTable(String path) {
        tablePath = path;
        int gen = generation;
        listAsync(path, files -> {
            if (gen == generation && path.equals(tablePath)) {
                List<FtpFile> sorted = new ArrayList<>(files);
                sorted.sort(ORDER);
                tableModel.setFiles(sorted);
            }
        }, () -> {
            if (gen == generation && path.equals(tablePath)) {
                tableModel.setFiles(new ArrayList<>());
            }
        });
    }

    private void selectDirectoryInTree(FtpFile dir) {
        DefaultMutableTreeNode parent = findNode(normalize(tablePath));
        if (parent != null) {
            for (int i = 0; i < parent.getChildCount(); i++) {
                DefaultMutableTreeNode child = (DefaultMutableTreeNode) parent.getChildAt(i);
                if (child.getUserObject() instanceof FtpTreeNodeData d && d.getPath().equals(dir.getPath())) {
                    TreePath path = new TreePath(child.getPath());
                    tree.setSelectionPath(path);
                    tree.scrollPathToVisible(path);
                    return;
                }
            }
        }
        // Not (yet) in the tree - show it in the table anyway
        loadDirectoryInTable(dir.getPath());
    }

    private void maybeTreePopup(MouseEvent e) {
        if (!e.isPopupTrigger()) {
            return;
        }
        TreePath path = tree.getPathForLocation(e.getX(), e.getY());
        if (path == null) {
            return;
        }
        tree.setSelectionPath(path);
        DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
        if (node.getUserObject() instanceof FtpTreeNodeData data) {
            String parentDir = data.getFile().isRoot() ? "/" : data.getFile().getParentPath();
            List<FtpFile> selection = new ArrayList<>();
            if (!data.getFile().isRoot()) {
                selection.add(data.getFile());
            }
            RemoteFileActions.createMenu(parentComponent, parentDir == null ? "/" : parentDir, selection)
                .show(e.getComponent(), e.getX(), e.getY());
        }
    }

    /**
     * Folders in the tree and entries in the table can be dragged; dropping onto a folder
     * (tree node or folder row) moves/uploads into it, elsewhere in the table into the shown folder.
     */
    private void installDragAndDrop() {
        RemoteTransferHandler treeHandler = new RemoteTransferHandler(parentComponent,
            c -> {
                List<FtpFile> files = new ArrayList<>();
                TreePath[] paths = tree.getSelectionPaths();
                if (paths != null) {
                    for (TreePath path : paths) {
                        Object node = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
                        if (node instanceof FtpTreeNodeData data && !data.getFile().isRoot()) {
                            files.add(data.getFile());
                        }
                    }
                }
                return files;
            },
            support -> {
                if (support.getDropLocation() instanceof JTree.DropLocation location && location.getPath() != null) {
                    Object node = ((DefaultMutableTreeNode) location.getPath().getLastPathComponent()).getUserObject();
                    if (node instanceof FtpTreeNodeData data) {
                        return data.getPath();
                    }
                }
                return null;
            });
        tree.setDragEnabled(true);
        tree.setDropMode(javax.swing.DropMode.ON);
        tree.setTransferHandler(treeHandler);

        RemoteTransferHandler tableHandler = new RemoteTransferHandler(parentComponent,
            c -> selectedTableFiles(),
            support -> {
                if (support.getDropLocation() instanceof JTable.DropLocation location) {
                    FtpFile target = location.getRow() >= 0
                        ? tableModel.getFileAt(table.convertRowIndexToModel(location.getRow())) : null;
                    if (target != null && target.isDirectory()) {
                        return target.getPath();
                    }
                }
                return tablePath;
            });
        table.setDragEnabled(true);
        table.setDropMode(javax.swing.DropMode.ON);
        table.setTransferHandler(tableHandler);
    }

    /** Enter opens all selected files; a single selected folder is opened in the tree. */
    private void installEnterKey() {
        table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
            .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "openSelection");
        table.getActionMap().put("openSelection", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                List<FtpFile> selected = selectedTableFiles();
                if (selected.size() == 1 && selected.get(0).isDirectory()) {
                    selectDirectoryInTree(selected.get(0));
                    return;
                }
                for (FtpFile file : selected) {
                    if (file.isFile()) {
                        FtpFileOpener.openFile(file, parentComponent.getFtpClient());
                    }
                }
            }
        });
    }

    private void installDeleteKey() {
        KeyStroke del = KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0);
        table.getInputMap(JComponent.WHEN_FOCUSED).put(del, "deleteSelection");
        table.getActionMap().put("deleteSelection", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                RemoteFileActions.deleteSelection(parentComponent, selectedTableFiles());
            }
        });
        tree.getInputMap(JComponent.WHEN_FOCUSED).put(del, "deleteSelection");
        tree.getActionMap().put("deleteSelection", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                List<FtpFile> files = new ArrayList<>();
                TreePath[] paths = tree.getSelectionPaths();
                if (paths != null) {
                    for (TreePath path : paths) {
                        Object node = ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
                        if (node instanceof FtpTreeNodeData data && !data.getFile().isRoot()) {
                            files.add(data.getFile());
                        }
                    }
                }
                RemoteFileActions.deleteSelection(parentComponent, files);
            }
        });
    }

    private List<FtpFile> selectedTableFiles() {
        List<FtpFile> selection = new ArrayList<>();
        for (int r : table.getSelectedRows()) {
            FtpFile f = tableModel.getFileAt(table.convertRowIndexToModel(r));
            if (f != null) {
                selection.add(f);
            }
        }
        return selection;
    }

    private void maybeTablePopup(MouseEvent e) {
        if (!e.isPopupTrigger()) {
            return;
        }
        int row = table.rowAtPoint(e.getPoint());
        if (row >= 0) {
            if (!table.isRowSelected(row)) {
                table.setRowSelectionInterval(row, row);
            }
        } else {
            table.clearSelection();
        }
        List<FtpFile> selection = new ArrayList<>();
        for (int r : table.getSelectedRows()) {
            FtpFile f = tableModel.getFileAt(table.convertRowIndexToModel(r));
            if (f != null) {
                selection.add(f);
            }
        }
        RemoteFileActions.createMenu(parentComponent, tablePath, selection)
            .show(e.getComponent(), e.getX(), e.getY());
    }

    private DefaultMutableTreeNode findNode(String path) {
        Object root = treeModel.getRoot();
        if (!(root instanceof DefaultMutableTreeNode rootNode)) {
            return null;
        }
        java.util.Enumeration<?> e = rootNode.breadthFirstEnumeration();
        while (e.hasMoreElements()) {
            DefaultMutableTreeNode n = (DefaultMutableTreeNode) e.nextElement();
            if (n.getUserObject() instanceof FtpTreeNodeData d && normalize(d.getPath()).equals(path)) {
                return n;
            }
        }
        return null;
    }

    private static String normalize(String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        return path.length() > 1 && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
    }

    private void setupColumnAlignment() {
        // Right-align all columns except the first one (Name)
        DefaultTableCellRenderer rightRenderer = new DefaultTableCellRenderer();
        rightRenderer.setHorizontalAlignment(SwingConstants.RIGHT);
        for (int i = 1; i < 5; i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(rightRenderer);
        }
    }

    private class FtpFileTableModel extends AbstractTableModel {
        private final String[] columnNames = {"Name", "Size", "Modified", "Permissions", "Owner"};
        private List<FtpFile> files = new ArrayList<>();

        public void setFiles(List<FtpFile> files) {
            this.files = new ArrayList<>(files);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return files.size();
        }

        @Override
        public int getColumnCount() {
            return columnNames.length;
        }

        @Override
        public String getColumnName(int column) {
            return columnNames[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            if (rowIndex >= files.size()) {
                return "";
            }
            FtpFile file = files.get(rowIndex);
            return switch (columnIndex) {
                case 0 -> file.getName();
                case 1 -> file.isDirectory() ? "" : file.getFormattedSize();
                case 2 -> file.isRoot() ? "" : DATE_FORMATTER.format(file.getLastModified());
                case 3 -> file.isRoot() ? "" : file.getPermissionsWithOctal();
                case 4 -> file.isRoot() ? "" : file.getOwnerDisplay();
                default -> "";
            };
        }

        public FtpFile getFileAt(int rowIndex) {
            if (rowIndex >= 0 && rowIndex < files.size()) {
                return files.get(rowIndex);
            }
            return null;
        }
    }

    private class FtpFileTableCellRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (column == 0) {
                FtpFile file = tableModel.getFileAt(table.convertRowIndexToModel(row));
                if (file != null) {
                    setIcon(file.isDirectory() ? FtpIcons.getFolderIcon() : FtpIcons.getFileIconByExtension(file.getName()));
                }
            } else {
                setIcon(null);
            }
            return this;
        }
    }

    /** Helper class to store FtpFile data in tree nodes */
    private static class FtpTreeNodeData {
        private final FtpFile file;
        private final String path;
        volatile boolean loading;
        volatile boolean expandAfterLoad;

        FtpTreeNodeData(FtpFile file, String path) {
            this.file = file;
            this.path = path;
        }

        FtpFile getFile() {
            return file;
        }

        String getPath() {
            return path;
        }

        @Override
        public String toString() {
            return file.getName();
        }
    }

    /** Custom tree cell renderer with icons */
    private class FtpTreeCellRenderer extends DefaultTreeCellRenderer {
        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object value, boolean sel, boolean expanded, boolean leaf, int row, boolean hasFocus) {
            super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);
            if (value instanceof DefaultMutableTreeNode node) {
                Object userObject = node.getUserObject();
                if (userObject instanceof FtpTreeNodeData nodeData && !nodeData.getFile().isRoot()) {
                    setIcon(FtpIcons.getFolderIcon());
                } else if (LOADING.equals(String.valueOf(userObject))) {
                    setIcon(null);
                } else {
                    setIcon(FtpIcons.getConnectionIcon(isConnected()));
                }
            }
            return this;
        }
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        splitPane = new javax.swing.JSplitPane();
        scrTree = new javax.swing.JScrollPane();
        tree = new javax.swing.JTree();
        scrTable = new javax.swing.JScrollPane();
        table = new javax.swing.JTable();

        setLayout(new java.awt.BorderLayout());

        splitPane.setDividerLocation(250);
        splitPane.setResizeWeight(0.3);

        scrTree.setViewportView(tree);
        splitPane.setLeftComponent(scrTree);

        table.setFillsViewportHeight(true);
        table.setRowHeight(22);
        scrTable.setViewportView(table);
        splitPane.setRightComponent(scrTable);
        add(splitPane, java.awt.BorderLayout.CENTER);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JScrollPane scrTable;
    private javax.swing.JScrollPane scrTree;
    private javax.swing.JSplitPane splitPane;
    private javax.swing.JTable table;
    private javax.swing.JTree tree;
    // End of variables declaration//GEN-END:variables
}
