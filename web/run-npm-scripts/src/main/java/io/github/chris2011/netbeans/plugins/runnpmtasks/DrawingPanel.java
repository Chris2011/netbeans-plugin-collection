package io.github.chris2011.netbeans.plugins.runnpmtasks;

import io.github.chris2011.netbeans.plugins.runnpmtasks.task.ITaskProcessor;
import io.github.chris2011.netbeans.plugins.runnpmtasks.task.Task;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.BadLocationException;
import javax.swing.text.JTextComponent;
import javax.swing.text.StyledDocument;
import org.openide.text.NbDocument;
import org.openide.util.Exceptions;

/**
 *
 * @author Chrizzly
 */
public class DrawingPanel extends JPanel {

    private static final Logger LOG = Logger.getLogger(DrawingPanel.class.getName());

    private final JTextComponent textComponent;
    private final StyledDocument document;
    private final List<Rectangle2D> taskAreas;
    private final ITaskProcessor taskProcessor;  // Nur ein TaskProcessor
    private final ActionPopup actionPopup;

    public DrawingPanel(JTextComponent editor, ITaskProcessor processor) {  // Nur ein TaskProcessor
        this.textComponent = editor;
        javax.swing.text.Document rawDoc = editor.getDocument();
        LOG.log(Level.INFO, "DrawingPanel constructor: document type={0}", rawDoc == null ? "null" : rawDoc.getClass().getName());
        this.document = (rawDoc instanceof StyledDocument) ? (StyledDocument) rawDoc : null;
        this.taskAreas = new ArrayList<>();
        this.taskProcessor = processor;  // Setze den übergebenen TaskProcessor
        this.actionPopup = new ActionPopup(taskProcessor);

        if (this.document == null) {
            LOG.log(Level.SEVERE, "DrawingPanel: document is not a StyledDocument, sidebar will be inactive");
            return;
        }

        document.addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateSidebar();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateSidebar();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateSidebar();
            }
        });

        this.setPreferredSize(new Dimension(20, HEIGHT));
        try {
            LOG.log(Level.FINE, "DrawingPanel: initializing task list");
            taskProcessor.updateTasksList(document.getText(0, document.getLength()));
            LOG.log(Level.FINE, "DrawingPanel: found {0} tasks", taskProcessor.getTasks().size());
        } catch (BadLocationException ex) {
            LOG.log(Level.WARNING, "DrawingPanel: failed to read document", ex);
            Exceptions.printStackTrace(ex);
        }

        addMouseListener(new PopupListener());
        addMouseMotionListener(new CursorListener());
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Rectangle clip = g.getClipBounds();
        g.setColor(textComponent.getBackground());

        if (clip != null) {
            g.fillRect(clip.x, clip.y, clip.width, clip.height);
        }

        if (taskProcessor == null) {
            return;
        }

        try {
            drawTasks(textComponent, g);
        } catch (BadLocationException ex) {
            LOG.log(Level.WARNING, "DrawingPanel: paintComponent failed", ex);
        } catch (Exception ex) {
            LOG.log(Level.WARNING, "DrawingPanel: paintComponent unexpected error", ex);
        }
    }

    private void drawTasks(JTextComponent component, Graphics g) throws BadLocationException {
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(new Color(0, 170, 0));

        taskAreas.clear();
        List<Task> tasks = taskProcessor.getTasks();  // Hol die Tasks vom TaskProcessor
        tasks.sort((t1, t2) -> Integer.compare(t1.getLineNumber(), t2.getLineNumber()));

        for (Task task : tasks) {
            int lineNumber = task.getLineNumber();
            int startOffset = NbDocument.findLineOffset(document, lineNumber);
            Rectangle2D rect = component.modelToView2D(startOffset);

            if (rect != null) {
                int[] xPoints = {4, 10, 4};
                int[] yPoints = {(int) rect.getY(), (int) rect.getY() + 7, (int) rect.getY() + 14};
                g2.fillPolygon(xPoints, yPoints, 3);
                taskAreas.add(new Rectangle2D.Float(4, (int) rect.getY(), 6, 14));
            }
        }
    }

    private void updateSidebar() {
        if (document == null) {
            return;
        }
        try {
            String text = document.getText(0, document.getLength());
            updateSidebar(text);
        } catch (BadLocationException ex) {
            LOG.log(Level.WARNING, "DrawingPanel: updateSidebar failed to read document", ex);
        }
    }

    private void updateSidebar(String text) {
        taskProcessor.updateTasksList(text);
        SwingUtilities.invokeLater(() -> {
            revalidate();
            repaint();
        });
    }

    private class PopupListener extends java.awt.event.MouseAdapter {

        @Override
        public void mousePressed(java.awt.event.MouseEvent e) {
            if (e.getButton() == java.awt.event.MouseEvent.BUTTON1) {
                showPopup(e);
            }
        }

        private void showPopup(java.awt.event.MouseEvent e) {
            for (int i = 0; i < taskProcessor.getTasks().size(); i++) {
                Task task = taskProcessor.getTasks().get(i);
                Rectangle2D rect = taskAreas.get(i);

                if (rect.contains(e.getPoint())) {
                    javax.swing.JPopupMenu popupMenu = actionPopup.createPopupMenu(task);
                    popupMenu.show(e.getComponent(), e.getX(), e.getY());
                    break;
                }
            }
        }
    }

    private class CursorListener extends java.awt.event.MouseAdapter {

        @Override
        public void mouseMoved(java.awt.event.MouseEvent e) {
            for (Rectangle2D rect : taskAreas) {
                if (rect.contains(e.getPoint())) {
                    setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
                    return;
                }
            }
            setCursor(java.awt.Cursor.getDefaultCursor());
        }
    }
}
