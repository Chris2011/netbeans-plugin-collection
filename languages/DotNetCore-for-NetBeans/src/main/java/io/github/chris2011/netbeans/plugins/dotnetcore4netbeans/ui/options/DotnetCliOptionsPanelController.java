package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.ui.options;

import java.awt.EventQueue;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import javax.swing.JComponent;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.options.DotnetCliOptions;
import org.netbeans.spi.options.OptionsPanelController;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.NbBundle;

@NbBundle.Messages({
    "AdvancedOption_DisplayName_DotnetCli=.NET Core CLI",
    "AdvancedOption_Keywords_DotnetCli=Microsoft, .NET Core, .NET Core CLI",})
@OptionsPanelController.TopLevelRegistration(
    categoryName = ".NET Core",
    id = "DotNetCore",
    position = 700,
    iconBase = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/dotnet-core-32.png",
    keywords = "AdvancedOption_Keywords_DotnetCli", // TODO: Maybe needed for the search
    keywordsCategory = ".NET Core" // TODO: Maybe needed for the search and keymap
)
public final class DotnetCliOptionsPanelController extends OptionsPanelController implements ChangeListener {

    private final PropertyChangeSupport propertyChangeSupport = new PropertyChangeSupport(this);
    private ProgramsPanel programsPanel;
    private volatile boolean changed = false;
    private boolean firstOpening = true;

    public static final String OPTIONS_PATH = "DotNetCore"; // NOI18N

    @Override
    public void update() {
        assert EventQueue.isDispatchThread();
        if (firstOpening || !isChanged()) { // if panel is not modified by the user and he switches back to this panel, set to default
            firstOpening = false;
            getProgramsPanel().load(getDotnetCliOptions());
        }

        changed = false;
    }

    @Override
    public void applyChanges() {
        EventQueue.invokeLater(() -> {
            getProgramsPanel().store(getDotnetCliOptions());

            changed = false;
        });
    }

    @Override
    public void cancel() {
        if (isChanged()) {
            getProgramsPanel().load(getDotnetCliOptions());
        }
    }

    @Override
    public boolean isValid() {
        assert EventQueue.isDispatchThread();
        return true;
    }

    @Override
    public boolean isChanged() {
        return getProgramsPanel().isChanged(getDotnetCliOptions());
    }

    @Override
    public HelpCtx getHelpCtx() {
        return new HelpCtx("net.chrizzly.dotnetcore4netbeans.ui.options.DotnetCliOptionsPanel"); // NOI18N
    }

    @Override
    public JComponent getComponent(Lookup masterLookup) {
        return getProgramsPanel();
    }

    @Override
    public void addPropertyChangeListener(PropertyChangeListener l) {
        propertyChangeSupport.addPropertyChangeListener(l);
    }

    @Override
    public void removePropertyChangeListener(PropertyChangeListener l) {
        propertyChangeSupport.removePropertyChangeListener(l);
    }

    @Override
    public void stateChanged(ChangeEvent e) {
        if (!changed) {
            changed = true;
            propertyChangeSupport.firePropertyChange(OptionsPanelController.PROP_CHANGED, false, true);
        }
        propertyChangeSupport.firePropertyChange(OptionsPanelController.PROP_VALID, null, null);
    }

    private DotnetCliOptions getDotnetCliOptions() {
        return DotnetCliOptions.getInstance();
    }

    private ProgramsPanel getProgramsPanel() {
        assert EventQueue.isDispatchThread();

        if (programsPanel == null) {
            programsPanel = new ProgramsPanel();
            programsPanel.addChangeListener(this);
        }

        return programsPanel;
    }
}
