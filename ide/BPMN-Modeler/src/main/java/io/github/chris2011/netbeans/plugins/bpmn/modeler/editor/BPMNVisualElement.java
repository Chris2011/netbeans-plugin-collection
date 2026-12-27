package io.github.chris2011.netbeans.plugins.bpmn.modeler.editor;

import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JToolBar;
import org.netbeans.core.spi.multiview.CloseOperationState;
import org.netbeans.core.spi.multiview.MultiViewElement;
import org.netbeans.core.spi.multiview.MultiViewElementCallback;
import org.openide.awt.UndoRedo;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;

/**
 * MultiView element for visual BPMN editing
 */
@MultiViewElement.Registration(
        displayName = "#LBL_BPMN_VISUAL",
        iconBase = "io/github/chris2011/netbeans/plugins/bpmn/modeler/bpmn-icon.png",
        mimeType = "application/x-bpmn+xml",
        persistenceType = TopComponent.PERSISTENCE_ONLY_OPENED,
        preferredID = "BPMNVisual",
        position = 1000
)
@Messages("LBL_BPMN_VISUAL=Design")
public final class BPMNVisualElement implements MultiViewElement {

    private BPMNVisualPanel panel;
    private final Lookup lookup;
    private MultiViewElementCallback callback;

    public BPMNVisualElement(Lookup lookup) {
        this.lookup = lookup;
    }

    @Override
    public JComponent getVisualRepresentation() {
        if (panel == null) {
            // Get the file object from lookup
            org.openide.loaders.DataObject dataObject = lookup.lookup(org.openide.loaders.DataObject.class);
            if (dataObject != null) {
                panel = new BPMNVisualPanel(dataObject.getPrimaryFile());
            } else {
                panel = new BPMNVisualPanel();
            }
        }
        return panel;
    }

    @Override
    public JComponent getToolbarRepresentation() {
        return new JToolBar();
    }

    @Override
    public Action[] getActions() {
        return new Action[0];
    }

    @Override
    public Lookup getLookup() {
        return lookup;
    }

    @Override
    public void componentOpened() {
    }

    @Override
    public void componentClosed() {
    }

    @Override
    public void componentShowing() {
    }

    @Override
    public void componentHidden() {
    }

    @Override
    public void componentActivated() {
    }

    @Override
    public void componentDeactivated() {
    }

    @Override
    public UndoRedo getUndoRedo() {
        return UndoRedo.NONE;
    }

    @Override
    public void setMultiViewCallback(MultiViewElementCallback callback) {
        this.callback = callback;
    }

    @Override
    public CloseOperationState canCloseElement() {
        return CloseOperationState.STATE_OK;
    }
}
