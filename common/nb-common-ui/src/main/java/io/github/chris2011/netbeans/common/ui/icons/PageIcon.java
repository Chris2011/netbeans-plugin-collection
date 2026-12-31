package io.github.chris2011.netbeans.common.ui.icons;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import javax.swing.Icon;

/** An empty white page, for files without an icon of their own. Drawn, so it is sharp on every screen. */
public final class PageIcon implements Icon {

    public static final Icon INSTANCE = new PageIcon();

    private PageIcon() {
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.translate(x, y);
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Path2D page = path(3.5, 1.5, 9.5, 1.5, 12.5, 4.5, 12.5, 14.5, 3.5, 14.5, 3.5, 1.5);
            g2.setColor(Color.WHITE);
            g2.fill(page);
            g2.setColor(new Color(0x8C8C8C)); // seen on light and on dark
            g2.draw(page);
            g2.draw(path(9.5, 1.5, 9.5, 4.5, 12.5, 4.5)); // the folded corner
        } finally {
            g2.dispose();
        }
    }

    private static Path2D path(double... xy) {
        Path2D path = new Path2D.Double();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            path.lineTo(xy[i], xy[i + 1]);
        }
        return path;
    }

    @Override
    public int getIconWidth() {
        return 16;
    }

    @Override
    public int getIconHeight() {
        return 16;
    }
}
