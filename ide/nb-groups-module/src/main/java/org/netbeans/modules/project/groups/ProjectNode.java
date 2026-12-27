package org.netbeans.modules.project.groups;

import java.awt.Image;
import java.io.File;
import java.io.IOException;
import javax.swing.Action;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ProjectManager;
import org.netbeans.api.project.ProjectUtils;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.Children;
import org.openide.util.Exceptions;
import org.openide.util.ImageUtilities;
import org.openide.util.lookup.Lookups;

public final class ProjectNode extends AbstractNode {

    private final File projectDir;
    private final String groupName;
    private Project project;

    public ProjectNode(String groupName, File projectDir) {
        super(Children.LEAF, Lookups.fixed(projectDir));
        this.groupName = groupName;
        this.projectDir = projectDir;
        setName(projectDir.getName());
        loadProject();
    }

    private void loadProject() {
        try {
            FileObject fo = FileUtil.toFileObject(projectDir);
            if (fo != null) {
                project = ProjectManager.getDefault().findProject(fo);
            }
        } catch (IOException ex) {
            Exceptions.printStackTrace(ex);
        }
    }

    @Override
    public String getDisplayName() {
        if (project != null) {
            String displayName = ProjectUtils.getInformation(project).getDisplayName();
            if (displayName != null && !displayName.isEmpty()) {
                return displayName;
            }
        }
        return projectDir.getName();
    }

    @Override
    public String getShortDescription() {
        return projectDir.getAbsolutePath();
    }

    @Override
    public Image getIcon(int type) {
        if (project != null) {
            return ImageUtilities.icon2Image(ProjectUtils.getInformation(project).getIcon());
        }
        return ImageUtilities.loadImage("org/netbeans/modules/project/ui/resources/projectTab.png", true);
    }

    @Override
    public Action[] getActions(boolean context) {
        return new Action[]{
            GroupActions.removeProjectFromGroupAction(groupName, projectDir),
            null,
            GroupActions.openProjectAction(project)
        };
    }

    public File getProjectDir() {
        return projectDir;
    }

    public String getGroupName() {
        return groupName;
    }

    public Project getProject() {
        return project;
    }
}
