package io.github.chris2011.netbeans.plugins.bpmn.modeler.widget;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.BasicStroke;
import org.netbeans.api.visual.widget.Widget;
import org.netbeans.api.visual.widget.Scene;

/**
 * Widget for BPMN Start Event (BPMN 2.0 compliant)
 * White circle with green border
 */
public class BPMNStartEventWidget extends BPMNNodeWidget {

    private static final int CIRCLE_SIZE = 36;

    public BPMNStartEventWidget(org.netbeans.api.visual.widget.Scene scene) {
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

        // Draw green border (BPMN 2.0 standard: rgb(0, 136, 0))
        g2.setColor(new Color(0, 136, 0));
        g2.setStroke(new BasicStroke(2.0f));
        g2.drawOval(1, 1, CIRCLE_SIZE - 2, CIRCLE_SIZE - 2);
    }

    @Override
    public String getElementType() {
        return "Start Event";
    }
}
