package io.github.chris2011.netbeans.plugins.nbsshfs.project;

import io.github.chris2011.netbeans.plugins.nbsshfs.tree.LazyFolderLoadingChildren;
import org.netbeans.spi.project.ui.LogicalViewProvider;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.Children;
import org.openide.nodes.Node;

class RemoteProjectLogicalView implements LogicalViewProvider {

    private final RemoteProject project;

    RemoteProjectLogicalView(RemoteProject project) {
        this.project = project;
    }

    @Override
    public Node createLogicalView() {
        Node contentNode = new AbstractNode(
                Children.create(new LazyFolderLoadingChildren(project.getRemotePath()), true));
        contentNode.setDisplayName(project.getProjectDirectory().getName());
        try {
            return new RemoteProjectNode(contentNode, project);
        } catch (Exception ex) {
            return new AbstractNode(Children.LEAF);
        }
    }

    @Override
    public Node findPath(Node node, Object target) { return null; }
}
