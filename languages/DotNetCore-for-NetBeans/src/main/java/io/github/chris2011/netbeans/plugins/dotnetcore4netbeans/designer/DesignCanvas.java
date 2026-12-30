package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer.DesignerProcess.Box;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer.DesignerProcess.Picture;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

/** The picture of a form: a click selects an element, dragging moves it, dragging one of its handles resizes it. */
public final class DesignCanvas extends JComponent {

    private static final int GAP = 12;
    private static final int HANDLE = 6;
    private static final int MOVED = 3;
    private static final int FAR = 10;
    private static final Color SELECTION = new Color(0x2675BF);
    private static final int[] CURSORS = {Cursor.NW_RESIZE_CURSOR, Cursor.N_RESIZE_CURSOR, Cursor.NE_RESIZE_CURSOR, Cursor.W_RESIZE_CURSOR,
        Cursor.DEFAULT_CURSOR, Cursor.E_RESIZE_CURSOR, Cursor.SW_RESIZE_CURSOR, Cursor.S_RESIZE_CURSOR, Cursor.SE_RESIZE_CURSOR};
    private static final int MIDDLE = 4;

    private transient Picture picture;
    private int selected = -1;
    private Point pressed;
    /** One of nine places around the element, in lines; the middle one moves it. */
    private int handle = MIDDLE;
    private Rectangle change = new Rectangle();
    private transient Consumer<Box> selection = b -> {
    };
    private transient BiConsumer<Box, Rectangle> dragged = (b, r) -> {
    };

    public DesignCanvas() {
        setFocusable(true);
        MouseAdapter mouse = new Mouse();
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        key(KeyEvent.VK_LEFT, -1, 0);
        key(KeyEvent.VK_RIGHT, 1, 0);
        key(KeyEvent.VK_UP, 0, -1);
        key(KeyEvent.VK_DOWN, 0, 1);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), this::cancel);
    }

    /** @param selection gets the element the user clicked */
    void onSelection(Consumer<Box> selection) {
        this.selection = selection;
    }

    /** @param dragged gets the element, how far it moved and how much larger it got */
    void onChange(BiConsumer<Box, Rectangle> dragged) {
        this.dragged = dragged;
    }

    void show(Picture picture) {
        this.picture = picture;
        if (pressed == null) {
            change = new Rectangle();
        }
        setPreferredSize(new Dimension(picture.image().getWidth() + 2 * GAP, picture.image().getHeight() + 2 * GAP));
        revalidate();
        repaint();
    }

    /** The numbers of the elements are not the same any more. */
    void clearSelection() {
        selected = -1;
        repaint();
    }

    private Box box() {
        return picture == null ? null : picture.boxes().stream().filter(b -> b.id() == selected).findFirst().orElse(null);
    }

    private void key(int code, int x, int y) {
        bind(KeyStroke.getKeyStroke(code, 0), () -> nudge(x, y));
        bind(KeyStroke.getKeyStroke(code, InputEvent.SHIFT_DOWN_MASK), () -> nudge(x * FAR, y * FAR));
    }

    private void bind(KeyStroke key, Runnable action) {
        getInputMap().put(key, key);
        getActionMap().put(key, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private void nudge(int x, int y) {
        Box box = box();
        if (box != null && selected != 0) { // the form itself stays
            dragged.accept(box, new Rectangle(x, y, 0, 0));
        }
    }

    private void cancel() {
        pressed = null;
        change = new Rectangle();
        repaint();
    }

    private static Rectangle handle(Rectangle area, int index) {
        return new Rectangle(area.x + index % 3 * area.width / 2 - HANDLE / 2, area.y + index / 3 * area.height / 2 - HANDLE / 2, HANDLE, HANDLE);
    }

    /** @return the handle at the point or the middle, -1 outside of the element */
    private int handleAt(Box box, Point point) {
        for (int i = 0; box != null && i < CURSORS.length; i++) {
            Rectangle place = handle(box.area(), i);
            place.grow(2, 2);
            boolean fixed = box.id() == 0 && (i % 3 == 0 || i / 3 == 0); // the form grows to the right and down
            if (i != MIDDLE && !fixed && place.contains(point)) {
                return i;
            }
        }
        return box != null && box.area().contains(point) ? MIDDLE : -1;
    }

    /** What a handle does when the mouse goes (x, y): the left and upper ones move the element too. */
    static Rectangle change(int handle, int x, int y, Dimension size) {
        if (handle == MIDDLE) {
            return new Rectangle(x, y, 0, 0);
        }
        int width = Math.max(1 - size.width, handle % 3 == 0 ? -x : handle % 3 == 2 ? x : 0);
        int height = Math.max(1 - size.height, handle / 3 == 0 ? -y : handle / 3 == 2 ? y : 0);
        return new Rectangle(handle % 3 == 0 ? -width : 0, handle / 3 == 0 ? -height : 0, width, height);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        if (picture == null) {
            return;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        g.translate(GAP, GAP);
        g.drawImage(picture.image(), 0, 0, null);
        g.setColor(Color.GRAY);
        g.drawRect(-1, -1, picture.image().getWidth() + 1, picture.image().getHeight() + 1);
        Box box = box();
        if (box != null) {
            Rectangle area = new Rectangle(box.area());
            g.setColor(SELECTION);
            if (!change.equals(new Rectangle())) {
                area.setBounds(area.x + change.x, area.y + change.y, area.width + change.width, area.height + change.height);
                g.setComposite(AlphaComposite.SrcOver.derive(0.2f));
                g.fill(area);
                g.setComposite(AlphaComposite.SrcOver);
            }
            g.setStroke(new BasicStroke(1));
            g.draw(area);
            for (int i = 0; i < CURSORS.length; i++) {
                if (i != MIDDLE) {
                    g.fill(handle(area, i));
                }
            }
        }
        g.dispose();
    }

    private final class Mouse extends MouseAdapter {

        private Point point(MouseEvent e) {
            return new Point(e.getX() - GAP, e.getY() - GAP);
        }

        @Override
        public void mousePressed(MouseEvent e) {
            requestFocusInWindow();
            if (picture == null || !SwingUtilities.isLeftMouseButton(e)) {
                return;
            }
            Point point = point(e);
            handle = handleAt(box(), point);
            if (handle < 0 || handle == MIDDLE) { // the last one lies on top
                Box hit = picture.boxes().stream().filter(b -> b.area().contains(point)).reduce((a, b) -> b).orElse(null);
                selected = hit == null ? -1 : hit.id();
                handle = MIDDLE;
                if (hit != null) {
                    selection.accept(hit);
                }
            }
            pressed = selected < 0 || selected == 0 && handle == MIDDLE ? null : point;
            repaint();
        }

        @Override
        public void mouseDragged(MouseEvent e) {
            Box box = box();
            if (pressed != null && box != null) {
                Point point = point(e);
                int x = point.x - pressed.x;
                int y = point.y - pressed.y;
                boolean moved = Math.max(Math.abs(x), Math.abs(y)) >= MOVED || !change.equals(new Rectangle());
                change = moved ? change(handle, x, y, box.area().getSize()) : new Rectangle();
                scrollRectToVisible(new Rectangle(e.getX(), e.getY(), 1, 1));
                repaint();
            }
        }

        @Override
        public void mouseReleased(MouseEvent e) {
            Box box = box();
            boolean done = pressed != null && box != null && !change.equals(new Rectangle());
            pressed = null;
            if (done) {
                dragged.accept(box, new Rectangle(change)); // the outline stays until the new picture is there
            }
        }

        @Override
        public void mouseMoved(MouseEvent e) {
            int at = handleAt(box(), point(e));
            setCursor(Cursor.getPredefinedCursor(at < 0 ? Cursor.DEFAULT_CURSOR
                    : at == MIDDLE ? selected == 0 ? Cursor.DEFAULT_CURSOR : Cursor.MOVE_CURSOR : CURSORS[at]));
        }
    }
}
