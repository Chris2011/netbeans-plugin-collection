package io.github.chris2011.netbeans.plugins.bpmn.modeler.widget;

import java.awt.Color;
import java.awt.Dimension;
import org.netbeans.api.visual.action.ActionFactory;
import org.netbeans.api.visual.widget.Scene;
import org.netbeans.api.visual.widget.Widget;

/**
 * Base class for BPMN node widgets
 */
public abstract class BPMNNodeWidget extends Widget {

    protected static final int DEFAULT_WIDTH = 100;
    protected static final int DEFAULT_HEIGHT = 80;

    public BPMNNodeWidget(Scene scene) {
        super(scene);
        setPreferredSize(new Dimension(DEFAULT_WIDTH, DEFAULT_HEIGHT));
        setBackground(Color.WHITE);
        setBorder(org.netbeans.api.visual.border.BorderFactory.createLineBorder(2, Color.BLACK));
        setOpaque(true);

        // Make widgets movable
        getActions().addAction(ActionFactory.createMoveAction());
        // Add select action
        getActions().addAction(ActionFactory.createSelectAction(new BPMNSelectProvider()));
    }

    public abstract String getElementType();
}
