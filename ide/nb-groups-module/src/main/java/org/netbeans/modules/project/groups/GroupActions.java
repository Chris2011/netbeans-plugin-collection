package org.netbeans.modules.project.groups;

import java.awt.event.ActionEvent;
import java.io.File;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JFileChooser;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ProjectManager;
import org.netbeans.api.project.ProjectUtils;
import org.netbeans.api.project.ui.OpenProjects;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.NotificationDisplayer;
import org.openide.filesystems.FileUtil;
import org.openide.util.ImageUtilities;
import org.openide.util.NbBundle;
import org.openide.windows.WindowManager;

@NbBundle.Messages({
    "ACTION_NewGroup=Neue Gruppe",
    "ACTION_DeleteGroup=Gruppe löschen",
    "ACTION_OpenGroup=Gruppe öffnen (Workspace leeren)",
    "ACTION_AddToWorkspace=Zu Workspace hinzufügen",
    "ACTION_AddOpenProjects=Offene Projekte hinzufügen",
    "ACTION_AddProject=Projekt hinzufügen...",
    "ACTION_RemoveProject=Aus Gruppe entfernen",
    "ACTION_OpenProject=Projekt öffnen",
    "DIALOG_NewGroupTitle=Neue Gruppe erstellen",
    "DIALOG_NewGroupMessage=Name der neuen Gruppe:",
    "DIALOG_DeleteConfirm=Möchten Sie die Gruppe \"{0}\" wirklich löschen?",
    "DIALOG_DeleteTitle=Gruppe löschen",
    "DIALOG_AddProjectTitle=Projekt auswählen",
    "ERROR_NoProjectSelected=Kein Projekt ausgewählt",
    "ERROR_InvalidDirectory=Ungültiges Projektverzeichnis",
    "NOTIFICATION_ProjectAddedToGroup=Projekt \"{0}\" wurde zur Gruppe \"{1}\" hinzugefügt",
    "NOTIFICATION_ProjectsAddedToGroup={0} Projekte wurden zur Gruppe \"{1}\" hinzugefügt"
})
public final class GroupActions {

    private GroupActions() {
    }

    public static Action createNewGroupAction() {
        return new AbstractAction(Bundle.ACTION_NewGroup()) {
            @Override
            public void actionPerformed(ActionEvent e) {
                NotifyDescriptor.InputLine input = new NotifyDescriptor.InputLine(
                    Bundle.DIALOG_NewGroupMessage(),
                    Bundle.DIALOG_NewGroupTitle()
                );
                if (DialogDisplayer.getDefault().notify(input) == NotifyDescriptor.OK_OPTION) {
                    String name = input.getInputText();
                    if (name != null && !name.trim().isEmpty()) {
                        GroupManager.createGroup(name.trim());
                        refreshGroupsView();
                    }
                }
            }
        };
    }

    public static Action deleteGroupAction(String groupName) {
        return new AbstractAction(Bundle.ACTION_DeleteGroup()) {
            @Override
            public void actionPerformed(ActionEvent e) {
                NotifyDescriptor.Confirmation confirm = new NotifyDescriptor.Confirmation(
                    Bundle.DIALOG_DeleteConfirm(groupName),
                    Bundle.DIALOG_DeleteTitle(),
                    NotifyDescriptor.YES_NO_OPTION
                );
                if (DialogDisplayer.getDefault().notify(confirm) == NotifyDescriptor.YES_OPTION) {
                    GroupManager.deleteGroup(groupName);
                    refreshGroupsView();
                }
            }
        };
    }

    public static Action openGroupAction(String groupName) {
        return new AbstractAction(Bundle.ACTION_OpenGroup()) {
            @Override
            public void actionPerformed(ActionEvent e) {
                GroupManager.openGroup(groupName);
            }
        };
    }

    public static Action addToWorkspaceAction(String groupName) {
        return new AbstractAction(Bundle.ACTION_AddToWorkspace()) {
            @Override
            public void actionPerformed(ActionEvent e) {
                GroupManager.addToWorkspace(groupName);
            }
        };
    }

    public static Action addOpenProjectsToGroupAction(String groupName) {
        return new AbstractAction(Bundle.ACTION_AddOpenProjects()) {
            @Override
            public void actionPerformed(ActionEvent e) {
                Project[] openProjects = OpenProjects.getDefault().getOpenProjects();
                int count = 0;
                for (Project p : openProjects) {
                    File projectDir = FileUtil.toFile(p.getProjectDirectory());
                    if (projectDir != null) {
                        GroupManager.addProjectTo(groupName, projectDir);
                        count++;
                    }
                }
                refreshGroupsView(groupName);

                // Show notification
                if (count > 0) {
                    String message;
                    if (count == 1) {
                        String projectName = ProjectUtils.getInformation(openProjects[0]).getDisplayName();
                        message = Bundle.NOTIFICATION_ProjectAddedToGroup(projectName, groupName);
                    } else {
                        message = Bundle.NOTIFICATION_ProjectsAddedToGroup(count, groupName);
                    }

                    NotificationDisplayer.getDefault().notify(
                        "Projekte hinzugefügt",
                        ImageUtilities.loadImageIcon("org/openide/loaders/defaultFolder.gif", true),
                        message,
                        null,
                        NotificationDisplayer.Priority.NORMAL
                    );
                }
            }
        };
    }

    public static Action addProjectToGroupAction(String groupName) {
        return new AbstractAction(Bundle.ACTION_AddProject()) {
            @Override
            public void actionPerformed(ActionEvent e) {
                JFileChooser chooser = new JFileChooser();
                chooser.setDialogTitle(Bundle.DIALOG_AddProjectTitle());
                chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);

                if (chooser.showOpenDialog(WindowManager.getDefault().getMainWindow()) == JFileChooser.APPROVE_OPTION) {
                    File selectedDir = chooser.getSelectedFile();
                    if (selectedDir != null && selectedDir.isDirectory()) {
                        GroupManager.addProjectTo(groupName, selectedDir);
                        refreshGroupsView(groupName);

                        // Show notification
                        String projectName = selectedDir.getName();
                        try {
                            Project p = ProjectManager.getDefault().findProject(FileUtil.toFileObject(selectedDir));
                            if (p != null) {
                                projectName = ProjectUtils.getInformation(p).getDisplayName();
                            }
                        } catch (Exception ex) {
                            // Use directory name as fallback
                        }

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
        };
    }

    public static Action addProjectToGroupWithDialogAction() {
        return new AbstractAction(Bundle.ACTION_AddProject()) {
            @Override
            public void actionPerformed(ActionEvent e) {
                AddProjectPanel panel = new AddProjectPanel();
                NotifyDescriptor descriptor = new NotifyDescriptor(
                    panel,
                    "Projekte zu Gruppe hinzufügen",
                    NotifyDescriptor.OK_CANCEL_OPTION,
                    NotifyDescriptor.PLAIN_MESSAGE,
                    null,
                    null
                );

                if (DialogDisplayer.getDefault().notify(descriptor) == NotifyDescriptor.OK_OPTION) {
                    String groupName = panel.getSelectedGroup();
                    if (groupName != null && !groupName.trim().isEmpty()) {
                        groupName = groupName.trim();

                        // Create group if it doesn't exist
                        java.util.List<String> groups = GroupManager.listGroups();
                        if (!groups.contains(groupName)) {
                            GroupManager.createGroup(groupName);
                        }

                        // Add all selected projects
                        java.util.List<File> selectedProjects = panel.getSelectedProjects();
                        for (File projectDir : selectedProjects) {
                            GroupManager.addProjectTo(groupName, projectDir);
                        }

                        refreshGroupsView(groupName);

                        // Show notification
                        int count = selectedProjects.size();
                        if (count > 0) {
                            String message;
                            if (count == 1) {
                                String projectName = selectedProjects.get(0).getName();
                                try {
                                    Project p = ProjectManager.getDefault().findProject(
                                        FileUtil.toFileObject(selectedProjects.get(0)));
                                    if (p != null) {
                                        projectName = ProjectUtils.getInformation(p).getDisplayName();
                                    }
                                } catch (Exception ex) {
                                    // Use directory name as fallback
                                }
                                message = Bundle.NOTIFICATION_ProjectAddedToGroup(projectName, groupName);
                            } else {
                                message = Bundle.NOTIFICATION_ProjectsAddedToGroup(count, groupName);
                            }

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
            }
        };
    }

    public static Action removeProjectFromGroupAction(String groupName, File projectDir) {
        return new AbstractAction(Bundle.ACTION_RemoveProject()) {
            @Override
            public void actionPerformed(ActionEvent e) {
                GroupManager.removeProjectFrom(groupName, projectDir);
                refreshGroupsView();
            }
        };
    }

    public static Action openProjectAction(Project project) {
        return new AbstractAction(Bundle.ACTION_OpenProject()) {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (project != null) {
                    OpenProjects.getDefault().open(new Project[]{project}, false);
                }
            }

            @Override
            public boolean isEnabled() {
                return project != null;
            }
        };
    }

    public static void refreshGroupsView() {
        refreshGroupsView(null);
    }

    public static void refreshGroupsView(String groupToKeepExpanded) {
        WindowManager.getDefault().invokeWhenUIReady(() -> {
            ProjectGroupsTopComponent tc = (ProjectGroupsTopComponent) WindowManager.getDefault()
                .findTopComponent("ProjectGroupsTopComponent");
            if (tc != null) {
                if (tc.isOpened()) {
                    tc.refresh(groupToKeepExpanded);
                }
            }
        });
    }
}
