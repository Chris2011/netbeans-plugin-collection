package io.github.chris2011.netbeans.plugins.nbpio.wizard;

import io.github.chris2011.netbeans.plugins.nbpio.cli.Boards;
import io.github.chris2011.netbeans.plugins.nbpio.examples.ArduinoExamples;
import java.awt.Component;
import java.io.IOException;
import java.util.concurrent.CompletionException;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeListener;
import org.netbeans.spi.project.ui.support.ProjectChooser;
import org.openide.WizardDescriptor;
import org.openide.util.ChangeSupport;
import org.openide.util.HelpCtx;
import org.openide.util.NbBundle.Messages;

/** The only step: everything PlatformIO needs. The boards are usually there already, see {@link Boards}. */
@Messages({
    "MSG_Loading=Loading the boards from PlatformIO...",
    "# {0} - reason",
    "ERR_Boards=The boards could not be loaded: {0}"
})
final class SetupStep implements WizardDescriptor.Panel<WizardDescriptor> {

    private final SetupPanel panel = new SetupPanel();
    private final ChangeSupport changes = new ChangeSupport(this);
    private WizardDescriptor wizard;
    private ProjectCreator.Request request;
    private String boardsProblem;
    private boolean loading = true;

    SetupStep() {
        panel.setLocation(ProjectChooser.getProjectsFolder());
        panel.addChangeListener(e -> changes.fireChange());
        try {
            panel.setExamples(ArduinoExamples.all());
        } catch (IOException ex) {
            throw new IllegalStateException(ex); // part of the module
        }
        Boards.load().whenComplete((boards, problem) -> SwingUtilities.invokeLater(() -> {
            loading = false;
            if (problem == null) {
                panel.setBoards(boards);
            } else {
                Throwable cause = problem instanceof CompletionException ? problem.getCause() : problem;
                boardsProblem = Bundle.ERR_Boards(cause.getMessage());
            }
            changes.fireChange();
        }));
    }

    ProjectCreator.Request request() {
        return request;
    }

    @Override
    public Component getComponent() {
        return panel;
    }

    @Override
    public boolean isValid() {
        String problem = panel.problem();
        if (problem == null) {
            problem = boardsProblem;
        }
        boolean valid = problem == null && !loading && panel.hasBoard();
        if (wizard != null) {
            wizard.putProperty(WizardDescriptor.PROP_ERROR_MESSAGE, problem);
            wizard.putProperty(WizardDescriptor.PROP_INFO_MESSAGE, loading ? Bundle.MSG_Loading() : null);
        }
        return valid;
    }

    @Override
    public void readSettings(WizardDescriptor settings) {
        wizard = settings;
    }

    @Override
    public void storeSettings(WizardDescriptor settings) {
        if (panel.hasBoard()) {
            request = panel.request();
        }
    }

    @Override
    public HelpCtx getHelp() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public void addChangeListener(ChangeListener listener) {
        changes.addChangeListener(listener);
    }

    @Override
    public void removeChangeListener(ChangeListener listener) {
        changes.removeChangeListener(listener);
    }
}
