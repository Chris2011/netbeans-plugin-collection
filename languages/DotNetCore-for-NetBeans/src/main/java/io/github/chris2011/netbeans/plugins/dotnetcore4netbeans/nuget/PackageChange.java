package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.nuget;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.cli.DotnetRun;
import java.io.File;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.NbBundle;

/** A call of the .NET CLI that adds or removes a package. */
record PackageChange(FileObject project, List<String> arguments) {

    /** Also updates: the CLI replaces the version. */
    static PackageChange add(FileObject project, String id, String version) {
        return new PackageChange(project, List.of("add", path(project), "package", id, "--version", version));
    }

    static PackageChange remove(FileObject project, String id) {
        return new PackageChange(project, List.of("remove", path(project), "package", id));
    }

    /** Every project that has one of the packages gets the newest version. */
    static List<PackageChange> updates(List<FileObject> projects, List<NuGetPackage> newer) {
        return projects.stream().flatMap(project -> NuGetCli.installed(project).stream()
                .flatMap(has -> newer.stream().filter(p -> p.id().equalsIgnoreCase(has.id())))
                .map(p -> add(project, p.id(), p.latest()))).toList();
    }

    private static String path(FileObject project) {
        return FileUtil.toFile(project).getPath();
    }

    /**
     * One after the other: two at once would write the same files. Waits for the end, not for the event thread.
     *
     * @return false when one of them failed
     */
    static boolean run(List<PackageChange> changes) {
        boolean ok = true;
        try {
            for (PackageChange change : changes) {
                String title = NbBundle.getMessage(PackageChange.class, "PackageManagerPanel.title", change.project.getName());
                Integer exit = DotnetRun.start(title, new File(path(change.project)).getParentFile(), change.arguments).get();
                ok &= exit != null && exit == 0;
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            ok = false;
        } catch (ExecutionException | CancellationException ex) {
            Logger.getLogger(PackageChange.class.getName()).log(Level.INFO, null, ex);
            ok = false;
        }
        return ok;
    }
}
