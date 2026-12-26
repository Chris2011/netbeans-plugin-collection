package io.github.chris2011.netbeans.plugins.ftp.client.explorer.miller;

import java.awt.Dimension;
import javax.swing.JPanel;

/**
 * Horizontal strip holding the Miller columns. Its width grows with the number of columns so
 * the surrounding scroll pane can scroll horizontally; the height follows the viewport.
 */
public class MillerColumnsContainer extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Width of one column in pixels. */
    public static final int COLUMN_WIDTH = 220;

    @Override
    public Dimension getPreferredSize() {
        int height = getParent() != null ? getParent().getHeight() : 400;
        return new Dimension(getComponentCount() * COLUMN_WIDTH, height);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }
}
