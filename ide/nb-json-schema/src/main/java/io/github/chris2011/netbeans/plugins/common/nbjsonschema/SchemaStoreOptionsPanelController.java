package io.github.chris2011.netbeans.plugins.common.nbjsonschema;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import javax.swing.JComponent;
import org.netbeans.spi.options.OptionsPanelController;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;

/**
 * Controller für das SchemaStore Options Panel.
 */
@OptionsPanelController.SubRegistration(
    location = "Advanced",
    displayName = "#AdvancedOption_DisplayName_SchemaStore",
    keywords = "#AdvancedOption_Keywords_SchemaStore",
    keywordsCategory = "Advanced/SchemaStore"
)
@org.openide.util.NbBundle.Messages({
    "AdvancedOption_DisplayName_SchemaStore=JSON Schema Store",
    "AdvancedOption_Keywords_SchemaStore=json schema cache store"
})
public final class SchemaStoreOptionsPanelController extends OptionsPanelController {

    private SchemaStorePanel panel;
    private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);
    private boolean changed;

    @Override
    public void update() {
        getPanel().load();
        changed = false;
    }

    @Override
    public void applyChanges() {
        getPanel().store();
        changed = false;
    }

    @Override
    public void cancel() {
        // Nothing to cancel
    }

    @Override
    public boolean isValid() {
        return getPanel().valid();
    }

    @Override
    public boolean isChanged() {
        return changed;
    }

    @Override
    public HelpCtx getHelpCtx() {
        return null;
    }

    @Override
    public JComponent getComponent(Lookup masterLookup) {
        return getPanel();
    }

    @Override
    public void addPropertyChangeListener(PropertyChangeListener l) {
        pcs.addPropertyChangeListener(l);
    }

    @Override
    public void removePropertyChangeListener(PropertyChangeListener l) {
        pcs.removePropertyChangeListener(l);
    }

    private SchemaStorePanel getPanel() {
        if (panel == null) {
            panel = new SchemaStorePanel();
        }
        return panel;
    }

    void changed() {
        if (!changed) {
            changed = true;
            pcs.firePropertyChange(OptionsPanelController.PROP_CHANGED, false, true);
        }
        pcs.firePropertyChange(OptionsPanelController.PROP_VALID, null, null);
    }
}
