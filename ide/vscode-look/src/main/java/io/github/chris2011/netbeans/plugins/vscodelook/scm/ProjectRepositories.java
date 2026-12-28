package io.github.chris2011.netbeans.plugins.vscodelook.scm;

import io.github.chris2011.netbeans.plugins.vscodelook.project.ProjectScope;
import java.awt.EventQueue;
import java.io.File;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.swing.event.ChangeListener;
import org.netbeans.api.project.Project;
import org.openide.filesystems.FileUtil;
import org.openide.util.ChangeSupport;

/** The repositories of the projects of a window, and which of their folders have uncommitted changes. */
public final class ProjectRepositories {

    private static final ChangeSupport CHANGES = new ChangeSupport(ProjectRepositories.class);

    private ProjectRepositories() {
    }

    static Set<File> of(ProjectScope scope) {
        Set<File> out = new LinkedHashSet<>();
        for (Project p : scope.projects()) {
            File dir = FileUtil.toFile(p.getProjectDirectory());
            File root = dir == null ? null : GitChanges.repositoryRoot(dir);
            if (root != null) {
                out.add(root);
            }
        }
        return out;
    }

    /**
     * The folders with an uncommitted change in them, as Source Control read them last. Those still being read are missing;
     * the listeners hear when they are known.
     */
    public static Set<File> changedFolders(ProjectScope scope) {
        Collection<GitChanges.State> known = ScmView.known(scope);
        if (known == null) { // Source Control was not shown yet: it starts reading
            EventQueue.invokeLater(() -> ScmView.of(scope));
            return Set.of();
        }
        return changedFolders(known);
    }

    static Set<File> changedFolders(Collection<GitChanges.State> states) {
        Set<File> out = new HashSet<>();
        for (GitChanges.State s : states) {
            for (Collection<GitChanges.Entry> entries : List.of(s.staged, s.changes)) {
                for (GitChanges.Entry e : entries) {
                    File in = e.file.getParentFile();
                    while (in != null && out.add(in) && !in.equals(s.root)) {
                        in = in.getParentFile();
                    }
                }
            }
        }
        return out;
    }

    /** Hears, on the event thread, when the changes of a repository are different. */
    public static void addChangeListener(ChangeListener l) {
        CHANGES.addChangeListener(l);
    }

    public static void removeChangeListener(ChangeListener l) {
        CHANGES.removeChangeListener(l);
    }

    static void changed() {
        CHANGES.fireChange();
    }
}
