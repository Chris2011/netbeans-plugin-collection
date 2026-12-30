package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.project.csharp.nodes.DependenciesNode;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.project.ProjectDependencyParser;
import java.awt.Image;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.Action;
import org.netbeans.api.annotations.common.StaticResource;
import org.openide.filesystems.FileChangeAdapter;
import org.openide.filesystems.FileChangeListener;
import org.openide.filesystems.FileEvent;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.ChildFactory;
import org.openide.nodes.Children;
import org.openide.nodes.Node;
import org.openide.util.ImageUtilities;
import org.openide.util.NbBundle.Messages;

/** The categories Frameworks, Packages and Projects, each with its dependencies. Follows changes of the project file. */
@Messages({
    "LBL_Frameworks=Frameworks",
    "LBL_Packages=Packages",
    "LBL_Projects=Projects",
    "ACT_Remove=Remove"
})
class DependenciesChildFactory extends ChildFactory<DependenciesChildFactory.Category> {

    @StaticResource
    private static final String PACKAGE_ICON = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/package.svg";
    @StaticResource
    private static final String PROJECT_ICON = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/proj.svg";
    @StaticResource
    private static final String FRAMEWORK_ICON = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/framework.svg";

    /** @param removal what {@code dotnet remove <project>} needs, empty when the CLI cannot remove it */
    record Dependency(String name, String description, String icon, List<String> removal) {
    }

    record Category(String name, String icon, List<Dependency> entries) {
    }

    private final FileObject projectFile;
    private final FileChangeListener changes = new FileChangeAdapter() {
        @Override
        public void fileChanged(FileEvent event) {
            refresh(false);
        }
    };

    DependenciesChildFactory(FileObject projectFile) {
        this.projectFile = projectFile;
        if (projectFile != null) {
            projectFile.addFileChangeListener(FileUtil.weakFileChangeListener(changes, projectFile));
        }
    }

    @Override
    protected boolean createKeys(List<Category> keys) {
        if (projectFile == null || !projectFile.isValid()) {
            return true;
        }
        ProjectDependencyParser.ProjectDependencies all = ProjectDependencyParser.parseDependencies(projectFile);
        add(keys, Bundle.LBL_Frameworks(), FRAMEWORK_ICON, all.getFrameworkReferences().stream()
                .map(f -> new Dependency(f.getName(), "Framework Reference: " + f.getName(), FRAMEWORK_ICON, List.of())));
        add(keys, Bundle.LBL_Packages(), PACKAGE_ICON, all.getPackageReferences().stream()
                .map(p -> new Dependency(p.toString(), "NuGet Package: " + p.getName(), PACKAGE_ICON, List.of("package", p.getName()))));
        add(keys, Bundle.LBL_Projects(), PROJECT_ICON, all.getProjectReferences().stream()
                .map(p -> new Dependency(p.getName(), "Project Reference: " + p.getPath(), PROJECT_ICON, List.of("reference", p.getPath()))));
        return true;
    }

    private static void add(List<Category> keys, String name, String icon, Stream<Dependency> entries) {
        List<Dependency> sorted = entries.sorted(Comparator.comparing(Dependency::name, String.CASE_INSENSITIVE_ORDER)).toList();
        if (!sorted.isEmpty()) {
            keys.add(new Category(name, icon, sorted));
        }
    }

    @Override
    protected Node createNodeForKey(Category category) {
        return new IconNode(category.name(), null, category.icon(), Children.create(new ChildFactory<Dependency>() {
            @Override
            protected boolean createKeys(List<Dependency> keys) {
                return keys.addAll(category.entries());
            }

            @Override
            protected Node createNodeForKey(Dependency d) {
                return new IconNode(d.name(), d.description(), d.icon(), Children.LEAF, d.removal().isEmpty() ? new Action[0]
                        : new Action[] {DependenciesNode.action(Bundle.ACT_Remove(),
                                () -> DependenciesNode.dotnet(projectFile, Bundle.ACT_Remove(), "remove", d.removal()))});
            }
        }, true));
    }

    private static final class IconNode extends AbstractNode {

        private final String icon;
        private final Action[] actions;

        IconNode(String name, String description, String icon, Children children, Action... actions) {
            super(children);
            this.icon = icon;
            this.actions = actions;
            setDisplayName(name);
            setShortDescription(description);
        }

        @Override
        public Image getIcon(int type) {
            return ImageUtilities.loadImage(icon, true);
        }

        @Override
        public Image getOpenedIcon(int type) {
            return getIcon(type);
        }

        @Override
        public Action[] getActions(boolean context) {
            return actions;
        }
    }
}
