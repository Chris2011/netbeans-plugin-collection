package io.github.chris2011.netbeans.plugins.nbsshfs.project;

import io.github.chris2011.netbeans.plugins.nbsshfs.icons.RemoteIcons;
import io.github.chris2011.netbeans.plugins.nbsshfs.internal.PathUtils;
import java.beans.PropertyChangeListener;
import java.beans.PropertyChangeSupport;
import javax.swing.Icon;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ProjectInformation;
import org.netbeans.spi.project.ActionProvider;
import org.netbeans.spi.project.ui.LogicalViewProvider;
import org.openide.filesystems.FileObject;
import org.openide.util.ImageUtilities;
import org.openide.util.Lookup;
import org.openide.util.lookup.Lookups;

public final class RemoteProject implements Project {

    public static final String TYPE_NAME = "io-github-chris2011-netbeans-plugins-nbsshfs";

    private final FileObject projectDir;
    private final String     remotePath;
    private final String     username;
    private final String     host;
    private final Lookup     lookup;

    public RemoteProject(FileObject projectDir, String remotePath, String username, String host) {
        this.projectDir = projectDir;
        this.remotePath = remotePath;
        this.username   = username;
        this.host       = host;
        this.lookup = Lookups.fixed(
                this,
                new ProjectInfo(),
                new RemoteProjectLogicalView(this),
                new RemoteProjectActionProvider(this));
    }

    @Override public FileObject getProjectDirectory() { return projectDir; }
    public String getRemotePath()                     { return remotePath; }
    public String getUsername()                       { return username; }
    public String getHost()                           { return host; }
    @Override public Lookup getLookup()               { return lookup; }

    public String folderName() { return PathUtils.lastName(remotePath); }

    // -------------------------------------------------------------------------

    private final class ProjectInfo implements ProjectInformation {

        private final PropertyChangeSupport pcs = new PropertyChangeSupport(this);

        @Override public String getName()        { return folderName() + " (" + username + "@" + host + ")"; }
        @Override public String getDisplayName() { return getName(); }
        @Override public Project getProject()    { return RemoteProject.this; }

        @Override
        public Icon getIcon() {
            return ImageUtilities.image2Icon(RemoteIcons.getProjectIcon());
        }

        @Override public void addPropertyChangeListener(PropertyChangeListener l)    { pcs.addPropertyChangeListener(l); }
        @Override public void removePropertyChangeListener(PropertyChangeListener l) { pcs.removePropertyChangeListener(l); }
    }
}
