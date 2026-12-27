package io.github.chris2011.netbeans.plugins.bpmn.modeler.widget;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.BasicStroke;
import org.netbeans.api.visual.widget.Scene;

/**
 * Widget for BPMN Gateway (BPMN 2.0 compliant)
 * White diamond with black border
 */
public class BPMNGatewayWidget extends BPMNNodeWidget {

    private static final int SIZE = 50;

    public BPMNGatewayWidget(Scene scene) {
        super(scene);
        setPreferredSize(new Dimension(SIZE, SIZE));
        setOpaque(false);
        setBorder((org.netbeans.api.visual.border.Border)null);
    }

    @Override
    protected void paintWidget() {
        Graphics2D g2 = getGraphics();
        g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);

        // Create diamond shape
        Polygon diamond = new Polygon();
        diamond.addPoint(SIZE / 2, 1);           // Top
        diamond.addPoint(SIZE - 1, SIZE / 2);    // Right
        diamond.addPoint(SIZE / 2, SIZE - 1);    // Bottom
        diamond.addPoint(1, SIZE / 2);           // Left

        // Fill with white
        g2.setColor(Color.WHITE);
        g2.fillPolygon(diamond);

        // Draw black border (BPMN 2.0 standard)
        g2.setColor(Color.BLACK);
        g2.setStroke(new BasicStroke(1.0f));
        g2.drawPolygon(diamond);
    }

    @Override
    public String getElementType() {
        return "Gateway";
    }
}
