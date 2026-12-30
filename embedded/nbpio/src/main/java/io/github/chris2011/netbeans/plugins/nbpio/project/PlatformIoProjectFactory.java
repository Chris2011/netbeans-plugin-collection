package io.github.chris2011.netbeans.plugins.nbpio.project;

import org.netbeans.api.project.Project;
import org.netbeans.api.project.ProjectManager;
import org.netbeans.spi.project.ProjectFactory;
import org.netbeans.spi.project.ProjectFactory2;
import org.netbeans.spi.project.ProjectState;
import org.openide.filesystems.FileObject;
import org.openide.util.lookup.ServiceProvider;

/** Every folder with a platformio.ini is a project. */
@ServiceProvider(service = ProjectFactory.class)
public final class PlatformIoProjectFactory implements ProjectFactory2 {

    private static final String INI = "platformio.ini";

    @Override
    public boolean isProject(FileObject folder) {
        return folder.getFileObject(INI) != null;
    }

    @Override
    public ProjectManager.Result isProject2(FileObject folder) {
        return isProject(folder) ? new ProjectManager.Result(PlatformIoProject.icon()) : null;
    }

    @Override
    public Project loadProject(FileObject folder, ProjectState state) {
        return isProject(folder) ? new PlatformIoProject(folder) : null;
    }

    @Override
    public void saveProject(Project project) {
        // everything is in platformio.ini, which the user edits as a file
    }
}
