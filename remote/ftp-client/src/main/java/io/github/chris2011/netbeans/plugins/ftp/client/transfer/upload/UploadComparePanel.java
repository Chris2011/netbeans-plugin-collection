package io.github.chris2011.netbeans.plugins.ftp.client.transfer.upload;

import io.github.chris2011.netbeans.plugins.ftp.client.shared.FtpIcons;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Timer;
import javax.swing.UIManager;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeExpansionListener;
import javax.swing.event.TreeModelListener;
import javax.swing.tree.TreeModel;
import javax.swing.tree.TreePath;
import org.netbeans.swing.outline.DefaultOutlineModel;
import org.netbeans.swing.outline.OutlineModel;
import org.netbeans.swing.outline.RenderDataProvider;
import org.netbeans.swing.outline.RowModel;
import org.openide.util.NbBundle.Messages;

/**
 * Tree table (like Cyberduck's transfer prompt) showing which local files and folders are
 * missing, incomplete or already transferred on the server. Entries are selected with
 * check boxes.
 */
@Messages({
    "HINT_Compare=<html>Some of these files already exist on the server. Missing and incomplete files are preselected.<br>Folders are compared when you expand them, otherwise in the background.</html>",
    "BTN_SelectMissing=Select missing",
    "BTN_SelectAll=Select all",
    "BTN_SelectNone=Select none",
    "LBL_Resume=Resume incomplete files instead of transferring them again",
    "HINT_ResumeUnsupported=Not supported by the protocol - incomplete files are transferred again",
    "COL_Name=Name"
})
final class UploadComparePanel extends JPanel {

    private static final Color COLOR_MISSING = new Color(0xC6, 0x28, 0x28);
    private static final Color COLOR_INCOMPLETE = new Color(0xE6, 0x7E, 0x00);
    private static final Color COLOR_COMPLETE = new Color(0x38, 0x8E, 0x3C);

    private final UploadItem root;
    private final UploadComparator comparator;
    private final Timer refreshTimer;
    private volatile boolean dirty = true;

    UploadComparePanel(UploadItem root, UploadComparator comparator, boolean resumeSupported) {
        this.root = root;
        this.comparator = comparator;
        initComponents();

        OutlineModel model = DefaultOutlineModel.createOutlineModel(
            new ItemTreeModel(root), new ItemRowModel(), true, Bundle.COL_Name());
        outline.setRootVisible(false);
        outline.setModel(model);
        outline.setRenderDataProvider(new ItemRenderer());
        outline.setRowHeight(Math.max(outline.getRowHeight(), 20));
        outline.getColumnModel().getColumn(0).setPreferredWidth(320);
        outline.getColumnModel().getColumn(1).setPreferredWidth(70);
        outline.getColumnModel().getColumn(1).setMaxWidth(90);
        outline.getColumnModel().getColumn(2).setPreferredWidth(220);
        model.getTreePathSupport().addTreeExpansionListener(new TreeExpansionListener() {
            @Override
            public void treeExpanded(TreeExpansionEvent event) {
                Object last = event.getPath().getLastPathComponent();
                if (last instanceof UploadItem item) {
                    comparator.prioritize(item);
                }
            }

            @Override
            public void treeCollapsed(TreeExpansionEvent event) {
            }
        });

        chkResume.setSelected(resumeSupported);
        chkResume.setEnabled(resumeSupported);
        if (!resumeSupported) {
            chkResume.setToolTipText(Bundle.HINT_ResumeUnsupported());
        }
        wireEvents();

        // Expand top level folders right away (triggers their comparison first)
        for (UploadItem kid : root.children()) {
            if (kid.directory) {
                outline.expandPath(new TreePath(new Object[]{root, kid}));
            }
        }

        refreshTimer = new Timer(300, e -> {
            if (dirty) {
                dirty = false;
                outline.repaint();
                updateSummary();
            }
        });
        refreshTimer.start();
    }

    private void wireEvents() {
        btnSelectMissing.addActionListener(e -> {
            for (UploadItem kid : root.children()) {
                kid.setSelectedByUser(kid.defaultSelected());
            }
            changed();
        });
        btnSelectAll.addActionListener(e -> {
            setAll(root, true);
            changed();
        });
        btnSelectNone.addActionListener(e -> {
            for (UploadItem kid : root.children()) {
                kid.setSelectedByUser(false);
            }
            changed();
        });
    }

    /** Called (from any thread) when item states changed. */
    void changed() {
        dirty = true;
    }

    boolean isResume() {
        return chkResume.isSelected() && chkResume.isEnabled();
    }

    void dispose() {
        refreshTimer.stop();
    }

    private static void setAll(UploadItem item, boolean value) {
        for (UploadItem kid : item.children()) {
            kid.userSet = true;
            kid.selected = value;
            if (kid.directory && kid.childrenLoaded()) {
                setAll(kid, value);
            }
        }
    }

    private void updateSummary() {
        int[] counts = new int[UploadItem.Status.values().length];
        int[] selected = new int[1];
        count(root, counts, selected);
        StringBuilder sb = new StringBuilder("<html>");
        sb.append("<font color='#C62828'>Missing: ").append(counts[UploadItem.Status.MISSING.ordinal()]).append("</font>")
            .append(" &nbsp;·&nbsp; <font color='#E67E00'>Incomplete: ")
            .append(counts[UploadItem.Status.INCOMPLETE.ordinal()]).append("</font>")
            .append(" &nbsp;·&nbsp; <font color='#388E3C'>Transferred: ")
            .append(counts[UploadItem.Status.COMPLETE.ordinal()]).append("</font>");
        if (counts[UploadItem.Status.DIFFERENT.ordinal()] > 0) {
            sb.append(" &nbsp;·&nbsp; Different: ").append(counts[UploadItem.Status.DIFFERENT.ordinal()]);
        }
        if (counts[UploadItem.Status.FAILED.ordinal()] > 0) {
            sb.append(" &nbsp;·&nbsp; Errors: ").append(counts[UploadItem.Status.FAILED.ordinal()]);
        }
        sb.append(" &nbsp;·&nbsp; <b>Selected: ").append(selected[0]).append("</b>");
        int pending = comparator.pendingCount();
        if (pending > 0) {
            sb.append(" &nbsp;·&nbsp; <i>comparing … (").append(pending).append(" folder(s) left)</i>");
        }
        sb.append("<br><small>Counts the entries loaded so far; a missing folder counts as one entry.</small></html>");
        lblSummary.setText(sb.toString());
    }

    /** Counts loaded entries; a missing folder counts as one entry. */
    private static void count(UploadItem item, int[] counts, int[] selected) {
        for (UploadItem kid : item.children()) {
            boolean descend = kid.directory && kid.remoteExists && kid.childrenLoaded();
            if (!descend) {
                counts[kid.status.ordinal()]++;
                if (kid.selected && item.selected) {
                    selected[0]++;
                }
            } else if (kid.selected) {
                count(kid, counts, selected);
            } else {
                count(kid, counts, new int[1]);
            }
        }
    }

    // ------------------------------------------------------------------ models

    private static final class ItemTreeModel implements TreeModel {

        private final UploadItem root;
        private final List<TreeModelListener> listeners = new ArrayList<>();

        ItemTreeModel(UploadItem root) {
            this.root = root;
        }

        @Override
        public Object getRoot() {
            return root;
        }

        @Override
        public Object getChild(Object parent, int index) {
            return ((UploadItem) parent).children().get(index);
        }

        @Override
        public int getChildCount(Object parent) {
            return ((UploadItem) parent).children().size();
        }

        @Override
        public boolean isLeaf(Object node) {
            return !((UploadItem) node).directory;
        }

        @Override
        public void valueForPathChanged(TreePath path, Object newValue) {
        }

        @Override
        public int getIndexOfChild(Object parent, Object child) {
            return ((UploadItem) parent).children().indexOf(child);
        }

        @Override
        public void addTreeModelListener(TreeModelListener l) {
            listeners.add(l);
        }

        @Override
        public void removeTreeModelListener(TreeModelListener l) {
            listeners.remove(l);
        }
    }

    private final class ItemRowModel implements RowModel {

        @Override
        public int getColumnCount() {
            return 4;
        }

        @Override
        public Object getValueFor(Object node, int column) {
            UploadItem item = (UploadItem) node;
            return switch (column) {
                case 0 -> item.selected;
                case 1 -> item.statusText();
                case 2 -> item.directory ? "" : formatSize(item.localSize());
                case 3 -> item.directory || item.remoteSize < 0 ? "" : formatSize(item.remoteSize);
                default -> "";
            };
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == 0 ? Boolean.class : String.class;
        }

        @Override
        public boolean isCellEditable(Object node, int column) {
            return column == 0;
        }

        @Override
        public void setValueFor(Object node, int column, Object value) {
            if (column == 0 && value instanceof Boolean b) {
                ((UploadItem) node).setSelectedByUser(b);
                changed();
            }
        }

        @Override
        public String getColumnName(int column) {
            return switch (column) {
                case 0 -> "Upload";
                case 1 -> "Status";
                case 2 -> "Local";
                case 3 -> "Server";
                default -> "";
            };
        }
    }

    private static final class ItemRenderer implements RenderDataProvider {

        @Override
        public String getDisplayName(Object o) {
            return ((UploadItem) o).name;
        }

        @Override
        public boolean isHtmlDisplayName(Object o) {
            return false;
        }

        @Override
        public Color getBackground(Object o) {
            return null;
        }

        @Override
        public Color getForeground(Object o) {
            UploadItem item = (UploadItem) o;
            return switch (item.status) {
                case MISSING, FAILED -> COLOR_MISSING;
                case INCOMPLETE, DIFFERENT -> COLOR_INCOMPLETE;
                case COMPLETE -> COLOR_COMPLETE;
                default -> UIManager.getColor("Label.disabledForeground");
            };
        }

        @Override
        public String getTooltipText(Object o) {
            UploadItem item = (UploadItem) o;
            return item.remotePath + " – " + item.statusText();
        }

        @Override
        public Icon getIcon(Object o) {
            UploadItem item = (UploadItem) o;
            return item.directory ? FtpIcons.getFolderIcon() : FtpIcons.getFileIconByExtension(item.name);
        }
    }

    static String formatSize(long size) {
        if (size < 1024) {
            return size + " B";
        }
        if (size < 1024 * 1024) {
            return String.format("%.1f KB", size / 1024.0);
        }
        if (size < 1024L * 1024 * 1024) {
            return String.format("%.1f MB", size / (1024.0 * 1024.0));
        }
        return String.format("%.1f GB", size / (1024.0 * 1024.0 * 1024.0));
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        lblHint = new javax.swing.JLabel();
        scrOutline = new javax.swing.JScrollPane();
        outline = new org.netbeans.swing.outline.Outline();
        pnlSouth = new javax.swing.JPanel();
        pnlButtons = new javax.swing.JPanel();
        btnSelectMissing = new javax.swing.JButton();
        btnSelectAll = new javax.swing.JButton();
        btnSelectNone = new javax.swing.JButton();
        pnlOptions = new javax.swing.JPanel();
        chkResume = new javax.swing.JCheckBox();
        lblSummary = new javax.swing.JLabel();

        setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 8, 8, 8));
        setLayout(new java.awt.BorderLayout(0, 8));

        lblHint.setText(Bundle.HINT_Compare());
        add(lblHint, java.awt.BorderLayout.NORTH);

        scrOutline.setPreferredSize(new java.awt.Dimension(820, 420));
        scrOutline.setViewportView(outline);
        add(scrOutline, java.awt.BorderLayout.CENTER);

        pnlSouth.setLayout(new java.awt.BorderLayout());

        pnlButtons.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0));

        btnSelectMissing.setText(Bundle.BTN_SelectMissing());
        pnlButtons.add(btnSelectMissing);

        btnSelectAll.setText(Bundle.BTN_SelectAll());
        pnlButtons.add(btnSelectAll);

        btnSelectNone.setText(Bundle.BTN_SelectNone());
        pnlButtons.add(btnSelectNone);
        pnlSouth.add(pnlButtons, java.awt.BorderLayout.WEST);

        pnlOptions.setLayout(new java.awt.BorderLayout());

        chkResume.setText(Bundle.LBL_Resume());
        pnlOptions.add(chkResume, java.awt.BorderLayout.NORTH);

        lblSummary.setText(" ");
        pnlOptions.add(lblSummary, java.awt.BorderLayout.SOUTH);
        pnlSouth.add(pnlOptions, java.awt.BorderLayout.SOUTH);
        add(pnlSouth, java.awt.BorderLayout.SOUTH);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnSelectAll;
    private javax.swing.JButton btnSelectMissing;
    private javax.swing.JButton btnSelectNone;
    private javax.swing.JCheckBox chkResume;
    private javax.swing.JLabel lblHint;
    private javax.swing.JLabel lblSummary;
    private org.netbeans.swing.outline.Outline outline;
    private javax.swing.JPanel pnlButtons;
    private javax.swing.JPanel pnlOptions;
    private javax.swing.JPanel pnlSouth;
    private javax.swing.JScrollPane scrOutline;
    // End of variables declaration//GEN-END:variables
}
