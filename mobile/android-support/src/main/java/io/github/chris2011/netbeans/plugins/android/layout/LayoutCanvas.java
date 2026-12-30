package io.github.chris2011.netbeans.plugins.android.layout;

import io.github.chris2011.netbeans.plugins.android.preview.Preview;
import io.github.chris2011.netbeans.plugins.android.preview.Preview.View;
import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.function.IntConsumer;
import javax.swing.JComponent;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Shows the drawn layout and the selected view; in code because it paints itself. */
public final class LayoutCanvas extends JComponent {

    private static final int MARGIN = 8;

    private transient BufferedImage image;
    private transient BufferedImage scaled;
    private transient List<View> views = List.of();
    private transient IntConsumer clicked = element -> { };
    private Zoom zoom = Zoom.FIT;
    private int selected = -1;

    public LayoutCanvas() {
        setFocusable(true);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                requestFocusInWindow();
                int element = elementAt(event.getPoint());
                if (element >= 0 && SwingUtilities.isLeftMouseButton(event)) {
                    clicked.accept(element);
                }
            }
        });
    }

    /** @param listener is told the number of the element */
    void onClick(IntConsumer listener) {
        clicked = listener;
    }

    /** A layout with a mistake in it keeps the last picture. */
    void show(Preview preview) {
        if (preview.image() != null) {
            image = preview.image();
            views = preview.views();
            scaled = null;
            revalidate();
            repaint();
        }
    }

    void setZoom(Zoom zoom) {
        this.zoom = zoom;
        revalidate();
        repaint();
    }

    void select(int element) {
        if (selected != element) {
            selected = element;
            views.stream().filter(view -> view.element() == element).findFirst().ifPresent(view -> scrollRectToVisible(toScreen(view.bounds())));
            repaint();
        }
    }

    /** The innermost view at this place, -1 without one. */
    int elementAt(Point point) {
        double scale = scale();
        Point origin = origin();
        int x = (int) ((point.x - origin.x) / scale);
        int y = (int) ((point.y - origin.y) / scale);
        int found = -1;
        for (View view : views) {
            if (view.element() >= 0 && view.bounds().contains(x, y)) {
                found = view.element();
            }
        }
        return found;
    }

    @Override
    public Dimension getPreferredSize() {
        if (image == null || zoom == Zoom.FIT) {
            return new Dimension(); // the scroll pane then gives it the visible size
        }
        return new Dimension((int) (image.getWidth() * scale()) + 2 * MARGIN, (int) (image.getHeight() * scale()) + 2 * MARGIN);
    }

    private double scale() {
        if (image == null) {
            return 1;
        }
        if (zoom != Zoom.FIT) {
            return zoom.percent / 100.0;
        }
        Dimension size = getParent() instanceof JViewport viewport ? viewport.getExtentSize() : getSize();
        double fit = Math.min((size.width - 2.0 * MARGIN) / image.getWidth(), (size.height - 2.0 * MARGIN) / image.getHeight());
        return Math.max(0.02, Math.min(1, fit));
    }

    private Point origin() {
        if (image == null) {
            return new Point();
        }
        return new Point(Math.max(MARGIN, (int) (getWidth() - image.getWidth() * scale()) / 2),
                Math.max(MARGIN, (int) (getHeight() - image.getHeight() * scale()) / 2));
    }

    private Rectangle toScreen(Rectangle bounds) {
        double scale = scale();
        Point origin = origin();
        return new Rectangle(origin.x + (int) (bounds.x * scale), origin.y + (int) (bounds.y * scale),
                (int) Math.ceil(bounds.width * scale), (int) Math.ceil(bounds.height * scale));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (image == null) {
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            Rectangle place = toScreen(new Rectangle(image.getWidth(), image.getHeight()));
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(scaledTo((int) Math.ceil(place.width * g.getTransform().getScaleX())), place.x, place.y, place.width, place.height, null);
            g.setColor(UIManager.getColor("Component.borderColor") != null ? UIManager.getColor("Component.borderColor") : getForeground());
            g.drawRect(place.x - 1, place.y - 1, place.width + 1, place.height + 1);
            g.setColor(UIManager.getColor("Component.accentColor") != null ? UIManager.getColor("Component.accentColor") : UIManager.getColor("List.selectionBackground"));
            g.setStroke(new BasicStroke(2));
            for (View view : views) {
                if (view.element() == selected) {
                    Rectangle bounds = toScreen(view.bounds());
                    g.drawRect(bounds.x, bounds.y, bounds.width, bounds.height);
                }
            }
        } finally {
            g.dispose();
        }
    }

    /** Halves the picture step by step: in one step thin lines and letters would lose pixels. */
    private BufferedImage scaledTo(int width) {
        if (scaled != null && scaled.getWidth() == width) {
            return scaled;
        }
        BufferedImage result = image;
        while (result.getWidth() > width) {
            int nextWidth = Math.max(width, (result.getWidth() + 1) / 2);
            int nextHeight = Math.max(1, (int) Math.round((double) image.getHeight() * nextWidth / image.getWidth()));
            BufferedImage next = new BufferedImage(nextWidth, nextHeight, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = next.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(result, 0, 0, nextWidth, nextHeight, null);
            g.dispose();
            result = next;
        }
        scaled = result;
        return result;
    }
}
