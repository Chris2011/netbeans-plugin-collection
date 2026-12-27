package io.github.chris2011.netbeans.plugins.nbsshfs.project;

import io.github.chris2011.netbeans.plugins.nbsshfs.icons.RemoteIcons;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ProjectManager;
import org.netbeans.spi.project.ProjectFactory;
import org.netbeans.spi.project.ProjectFactory2;
import org.netbeans.spi.project.ProjectState;
import org.openide.filesystems.FileObject;
import org.openide.util.ImageUtilities;
import org.openide.util.lookup.ServiceProvider;
import org.openide.util.lookup.ServiceProviders;

@ServiceProviders(value = {
    @ServiceProvider(service = ProjectFactory.class),
    @ServiceProvider(service = ProjectFactory2.class)
})
public final class RemoteProjectFactory implements ProjectFactory, ProjectFactory2 {

    private static final Map<String, RemoteProject> registry = new ConcurrentHashMap<>();

    public static void register(RemoteProject p) {
        registry.put(p.getProjectDirectory().getPath(), p);
    }

    public static void unregister(RemoteProject p) {
        registry.remove(p.getProjectDirectory().getPath());
    }

    @Override
    public boolean isProject(FileObject fo) {
        return fo != null && registry.containsKey(fo.getPath());
    }

    @Override
    public Project loadProject(FileObject fo, ProjectState state) throws IOException {
        return fo == null ? null : registry.get(fo.getPath());
    }

    @Override
    public void saveProject(Project project) throws IOException {}

    @Override
    public ProjectManager.Result isProject2(FileObject fo) {
        if (!isProject(fo)) return null;
        return new ProjectManager.Result(ImageUtilities.image2Icon(RemoteIcons.getProjectIcon()));
    }
}
