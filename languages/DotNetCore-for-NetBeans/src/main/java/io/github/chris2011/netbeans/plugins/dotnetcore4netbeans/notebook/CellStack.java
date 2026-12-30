package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook;

import java.awt.Dimension;
import java.awt.LayoutManager;
import javax.swing.JComponent;
import javax.swing.JPanel;

/** A panel with something on top of its upper right corner. */
public class CellStack extends JPanel {

    private JComponent corner;

    void setCorner(JComponent corner) {
        this.corner = corner;
        LayoutManager layout = getLayout();
        setLayout(null); // it must not know the corner, which takes no space
        add(corner, 0);
        setLayout(layout);
    }

    @Override
    public void doLayout() {
        super.doLayout();
        if (corner != null) {
            Dimension size = corner.getPreferredSize();
            corner.setBounds(getWidth() - size.width - 2, 2, size.width, size.height);
            corner.validate();
        }
    }

    /** The parts lie on each other. */
    @Override
    public boolean isOptimizedDrawingEnabled() {
        return false;
    }
}
