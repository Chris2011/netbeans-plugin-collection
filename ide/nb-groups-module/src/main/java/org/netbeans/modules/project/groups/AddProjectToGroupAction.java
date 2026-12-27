package org.netbeans.modules.project.groups;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ProjectUtils;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.awt.NotificationDisplayer;
import org.openide.filesystems.FileUtil;
import org.openide.util.ContextAwareAction;
import org.openide.util.ImageUtilities;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.actions.Presenter;

@ActionID(
    category = "Project",
    id = "org.netbeans.modules.project.groups.AddProjectToGroupAction"
)
@ActionRegistration(
    displayName = "#CTL_AddProjectToGroupAction",
    lazy = false
)
@ActionReferences({
    @ActionReference(path = "Projects/Actions", position = 1000)
})
@Messages({
    "CTL_AddProjectToGroupAction=Zu Gruppe hinzufügen",
    "CTL_NewGroupItem=Neue Gruppe...",
    "DIALOG_NewGroupForProject=Name der neuen Gruppe:",
    "DIALOG_NewGroupForProjectTitle=Neue Gruppe erstellen",
//    "NOTIFICATION_ProjectAddedToGroup=Projekt \"{0}\" wurde zur Gruppe \"{1}\" hinzugefügt"
})
public final class AddProjectToGroupAction extends AbstractAction implements ActionListener, Presenter.Popup, ContextAwareAction {

    private final Project project;

    public AddProjectToGroupAction() {
        this(null);
    }

    public AddProjectToGroupAction(Project project) {
        this.project = project;
        putValue(NAME, Bundle.CTL_AddProjectToGroupAction());
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        // Not used, we use the popup menu
    }

    @Override
    public Action createContextAwareInstance(Lookup context) {
        Project p = context.lookup(Project.class);
        return new AddProjectToGroupAction(p);
    }

    @Override
    public JMenuItem getPopupPresenter() {
        JMenu menu = new JMenu(Bundle.CTL_AddProjectToGroupAction());

        // Add existing groups
        List<String> groups = GroupManager.listGroups();
        for (String group : groups) {
            JMenuItem item = new JMenuItem(group);
            item.addActionListener(evt -> addToGroup(group));
            menu.add(item);
        }

        // Add separator if there are groups
        if (!groups.isEmpty()) {
            menu.addSeparator();
        }

        // Add "New Group..." option
        JMenuItem newGroupItem = new JMenuItem(Bundle.CTL_NewGroupItem());
        newGroupItem.addActionListener(evt -> createNewGroupAndAdd());
        menu.add(newGroupItem);

        return menu;
    }

    private void addToGroup(String groupName) {
        if (project != null) {
            File projectDir = FileUtil.toFile(project.getProjectDirectory());
            if (projectDir != null) {
                GroupManager.addProjectTo(groupName, projectDir);
                GroupActions.refreshGroupsView(groupName);

                // Show notification
                String projectName = ProjectUtils.getInformation(project).getDisplayName();
                String message = Bundle.NOTIFICATION_ProjectAddedToGroup(projectName, groupName);
                NotificationDisplayer.getDefault().notify(
                    "Projekt hinzugefügt",
                    ImageUtilities.loadImageIcon("org/openide/loaders/defaultFolder.gif", true),
                    message,
                    null,
                    NotificationDisplayer.Priority.NORMAL
                );
            }
        }
    }

    private void createNewGroupAndAdd() {
        AddToGroupDialog panel = new AddToGroupDialog();
        NotifyDescriptor descriptor = new NotifyDescriptor(
            panel,
            Bundle.DIALOG_NewGroupForProjectTitle(),
            NotifyDescriptor.OK_CANCEL_OPTION,
            NotifyDescriptor.PLAIN_MESSAGE,
            null,
            null
        );

        if (DialogDisplayer.getDefault().notify(descriptor) == NotifyDescriptor.OK_OPTION) {
            String groupName = panel.getGroupName();
            if (groupName != null && !groupName.trim().isEmpty()) {
                groupName = groupName.trim();

                // Create group if it doesn't exist or if creating new
                if (panel.isCreatingNewGroup()) {
                    List<String> groups = GroupManager.listGroups();
                    if (!groups.contains(groupName)) {
                        GroupManager.createGroup(groupName);
                    }
                }

                // Add project to group
                addToGroup(groupName);
            }
        }
    }
}
