package de.markiewb.netbeans.plugins.debuggerutils;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.geom.RoundRectangle2D;
import java.beans.PropertyChangeEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import org.netbeans.api.debugger.Breakpoint;
import org.netbeans.api.debugger.DebuggerEngine;
import org.netbeans.api.debugger.DebuggerManagerListener;
import org.netbeans.api.debugger.Session;
import org.netbeans.api.debugger.Watch;
import org.openide.awt.Actions;
import org.openide.util.ImageUtilities;
import org.openide.windows.WindowManager;

public final class FloatableDebugBar extends JPanel implements DebuggerManagerListener {

    private List<? extends Action> actionsForPath;
    private final JToolBar toolBar = new JToolBar();
    private JLabel lblDraggable;
    private JWindow floatingWindow;
    private Point initialClick;

    public FloatableDebugBar() {
        initializeFloatingWindow();
        setLayout(new BorderLayout());
    }

    private void initializeFloatingWindow() {
        floatingWindow = new JWindow();
        floatingWindow.setAlwaysOnTop(true);
        floatingWindow.setLayout(new BorderLayout());

        createDraggableIcon();
        floatingWindow.pack();
        setWindowRoundedCorners(10); // Set rounded corners with a radius of 10px
    }

    private void setWindowRoundedCorners(int radius) {
        floatingWindow.setShape(new RoundRectangle2D.Double(0, 0, floatingWindow.getWidth(), floatingWindow.getHeight(),
            radius, radius));
        floatingWindow.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent evt) {
                floatingWindow.setShape(new RoundRectangle2D.Double(0, 0, floatingWindow.getWidth(),
                    floatingWindow.getHeight(), radius, radius));
            }
        });
    }

    private void createDraggableIcon() {
        lblDraggable = new JLabel("⠿");
        lblDraggable.setSize(30, 30);
        lblDraggable.setFont(new Font("SansSerif", Font.BOLD, 18));
        lblDraggable.setForeground(Color.BLACK);
        lblDraggable.setToolTipText("Drag to move");
        lblDraggable.setHorizontalAlignment(JLabel.CENTER);
        lblDraggable.setPreferredSize(new Dimension(30, 30));
        lblDraggable.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        lblDraggable.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                initialClick = e.getPoint();
                lblDraggable.setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                lblDraggable.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            }
        });

        lblDraggable.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                int thisX = floatingWindow.getLocation().x;
                int thisY = floatingWindow.getLocation().y;
                int xMoved = e.getX() - initialClick.x;
                int yMoved = e.getY() - initialClick.y;

                floatingWindow.setLocation(thisX + xMoved, thisY + yMoved);
            }
        });

        toolBar.add(lblDraggable);
        floatingWindow.add(toolBar, BorderLayout.CENTER);
    }

    private List<Action> loadDebugActions() {
        actionsForPath = org.openide.util.Utilities.actionsForPath("Toolbars/Debug");

        List<Action> actionsForToolbar = new ArrayList<>();
        for (Action action : actionsForPath) {
            action.putValue(Action.SMALL_ICON,
                ImageUtilities.loadImageIcon((String) action.getValue("iconBase"), false));
            actionsForToolbar.add(action);
        }

        return actionsForToolbar;
    }

    public void showFloatingWindow() {
        SwingUtilities.invokeLater(() -> {
            hideDebugToolbar(); // Hide standard debug toolbar
            floatingWindow.setVisible(true);
            floatingWindow.pack(); // Adjust the window size based on the content
            positionWindowTopCenterUnderToolbar(); // Position it under editor tabs
        });
    }

    public void hideFloatingWindow() {
        SwingUtilities.invokeLater(() -> {
            floatingWindow.setVisible(false);
            showDebugToolbar(); // Show standard debug toolbar again
        });
    }

    private void hideDebugToolbar() {
        // Holen der Action mit dem Pfad zu der Toolbar-Visibility-Einstellung
        Action toolbarAction = Actions.forID("Toolbars", "org.netbeans.core.ui.resources.toolbar.Debug");

        if (toolbarAction != null) {
            // Setzen der Action-Property, die die Sichtbarkeit steuert
            toolbarAction.putValue("select", Boolean.FALSE);
        }
    }

    private void showDebugToolbar() {
        // Holen der Action mit dem Pfad zu der Toolbar-Visibility-Einstellung
        Action toolbarAction = Actions.forID("Toolbars", "org.netbeans.core.ui.resources.toolbar.Debug");

        if (toolbarAction != null) {
            // Setzen der Action-Property, um die Sichtbarkeit zu aktivieren
            toolbarAction.putValue("select", Boolean.TRUE);
        }
    }

    private void positionWindowTopCenterUnderToolbar() {
        SwingUtilities.invokeLater(() -> {
            // Holen des Hauptfensters des NetBeans-Systems
            Frame mainWindow = WindowManager.getDefault().getMainWindow();

            if (mainWindow != null) {
                try {
                    // Position des Hauptfensters auf dem Bildschirm
                    Point mainWindowLocation = mainWindow.getLocationOnScreen();
                    int mainWindowX = mainWindowLocation.x;
                    int mainWindowY = mainWindowLocation.y;

                    // Größe des Hauptfensters
                    int mainWindowWidth = mainWindow.getWidth();

                    // Höhe der Toolbar berechnen
                    int toolbarHeight = getToolbarHeight(mainWindow);

                    // Berechne die mittige Position für das Floating Window direkt unter der Toolbar
                    int x = mainWindowX + (mainWindowWidth - floatingWindow.getWidth()) / 2;
                    int y = mainWindowY + toolbarHeight + 5; // 5 Pixel Abstand unter der Toolbar

                    // Setze die Position des Floating Windows
                    floatingWindow.setLocation(x, y);
                } catch (IllegalComponentStateException e) {
                    // Falls das Fenster nicht auf dem Bildschirm angezeigt werden kann, Fallback-Positionierung
                    floatingWindow.setLocation(10, 50);
                }
            } else {
                // Fallback-Position, falls das Hauptfenster nicht ermittelt werden kann
                floatingWindow.setLocation(10, 50);
            }
        });
    }

    /**
     * Hilfsmethode, um die Höhe der Toolbar innerhalb des Hauptfensters zu
     * berechnen.
     */
    private int getToolbarHeight(Frame mainWindow) {
        int toolbarHeight = 0;
        // Durchsuche alle Komponenten des Hauptfensters nach einer JToolBar-Instanz
        for (Component component : mainWindow.getComponents()) {
            if (component instanceof JToolBar) {
                toolbarHeight = component.getHeight();
                break; // Sobald die Toolbar gefunden ist, kann die Schleife beendet werden
            }
        }

        // Fallback, falls keine Toolbar gefunden wird, auf Standardwert setzen
        return toolbarHeight > 0 ? toolbarHeight : 50; // Default 50 Pixel als Fallback
    }

    @Override
    public void sessionAdded(final Session session) {
        SwingUtilities.invokeLater(() -> {
            hideDebugToolbar(); // Hide the default Debug toolbar when a session starts
            toolBar.removeAll();
            toolBar.add(lblDraggable);

            for (Action action : loadDebugActions()) {
                toolBar.add(action);
            }

            floatingWindow.pack();
            showFloatingWindow();
        });
    }

    @Override
    public void sessionRemoved(final Session session) {
        SwingUtilities.invokeLater(() -> {
            showDebugToolbar(); // Show the default Debug toolbar again when a session ends
            toolBar.removeAll();
            floatingWindow.pack(); // Adjust size to remove empty space
            hideFloatingWindow();
        });
    }

    @Override
    public Breakpoint[] initBreakpoints() {
        return new Breakpoint[0];
    }

    @Override
    public void breakpointAdded(Breakpoint brkpnt) {
    }

    @Override
    public void breakpointRemoved(Breakpoint brkpnt) {
    }

    @Override
    public void initWatches() {
    }

    @Override
    public void watchAdded(Watch watch) {
    }

    @Override
    public void watchRemoved(Watch watch) {
    }

    @Override
    public void engineAdded(DebuggerEngine de) {
    }

    @Override
    public void engineRemoved(DebuggerEngine de) {
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
    }
}
