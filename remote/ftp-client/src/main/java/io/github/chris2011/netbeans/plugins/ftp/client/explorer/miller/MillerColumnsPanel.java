package io.github.chris2011.netbeans.plugins.ftp.client.explorer.miller;

import io.github.chris2011.netbeans.plugins.ftp.client.editor.FtpFileOpener;
import io.github.chris2011.netbeans.plugins.ftp.client.explorer.RemoteFileActions;
import io.github.chris2011.netbeans.plugins.ftp.client.explorer.RemoteTransferHandler;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;

import io.github.chris2011.netbeans.plugins.ftp.client.explorer.BaseViewPanel;
import io.github.chris2011.netbeans.plugins.ftp.client.explorer.FtpExplorerTopComponent;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseWheelEvent;
import java.awt.event.MouseWheelListener;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BoxLayout;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

public class MillerColumnsPanel extends BaseViewPanel implements MillerColumn.ColumnListener {

    private final List<MillerColumn> columns = new ArrayList<>();
    private final MouseWheelListener horizontalScrollListener;
    private final MillerKeyListener keyListener;
    private int currentColumnIndex = 0;
    /** incremented whenever the columns are reset; used to drop stale asynchronous results */
    private int generation = 0;
    /** only the most recent navigation may add a column */
    private int loadToken = 0;

    public MillerColumnsPanel() {
        initComponents();
        keyListener = new MillerKeyListener();
        horizontalScrollListener = this::handleHorizontalScroll;

        // Smooth horizontal scrolling: one block = one column
        scrollPane.getHorizontalScrollBar().setUnitIncrement(50);
        scrollPane.getHorizontalScrollBar().setBlockIncrement(MillerColumnsContainer.COLUMN_WIDTH);
        installHorizontalScrollSupport(columnsContainer);
        installHorizontalScrollSupport(scrollPane);

        // Keyboard navigation
        setFocusable(true);
        addKeyListener(keyListener);
        addMouseWheelListener(horizontalScrollListener);
    }

    @Override
    public void refresh() {
        if (!isConnected()) {
            return;
        }

        clear();
        loadPath("/");
    }

    @Override
    public void clear() {
        generation++;
        columnsContainer.removeAll();
        columns.clear();
        currentColumnIndex = 0;
        revalidate();
        repaint();
    }

    @Override
    public void onDirectorySelected(FtpFile directory, MillerColumn sourceColumn) {
        int columnIndex = columns.indexOf(sourceColumn);
        if (columnIndex < 0) {
            return;
        }

        // Remove all columns to the right of the selected one
        removeColumnsAfter(columnIndex);
        loadPath(directory.getPath());
    }

    @Override
    public void onPopup(MillerColumn sourceColumn, java.awt.event.MouseEvent event) {
        currentColumnIndex = Math.max(0, columns.indexOf(sourceColumn));
        RemoteFileActions.createMenu(parentComponent, sourceColumn.getPath(),
            sourceColumn.getList().getSelectedValuesList())
            .show(event.getComponent(), event.getX(), event.getY());
    }

    @Override
    public void refreshPath(String path) {
        if (!isConnected()) {
            return;
        }
        String normalized = normalize(path);
        for (MillerColumn column : new ArrayList<>(columns)) {
            if (normalize(column.getPath()).equals(normalized)) {
                int gen = generation;
                listAsync(column.getPath(), files -> {
                    if (gen == generation && columns.contains(column)) {
                        column.setFiles(files);
                        // Folder shown in the next column was deleted/moved: close it and everything right of it
                        int index = columns.indexOf(column);
                        if (index + 1 < columns.size()) {
                            String next = normalize(columns.get(index + 1).getPath());
                            boolean stillThere = files.stream().anyMatch(f -> normalize(f.getPath()).equals(next));
                            if (!stillThere) {
                                removeColumnsAfter(index);
                                currentColumnIndex = Math.min(currentColumnIndex, index);
                            }
                        }
                    }
                }, null);
            }
        }
    }

    @Override
    public void reloadAll() {
        if (!isConnected()) {
            return;
        }
        // refreshPath also closes columns whose folder is no longer listed (e.g. now hidden)
        for (MillerColumn column : new ArrayList<>(columns)) {
            refreshPath(column.getPath());
        }
    }

    @Override
    public String getCurrentDirectory() {
        if (columns.isEmpty()) {
            return "/";
        }
        int idx = Math.min(Math.max(currentColumnIndex, 0), columns.size() - 1);
        return columns.get(idx).getPath();
    }

    private static String normalize(String path) {
        if (path == null || path.isEmpty()) {
            return "/";
        }
        return path.length() > 1 && path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
    }

    private void removeColumnsAfter(int columnIndex) {
        for (int i = columns.size() - 1; i > columnIndex; i--) {
            columnsContainer.remove(i);
            columns.remove(i);
        }
        columnsContainer.revalidate();
        columnsContainer.repaint();
    }

    public void openFileInEditor(FtpFile file) {
        FtpFileOpener.openFile(file, parentComponent.getFtpClient());
    }

    private void loadPath(String path) {
        int gen = generation;
        int token = ++loadToken;
        int expectedColumns = columns.size();
        listAsync(path, files -> {
            // Ignore stale results (user navigated elsewhere or disconnected meanwhile)
            if (gen != generation || token != loadToken || columns.size() != expectedColumns) {
                return;
            }
            addColumn(files, path);
        }, null);
    }

    private void addColumn(List<FtpFile> files, String path) {
        MillerColumn column = new MillerColumn(files, path, this, horizontalScrollListener, keyListener);

        columnsContainer.add(column);
        columns.add(column);
        installDragAndDrop(column);
        // The focused column is the target for toolbar actions (upload, refresh)
        column.getList().addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                int idx = columns.indexOf(column);
                if (idx >= 0) {
                    currentColumnIndex = idx;
                }
            }
        });

        // Update current column index to the newly added column
        currentColumnIndex = columns.size() - 1;

        // Set focus on the newly added column
        SwingUtilities.invokeLater(() -> {
            column.requestFocus();
        });

        // Force container size recalculation
        columnsContainer.revalidate();
        columnsContainer.repaint();

        revalidate();
        repaint();

        // Auto-scroll to show the last column completely
        SwingUtilities.invokeLater(() -> {
            scrollToLastColumn();
        });
    }

    /**
     * Drag entries to other columns/windows/the desktop; drop onto a folder entry moves/uploads
     * into that folder, anywhere else in the column into the column's folder.
     */
    private void installDragAndDrop(MillerColumn column) {
        JList<FtpFile> list = column.getList();
        RemoteTransferHandler handler = new RemoteTransferHandler(parentComponent,
            c -> list.getSelectedValuesList(),
            support -> {
                if (support.getComponent() == list
                        && support.getDropLocation() instanceof JList.DropLocation location) {
                    int index = location.getIndex();
                    if (index >= 0 && index < list.getModel().getSize()) {
                        FtpFile target = list.getModel().getElementAt(index);
                        if (target.isDirectory()) {
                            return target.getPath();
                        }
                    }
                }
                return column.getPath();
            });
        list.setDragEnabled(true);
        list.setDropMode(javax.swing.DropMode.ON);
        list.setTransferHandler(handler);
        // Empty area below the entries / empty folders
        column.setTransferHandler(handler);
    }

    private void installHorizontalScrollSupport(Component component) {
        component.addMouseWheelListener(horizontalScrollListener);
    }

    private void handleHorizontalScroll(MouseWheelEvent e) {
        // Always check for vertical scrolling first - if a column can scroll vertically, don't interfere
        if (hasActiveVerticalScroll(e.getComponent())) {
            return; // Let vertical scrolling take priority
        }

        if (!isHorizontalScrollGesture(e)) {
            return;
        }

        if (!canScrollHorizontally()) {
            return;
        }

        int scrollAmount;
        if (e.getScrollType() == MouseWheelEvent.WHEEL_UNIT_SCROLL) {
            double rotation = e.getPreciseWheelRotation();
            if (rotation == 0) {
                rotation = e.getWheelRotation();
            }
            scrollAmount = (int) Math.round(rotation * 50);
            if (scrollAmount == 0) {
                if (rotation == 0) {
                    return;
                }
                scrollAmount = rotation < 0 ? -50 : 50;
            }
        } else {
            scrollAmount = e.getWheelRotation() * scrollPane.getHorizontalScrollBar().getBlockIncrement();
        }

        int currentValue = scrollPane.getHorizontalScrollBar().getValue();
        int maxScroll = scrollPane.getHorizontalScrollBar().getMaximum() - scrollPane.getHorizontalScrollBar().getVisibleAmount();
        int newValue = Math.max(0, Math.min(maxScroll, currentValue + scrollAmount));

        if (newValue == currentValue) {
            return;
        }

        scrollPane.getHorizontalScrollBar().setValue(newValue);
        e.consume(); // Only consume if we actually handled horizontal scrolling
    }

    private boolean isHorizontalScrollGesture(MouseWheelEvent e) {
        if (!canScrollHorizontally()) {
            return false;
        }

        // Only treat as horizontal if explicitly requested with modifier keys
        if (e.isShiftDown() || e.isControlDown()) {
            return true;
        }

        // For trackpad horizontal swipes only - very specific detection
        if (e.getScrollType() == MouseWheelEvent.WHEEL_UNIT_SCROLL
            && e.getUnitsToScroll() == 0
            && e.getScrollAmount() == 0
            && e.getWheelRotation() == 0
            && e.getPreciseWheelRotation() != 0d) {
            return true;
        }

        // Default: treat normal wheel scrolling as vertical first
        return false;
    }

    private boolean canScrollHorizontally() {
        JScrollBar horizontalBar = scrollPane.getHorizontalScrollBar();
        if (horizontalBar == null) {
            return false;
        }

        int minimum = horizontalBar.getMinimum();
        int maximum = horizontalBar.getMaximum();
        int visibleAmount = horizontalBar.getVisibleAmount();

        return maximum - minimum > visibleAmount;
    }

    private boolean hasActiveVerticalScroll(Component source) {
        JScrollPane enclosingScrollPane = findEnclosingScrollPane(source);
        if (enclosingScrollPane == null || enclosingScrollPane == scrollPane) {
            return false;
        }

        JScrollBar verticalBar = enclosingScrollPane.getVerticalScrollBar();
        if (verticalBar != null) {
            int minimum = verticalBar.getMinimum();
            int maximum = verticalBar.getMaximum();
            int visibleAmount = verticalBar.getVisibleAmount();

            if (maximum - minimum > visibleAmount) {
                return true;
            }
        }

        JViewport viewport = enclosingScrollPane.getViewport();
        if (viewport != null) {
            Component view = viewport.getView();
            if (view != null) {
                Dimension extent = viewport.getExtentSize();
                Dimension preferred = view.getPreferredSize();

                if (preferred != null && extent != null && preferred.height > extent.height) {
                    return true;
                }

                if (view.getHeight() > viewport.getHeight()) {
                    return true;
                }
            }
        }

        return false;
    }

    private JScrollPane findEnclosingScrollPane(Component component) {
        if (component instanceof JScrollPane) {
            return (JScrollPane) component;
        }
        return (JScrollPane) SwingUtilities.getAncestorOfClass(JScrollPane.class, component);
    }

    private void scrollToLastColumn() {
        if (!columns.isEmpty()) {
            SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> {
                final int COLUMN_WIDTH = 220;
                int totalWidth = columns.size() * COLUMN_WIDTH;
                int viewportWidth = scrollPane.getViewport().getWidth();

                if (totalWidth > viewportWidth && viewportWidth > 0) {
                    int scrollPosition = Math.max(0, totalWidth - viewportWidth);
                    int maxScroll = scrollPane.getHorizontalScrollBar().getMaximum() - scrollPane.getHorizontalScrollBar().getVisibleAmount();
                    scrollPosition = Math.min(scrollPosition, maxScroll);
                    scrollPane.getHorizontalScrollBar().setValue(scrollPosition);
                } else {
                    scrollPane.getHorizontalScrollBar().setValue(0);
                }

                scrollPane.revalidate();
                scrollPane.repaint();
            }));
        }
    }

    private class MillerKeyListener implements KeyListener {

        @Override
        public void keyPressed(KeyEvent e) {
            if (columns.isEmpty()) {
                return;
            }

            switch (e.getKeyCode()) {
                case KeyEvent.VK_RIGHT:
                    handleRightArrow();
                    break;
                case KeyEvent.VK_LEFT:
                    handleLeftArrow();
                    break;
                case KeyEvent.VK_ENTER:
                    handleEnterKey();
                    break;
                case KeyEvent.VK_DELETE:
                    if (currentColumnIndex >= 0 && currentColumnIndex < columns.size()) {
                        RemoteFileActions.deleteSelection(parentComponent,
                            columns.get(currentColumnIndex).getList().getSelectedValuesList());
                    }
                    break;
            }
        }

        @Override
        public void keyReleased(KeyEvent e) {
            // Not needed
        }

        @Override
        public void keyTyped(KeyEvent e) {
            // Not needed
        }

        private void handleRightArrow() {
            if (currentColumnIndex < columns.size() - 1) {
                // Move focus to next column
                currentColumnIndex++;
                focusColumn(currentColumnIndex);
            } else {
                // Try to expand current selection if it's a directory
                MillerColumn currentColumn = columns.get(currentColumnIndex);
                JList<FtpFile> currentList = currentColumn.getList();
                FtpFile selectedFile = currentList.getSelectedValue();
                if (selectedFile != null && selectedFile.isDirectory()) {
                    onDirectorySelected(selectedFile, currentColumn);
                }
            }
        }

        private void handleEnterKey() {
            if (currentColumnIndex >= 0 && currentColumnIndex < columns.size()) {
                MillerColumn currentColumn = columns.get(currentColumnIndex);
                JList<FtpFile> currentList = currentColumn.getList();
                List<FtpFile> selected = currentList.getSelectedValuesList();
                if (selected.size() == 1 && selected.get(0).isDirectory()) {
                    onDirectorySelected(selected.get(0), currentColumn);
                } else {
                    // Open every selected file (folders in a multi selection are ignored)
                    for (FtpFile file : selected) {
                        if (file.isFile()) {
                            FtpFileOpener.openFile(file, parentComponent.getFtpClient());
                        }
                    }
                }
            }
        }

        private void handleLeftArrow() {
            if (currentColumnIndex > 0) {
                // Remove current column and move focus to previous column
                int columnToRemove = currentColumnIndex;
                columnsContainer.remove(columnToRemove);
                columns.remove(columnToRemove);
                currentColumnIndex--;

                focusColumn(currentColumnIndex);
                revalidate();
                repaint();
            }
        }

        private void focusColumn(int columnIndex) {
            if (columnIndex >= 0 && columnIndex < columns.size()) {
                MillerColumn targetColumn = columns.get(columnIndex);
                targetColumn.requestFocus();
            }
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
        scrollPane = new javax.swing.JScrollPane();
        columnsContainer = new io.github.chris2011.netbeans.plugins.ftp.client.explorer.miller.MillerColumnsContainer();

        setLayout(new java.awt.BorderLayout());

        columnsContainer.setLayout(new javax.swing.BoxLayout(columnsContainer, javax.swing.BoxLayout.X_AXIS));
        scrollPane.setViewportView(columnsContainer);
        add(scrollPane, java.awt.BorderLayout.CENTER);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private io.github.chris2011.netbeans.plugins.ftp.client.explorer.miller.MillerColumnsContainer columnsContainer;
    private javax.swing.JScrollPane scrollPane;
    // End of variables declaration//GEN-END:variables
}
