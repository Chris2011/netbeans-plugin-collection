package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.nuget;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.AbstractAction;
import javax.swing.Action;
import org.openide.filesystems.FileObject;
import org.openide.util.ImageUtilities;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;

/** The package manager as a tab in the editor area, one for each project or solution. In code: it only holds the form. */
public final class PackageManagerWindow extends TopComponent {

    private final FileObject target;

    private PackageManagerWindow(FileObject target, List<FileObject> projects) {
        this.target = target;
        PackageManagerPanel panel = new PackageManagerPanel();
        setLayout(new BorderLayout());
        add(panel, BorderLayout.CENTER);
        setName(NbBundle.getMessage(PackageManagerWindow.class, "PackageManagerWindow.title", target.getName()));
        setIcon(ImageUtilities.loadImage("io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/package.svg", true));
        panel.setProjects(projects);
    }

    /**
     * @param target the project or solution file, null when it is missing
     * @param projects the project files in it
     */
    public static Action action(Supplier<FileObject> target, Supplier<List<FileObject>> projects) {
        return new AbstractAction(NbBundle.getMessage(PackageManagerWindow.class, "PackageManagerWindow.action")) {
            @Override
            public void actionPerformed(ActionEvent e) {
                open(target.get(), projects.get());
            }

            @Override
            public boolean isEnabled() {
                return target.get() != null && !projects.get().isEmpty();
            }
        };
    }

    static void open(FileObject target, List<FileObject> projects) {
        PackageManagerWindow window = TopComponent.getRegistry().getOpened().stream()
                .filter(PackageManagerWindow.class::isInstance).map(PackageManagerWindow.class::cast)
                .filter(w -> w.target.equals(target)).findFirst().orElseGet(() -> new PackageManagerWindow(target, projects));
        window.open();
        window.requestActive();
    }

    @Override
    public int getPersistenceType() {
        return PERSISTENCE_NEVER;
    }

    @Override
    protected String preferredID() {
        return "DotnetPackageManager";
    }
}
