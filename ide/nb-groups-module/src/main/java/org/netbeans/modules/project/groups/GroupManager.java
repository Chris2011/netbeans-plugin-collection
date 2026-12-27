package org.netbeans.modules.project.groups;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ProjectManager;
import org.netbeans.api.project.ui.OpenProjects;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.Exceptions;

/**
 *
 * @author clenz
 */
public final class GroupManager {

    private static final JsonGroupStorage STORAGE = JsonGroupStorage.getInstance();

    private GroupManager() {
    }

    public static List<String> listGroups() {
        return STORAGE.listGroups();
    }

    public static int countGroups() {
        return STORAGE.listGroups().size();
    }

    public static void createGroup(String name) {
        STORAGE.addGroup(name);
    }

    public static void deleteGroup(String name) {
        STORAGE.deleteGroup(name);
    }

    public static void addProjectTo(String group, File dir) {
        if (group == null || dir == null) {
            return;
        }
        STORAGE.addProject(group, dir.toPath());
    }

    public static void removeProjectFrom(String group, File dir) {
        if (group == null || dir == null) {
            return;
        }
        STORAGE.removeProject(group, dir.toPath());
    }

    public static void openGroup(String group) {
        // Run in background thread to avoid freezing the UI
        org.openide.util.RequestProcessor.getDefault().post(() -> {
            List<Path> paths = STORAGE.getProjects(group);
            List<Project> toOpen = new ArrayList<>();
            for (Path p : paths) {
                try {
                    FileObject fo = FileUtil.toFileObject(p.toFile());
                    if (fo != null) {
                        Project prj = ProjectManager.getDefault().findProject(fo);
                        if (prj != null) {
                            toOpen.add(prj);
                        }
                    }
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }

            // Execute open/close operations on EDT
            java.awt.EventQueue.invokeLater(() -> {
                OpenProjects op = OpenProjects.getDefault();
                Project[] current = op.getOpenProjects();
                if (current.length > 0) {
                    op.close(current);
                }
                if (!toOpen.isEmpty()) {
                    op.open(toOpen.toArray(new Project[0]), false);
                }
            });
        });
    }

    public static void addToWorkspace(String group) {
        // Run in background thread to avoid freezing the UI
        org.openide.util.RequestProcessor.getDefault().post(() -> {
            List<Path> paths = STORAGE.getProjects(group);
            List<Project> toOpen = new ArrayList<>();
            for (Path p : paths) {
                try {
                    FileObject fo = FileUtil.toFileObject(p.toFile());
                    if (fo != null) {
                        Project prj = ProjectManager.getDefault().findProject(fo);
                        if (prj != null) {
                            toOpen.add(prj);
                        }
                    }
                } catch (IOException ex) {
                    Exceptions.printStackTrace(ex);
                }
            }

            // Execute open operation on EDT
            if (!toOpen.isEmpty()) {
                java.awt.EventQueue.invokeLater(() -> {
                    OpenProjects.getDefault().open(toOpen.toArray(new Project[0]), false);
                });
            }
        });
    }
}
