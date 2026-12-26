package io.github.chris2011.netbeans.common.ui.options;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.netbeans.spi.options.OptionsPanelController;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;

/**
 * Abstract base class for OptionsPanelController implementations that reduces boilerplate code.
 * Subclasses only need to implement {@link #createPanel()} to provide their specific panel.
 *
 * <p>Example usage:
 * <pre>
 * public final class MyOptionsPanelController extends AbstractOptionsPanelController {
 *
 *     {@literal @}Override
 *     protected OptionsPanel createPanel() {
 *         return new MyPanel(this);
 *     }
 * }
 * </pre>
 */
public abstract class AbstractOptionsPanelController extends OptionsPanelController {

    private OptionsPanel panel;
    private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);
    private boolean changed;

    /**
     * Create the options panel. This method is called once when the panel is first needed.
     * @return the options panel instance
     */
    protected abstract OptionsPanel createPanel();

    @Override
    public void update() {
        getPanel().load();
        changed = false;
    }

    @Override
    public void applyChanges() {
        SwingUtilities.invokeLater(() -> {
            getPanel().store();
            changed = false;
        });
    }

    @Override
    public void cancel() {
        // need not do anything special, if no changes have been persisted yet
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
        return null; // new HelpCtx("...ID") if you have a help set
    }

    @Override
    public JComponent getComponent(Lookup masterLookup) {
        return getPanel().asJComponent();
    }

    @Override
    public void addPropertyChangeListener(PropertyChangeListener l) {
        pcs.addPropertyChangeListener(l);
    }

    @Override
    public void removePropertyChangeListener(PropertyChangeListener l) {
        pcs.removePropertyChangeListener(l);
    }

    /**
     * Get the options panel, creating it if necessary.
     * @return the options panel
     */
    protected final OptionsPanel getPanel() {
        if (panel == null) {
            panel = createPanel();
        }
        return panel;
    }

    /**
     * Notify that the panel contents have changed. This should be called by the panel
     * when user input modifies the settings.
     */
    public void changed() {
        if (!changed) {
            changed = true;
            pcs.firePropertyChange(OptionsPanelController.PROP_CHANGED, false, true);
        }
        pcs.firePropertyChange(OptionsPanelController.PROP_VALID, null, null);
    }
}
