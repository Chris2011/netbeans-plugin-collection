package io.github.chris2011.netbeans.plugins.nbsshfs.options;

import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import org.netbeans.spi.options.OptionsPanelController;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;

@OptionsPanelController.SubRegistration(
    location = "Advanced",
    displayName = "nb-sshfs",
    keywords = "nb-sshfs remote ssh notification",
    keywordsCategory = "Advanced/nb-sshfs"
)
public final class RemoteOptionsPanelController extends OptionsPanelController {

    private RemoteOptionsPanel panel;
    private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);

    @Override public void update()        { getPanel().load(); }
    @Override public void applyChanges()  { SwingUtilities.invokeLater(getPanel()::store); }
    @Override public void cancel()        {}
    @Override public boolean isValid()    { return getPanel().isValid(); }
    @Override public boolean isChanged()  { return getPanel().isChanged(); }
    @Override public HelpCtx getHelpCtx(){ return HelpCtx.DEFAULT_HELP; }

    @Override public JComponent getComponent(Lookup masterLookup) { return getPanel(); }

    @Override public void addPropertyChangeListener(PropertyChangeListener l)    { pcs.addPropertyChangeListener(l); }
    @Override public void removePropertyChangeListener(PropertyChangeListener l) { pcs.removePropertyChangeListener(l); }

    private RemoteOptionsPanel getPanel() {
        if (panel == null) panel = new RemoteOptionsPanel();
        return panel;
    }
}
