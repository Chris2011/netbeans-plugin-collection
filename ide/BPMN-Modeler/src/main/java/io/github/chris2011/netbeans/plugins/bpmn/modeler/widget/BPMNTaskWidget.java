package io.github.chris2011.netbeans.plugins.bpmn.modeler.widget;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import org.netbeans.api.visual.border.BorderFactory;
import org.netbeans.api.visual.widget.LabelWidget;
import org.netbeans.api.visual.widget.Scene;

/**
 * Widget for BPMN Task (BPMN 2.0 compliant)
 * White rounded rectangle with black border
 */
public class BPMNTaskWidget extends BPMNNodeWidget {

    private LabelWidget labelWidget;
    private String taskName = "Task";

    public BPMNTaskWidget(Scene scene) {
        super(scene);
        setPreferredSize(new Dimension(100, 80));
        setOpaque(false);
        setBorder((org.netbeans.api.visual.border.Border)null);

        // Add label
        labelWidget = new LabelWidget(scene);
        labelWidget.setLabel(taskName);
        labelWidget.setFont(new Font("Arial", Font.PLAIN, 11));
        labelWidget.setAlignment(LabelWidget.Alignment.CENTER);
        addChild(labelWidget);
    }

    @Override
    protected void paintWidget() {
        Graphics2D g2 = getGraphics();
        g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);

        Rectangle bounds = getBounds();
        if (bounds == null) return;

        // Fill with white
        g2.setColor(Color.WHITE);
        g2.fillRoundRect(0, 0, bounds.width - 1, bounds.height - 1, 10, 10);

        // Draw black border (BPMN 2.0 standard)
        g2.setColor(Color.BLACK);
        g2.setStroke(new BasicStroke(1.0f));
        g2.drawRoundRect(0, 0, bounds.width - 1, bounds.height - 1, 10, 10);
    }

    public void setTaskName(String name) {
        labelWidget.setLabel(name);
    }

    @Override
    public String getElementType() {
        return "Task";
    }
}
