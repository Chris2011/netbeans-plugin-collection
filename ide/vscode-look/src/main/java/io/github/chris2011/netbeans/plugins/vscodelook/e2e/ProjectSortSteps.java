package io.github.chris2011.netbeans.plugins.vscodelook.e2e;

import io.github.chris2011.netbeans.plugins.vscodelook.explorer.ExplorerHeaderActions;
import io.github.chris2011.netbeans.plugins.vscodelook.project.OpenProjectAction;
import io.github.chris2011.netbeans.plugins.vscodelook.settings.Settings;
import io.github.chris2011.netbeans.plugins.vscodelook.sidebar.NodeTree;
import io.github.chris2011.netbeans.plugins.vscodelook.sidebar.SideBar;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ui.OpenProjects;
import org.openide.filesystems.FileUtil;
import org.openide.nodes.Node;

/** Sort By: Uncommitted Changes: a project moves up with its first change and back with the commit. */
final class ProjectSortSteps extends E2ESupport {

    Boolean uncommittedChanges() throws Exception {
        File parent = new File(projectB().getParentFile(), "sorting");
        List<Project> projects = new ArrayList<>();
        for (String name : new String[] {"sort-a", "sort-b", "sort-c"}) {
            File dir = new File(parent, name);
            Files.createDirectories(dir.toPath());
            Files.writeString(new File(dir, "pom.xml").toPath(), "<project xmlns=\"http://maven.apache.org/POM/4.0.0\">"
                    + "<modelVersion>4.0.0</modelVersion><groupId>e2e</groupId><artifactId>" + name + "</artifactId>"
                    + "<version>1</version><packaging>pom</packaging></project>");
            git(dir, "init", "-b", "main");
            commit(dir);
            FileUtil.refreshFor(dir);
            projects.add(OpenProjectAction.findProject(dir));
        }
        OpenProjects.getDefault().open(projects.toArray(new Project[0]), false);
        SideBar.show("explorer", false);
        Settings.prefs().put(ExplorerHeaderActions.SORT, "changes");
        try {
            StringBuilder bad = new StringBuilder();
            expect("sort-a sort-b sort-c", "all committed", bad);
            Files.writeString(new File(parent, "sort-c/new.txt").toPath(), "x");
            expect("sort-c sort-a sort-b", "a new file in c", bad);
            Files.writeString(new File(parent, "sort-b/new.txt").toPath(), "x");
            expect("sort-b sort-c sort-a", "one in b, too", bad);
            snapshot(org.openide.windows.WindowManager.getDefault().getMainWindow(), "sort-changes.png");
            commit(new File(parent, "sort-b"));
            expect("sort-c sort-a sort-b", "b committed", bad);
            if (bad.length() > 0) {
                throw new AssertionError(bad.toString());
            }
            return true;
        } finally {
            Settings.prefs().remove(ExplorerHeaderActions.SORT);
            OpenProjects.getDefault().close(projects.toArray(new Project[0]));
        }
    }

    private static void expect(String order, String when, StringBuilder bad) throws Exception {
        String is = waitForValue(() -> onEdt(ProjectSortSteps::shown), order::equals);
        if (!order.equals(is)) {
            bad.append(when).append(": ").append(is).append("; ");
        }
    }

    /** The projects of this step in the order of the tree. */
    private static String shown() {
        StringBuilder out = new StringBuilder();
        NodeTree tree = find(SideBar.viewFor("explorer"), NodeTree.class);
        for (Node n : tree.getExplorerManager().getRootContext().getChildren().getNodes(false)) {
            Project p = n.getLookup().lookup(Project.class);
            String name = p == null ? "" : p.getProjectDirectory().getName();
            if (name.startsWith("sort-")) {
                out.append(out.length() == 0 ? "" : " ").append(name);
            }
        }
        return out.toString();
    }

    private static void commit(File dir) throws Exception {
        git(dir, "add", ".");
        git(dir, "-c", "user.name=e2e", "-c", "user.email=e2e@example.invalid", "commit", "-m", "one");
    }

    private static void git(File dir, String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of("git"));
        command.addAll(List.of(args));
        Process p = new ProcessBuilder(command).directory(dir).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        if (p.waitFor() != 0) {
            throw new AssertionError("git " + String.join(" ", args));
        }
    }
}
