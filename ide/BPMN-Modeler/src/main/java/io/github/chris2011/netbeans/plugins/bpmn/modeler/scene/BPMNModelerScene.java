package io.github.chris2011.netbeans.plugins.bpmn.modeler.scene;

import java.awt.Point;
import org.netbeans.api.visual.action.ActionFactory;
import org.netbeans.api.visual.widget.LayerWidget;
import org.netbeans.api.visual.widget.Scene;

/**
 * BPMN Modeler Scene - the main canvas for BPMN diagram
 */
public class BPMNModelerScene extends Scene {

    private LayerWidget mainLayer;
    private LayerWidget connectionLayer;
    private LayerWidget interactionLayer;

    public BPMNModelerScene() {
        super();
        initializeLayers();
        initializeActions();
    }

    private void initializeLayers() {
        mainLayer = new LayerWidget(this);
        connectionLayer = new LayerWidget(this);
        interactionLayer = new LayerWidget(this);

        addChild(mainLayer);
        addChild(connectionLayer);
        addChild(interactionLayer);
    }

    private void initializeActions() {
        // Add pan action with middle mouse button
        getActions().addAction(ActionFactory.createPanAction());
        // Add zoom action with mouse wheel
        getActions().addAction(ActionFactory.createMouseCenteredZoomAction(1.1));
    }

    public LayerWidget getMainLayer() {
        return mainLayer;
    }

    public LayerWidget getConnectionLayer() {
        return connectionLayer;
    }

    public LayerWidget getInteractionLayer() {
        return interactionLayer;
    }
}
