package io.github.chris2011.netbeans.plugins.nbpio.project;

import java.awt.Image;
import javax.swing.Action;
import org.netbeans.api.project.Project;
import org.netbeans.spi.project.ActionProvider;
import org.netbeans.spi.project.ui.LogicalViewProvider;
import org.netbeans.spi.project.ui.support.CommonProjectActions;
import org.netbeans.spi.project.ui.support.ProjectSensitiveActions;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataFolder;
import org.openide.nodes.FilterNode;
import org.openide.nodes.Node;
import org.openide.util.ImageUtilities;
import org.openide.util.NbBundle.Messages;
import org.openide.util.lookup.Lookups;
import org.openide.util.lookup.ProxyLookup;

/** The files of the project, without what PlatformIO builds. */
@Messages({
    "ACT_Build=Build",
    "ACT_Rebuild=Clean and Build",
    "ACT_Clean=Clean",
    "ACT_Upload=Upload to Board"
})
final class PlatformIoLogicalView implements LogicalViewProvider {

    private final Project project;

    PlatformIoLogicalView(Project project) {
        this.project = project;
    }

    @Override
    public Node createLogicalView() {
        return new RootNode(project, DataFolder.findFolder(project.getProjectDirectory()));
    }

    @Override
    public Node findPath(Node root, Object target) {
        FileObject file = target instanceof FileObject f ? f : null;
        if (file == null || !FileUtil.isParentOf(project.getProjectDirectory(), file)) {
            return null;
        }
        Node node = root;
        for (String name : FileUtil.getRelativePath(project.getProjectDirectory(), file).split("/")) {
            Node next = null;
            for (Node child : node.getChildren().getNodes(true)) {
                FileObject childFile = child.getLookup().lookup(FileObject.class);
                if (childFile != null && childFile.getNameExt().equals(name)) {
                    next = child;
                }
            }
            if (next == null) {
                return null;
            }
            node = next;
        }
        return node;
    }

    private static final class RootNode extends FilterNode {

        private final Project project;

        RootNode(Project project, DataFolder folder) {
            super(folder.getNodeDelegate(),
                    folder.createNodeChildren(data -> !".pio".equals(data.getPrimaryFile().getNameExt())),
                    new ProxyLookup(Lookups.singleton(project), folder.getNodeDelegate().getLookup()));
            this.project = project;
        }

        @Override
        public Image getIcon(int type) {
            return ImageUtilities.loadImage(PlatformIoProject.ICON);
        }

        @Override
        public Image getOpenedIcon(int type) {
            return getIcon(type);
        }

        @Override
        public String getShortDescription() {
            return FileUtil.getFileDisplayName(project.getProjectDirectory());
        }

        /** The folder is the project: not renamed or deleted while it is open. */
        @Override
        public boolean canRename() {
            return false;
        }

        @Override
        public boolean canDestroy() {
            return false;
        }

        @Override
        public Action[] getActions(boolean context) {
            return new Action[] {
                CommonProjectActions.newFileAction(),
                null,
                command(ActionProvider.COMMAND_BUILD, Bundle.ACT_Build()),
                command(ActionProvider.COMMAND_REBUILD, Bundle.ACT_Rebuild()),
                command(ActionProvider.COMMAND_CLEAN, Bundle.ACT_Clean()),
                command(ActionProvider.COMMAND_RUN, Bundle.ACT_Upload()),
                null,
                CommonProjectActions.setAsMainProjectAction(),
                CommonProjectActions.closeProjectAction()
            };
        }

        private static Action command(String command, String name) {
            return ProjectSensitiveActions.projectCommandAction(command, name, null);
        }
    }
}
