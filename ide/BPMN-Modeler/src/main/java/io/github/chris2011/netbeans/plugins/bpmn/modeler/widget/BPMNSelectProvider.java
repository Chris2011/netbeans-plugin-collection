package io.github.chris2011.netbeans.plugins.bpmn.modeler.widget;

import java.awt.Point;
import org.netbeans.api.visual.action.SelectProvider;
import org.netbeans.api.visual.widget.Widget;

/**
 * Select provider for BPMN widgets
 */
public class BPMNSelectProvider implements SelectProvider {

    @Override
    public boolean isAimingAllowed(Widget widget, Point localLocation, boolean invertSelection) {
        return true;
    }

    @Override
    public boolean isSelectionAllowed(Widget widget, Point localLocation, boolean invertSelection) {
        return true;
    }

    @Override
    public void select(Widget widget, Point localLocation, boolean invertSelection) {
        // Handle selection
    }
}
