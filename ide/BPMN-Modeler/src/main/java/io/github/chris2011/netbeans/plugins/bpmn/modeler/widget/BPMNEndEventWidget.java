package io.github.chris2011.netbeans.plugins.bpmn.modeler.widget;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.BasicStroke;
import org.netbeans.api.visual.widget.Scene;

/**
 * Widget for BPMN End Event (BPMN 2.0 compliant)
 * White circle with red thick border
 */
public class BPMNEndEventWidget extends BPMNNodeWidget {

    private static final int CIRCLE_SIZE = 36;

    public BPMNEndEventWidget(Scene scene) {
        super(scene);
        setPreferredSize(new Dimension(CIRCLE_SIZE, CIRCLE_SIZE));
        setOpaque(false);
        setBorder((org.netbeans.api.visual.border.Border)null);
    }

    @Override
    protected void paintWidget() {
        Graphics2D g2 = getGraphics();
        g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);

        // Fill with white
        g2.setColor(Color.WHITE);
        g2.fillOval(1, 1, CIRCLE_SIZE - 2, CIRCLE_SIZE - 2);

        // Draw red thick border (BPMN 2.0 standard: rgb(204, 0, 0))
        g2.setColor(new Color(204, 0, 0));
        g2.setStroke(new BasicStroke(4.0f));
        g2.drawOval(2, 2, CIRCLE_SIZE - 4, CIRCLE_SIZE - 4);
    }

    @Override
    public String getElementType() {
        return "End Event";
    }
}
