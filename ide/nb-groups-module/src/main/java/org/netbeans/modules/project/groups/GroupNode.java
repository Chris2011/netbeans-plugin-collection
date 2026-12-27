package org.netbeans.modules.project.groups;

import java.awt.Image;
import javax.swing.Action;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.Children;
import org.openide.util.ImageUtilities;
import org.openide.util.lookup.Lookups;

/**
 *
 * @author clenz
 */
public final class GroupNode extends AbstractNode {

    private final String groupName;

    public GroupNode(String groupName) {
        super(Children.create(new ProjectChildFactory(groupName), true), Lookups.fixed(groupName));
        this.groupName = groupName;
        setName(groupName);
        setShortDescription("Projektgruppe: " + groupName);
    }

    @Override
    public Action[] getActions(boolean context) {
        return new Action[]{
            GroupActions.openGroupAction(groupName),
            GroupActions.addToWorkspaceAction(groupName),
            null,
            GroupActions.addOpenProjectsToGroupAction(groupName),
            GroupActions.addProjectToGroupAction(groupName),
            null,
            GroupActions.deleteGroupAction(groupName)
        };
    }

    public String getGroupName() {
        return groupName;
    }

    @Override
    public Image getIcon(int type) {
        // Use folder icon for groups
        return ImageUtilities.loadImage("org/openide/loaders/defaultFolder.gif", true);
    }

    @Override
    public Image getOpenedIcon(int type) {
        // Use opened folder icon for expanded groups
        return ImageUtilities.loadImage("org/openide/loaders/defaultFolderOpen.gif", true);
    }

    @Override
    public String getDisplayName() {
        int n = JsonGroupStorage.getInstance().getProjects(groupName).size();
        return groupName + " (" + n + ")";
    }
}
