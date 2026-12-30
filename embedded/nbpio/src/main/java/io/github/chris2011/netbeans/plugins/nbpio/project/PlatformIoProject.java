package io.github.chris2011.netbeans.plugins.nbpio.project;

import java.beans.PropertyChangeListener;
import javax.swing.Icon;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ProjectInformation;
import org.openide.filesystems.FileObject;
import org.openide.util.ImageUtilities;
import org.openide.util.Lookup;
import org.openide.util.lookup.Lookups;

/** A PlatformIO project: a folder with a platformio.ini. */
final class PlatformIoProject implements Project, ProjectInformation {

    static final String ICON = "io/github/chris2011/netbeans/plugins/nbpio/nbpio.png";

    private final FileObject folder;
    private final Lookup lookup;

    PlatformIoProject(FileObject folder) {
        this.folder = folder;
        lookup = Lookups.fixed(this, new PlatformIoActions(folder), new PlatformIoLogicalView(this));
    }

    static Icon icon() {
        return ImageUtilities.loadImageIcon(ICON, false);
    }

    @Override
    public FileObject getProjectDirectory() {
        return folder;
    }

    @Override
    public Lookup getLookup() {
        return lookup;
    }

    @Override
    public String getName() {
        return folder.getNameExt();
    }

    @Override
    public String getDisplayName() {
        return folder.getNameExt();
    }

    @Override
    public Icon getIcon() {
        return icon();
    }

    @Override
    public Project getProject() {
        return this;
    }

    @Override
    public void addPropertyChangeListener(PropertyChangeListener listener) {
        // name and icon never change
    }

    @Override
    public void removePropertyChangeListener(PropertyChangeListener listener) {
    }
}
