package io.github.chris2011.netbeans.plugins.nbpio.wizard;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.NoSuchElementException;
import java.util.Set;
import javax.swing.JComponent;
import javax.swing.event.ChangeListener;
import org.netbeans.api.progress.ProgressHandle;
import org.netbeans.api.templates.TemplateRegistration;
import org.netbeans.spi.project.ui.support.ProjectChooser;
import org.openide.WizardDescriptor;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.Exceptions;
import org.openide.util.NbBundle.Messages;

/** File > New Project > PlatformIO. */
@TemplateRegistration(folder = "Project/PlatformIO", position = 100, displayName = "#CTL_NewProject",
        description = "newProject.html", iconBase = "io/github/chris2011/netbeans/plugins/nbpio/nbpio.png")
@Messages({
    "CTL_NewProject=PlatformIO Project",
    "CTL_SetupStep=Name, Location and Board",
    "MSG_Creating=Creating the project with PlatformIO..."
})
public final class NewProjectWizard implements WizardDescriptor.ProgressInstantiatingIterator<WizardDescriptor> {

    private SetupStep step;

    @Override
    public void initialize(WizardDescriptor wizard) {
        step = new SetupStep();
        JComponent panel = (JComponent) step.getComponent();
        panel.setName(Bundle.CTL_SetupStep());
        panel.putClientProperty(WizardDescriptor.PROP_CONTENT_SELECTED_INDEX, 0);
        panel.putClientProperty(WizardDescriptor.PROP_CONTENT_DATA, new String[] {Bundle.CTL_SetupStep()});
    }

    @Override
    public void uninitialize(WizardDescriptor wizard) {
        step = null;
    }

    @Override
    public Set<?> instantiate(ProgressHandle progress) throws IOException {
        progress.start();
        progress.progress(Bundle.MSG_Creating());
        try {
            ProjectCreator.Request request = step.request();
            Path source = ProjectCreator.create(request);
            File folder = request.folder().toFile();
            FileObject project = FileUtil.toFileObject(FileUtil.normalizeFile(folder));
            project.refresh();
            Set<FileObject> open = new LinkedHashSet<>();
            open.add(project);
            if (source != null) {
                open.add(FileUtil.toFileObject(FileUtil.normalizeFile(source.toFile())));
            }
            ProjectChooser.setProjectsFolder(folder.getParentFile());
            return open;
        } catch (IOException ex) {
            throw Exceptions.attachLocalizedMessage(ex, ex.getMessage());
        } finally {
            progress.finish();
        }
    }

    @Override
    public Set<?> instantiate() throws IOException {
        throw new AssertionError("The platform calls the method with the progress");
    }

    @Override
    public WizardDescriptor.Panel<WizardDescriptor> current() {
        return step;
    }

    @Override
    public String name() {
        return Bundle.CTL_SetupStep();
    }

    @Override
    public boolean hasNext() {
        return false;
    }

    @Override
    public boolean hasPrevious() {
        return false;
    }

    @Override
    public void nextPanel() {
        throw new NoSuchElementException();
    }

    @Override
    public void previousPanel() {
        throw new NoSuchElementException();
    }

    @Override
    public void addChangeListener(ChangeListener listener) {
        // a single step
    }

    @Override
    public void removeChangeListener(ChangeListener listener) {
    }
}
