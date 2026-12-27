package org.netbeans.modules.project.groups;

import java.util.List;
import org.openide.nodes.ChildFactory;
import org.openide.nodes.Node;

/**
 *
 * @author clenz
 */
final class GroupsChildFactory extends ChildFactory<String> {
    @Override protected boolean createKeys(List<String> toPopulate) {
        toPopulate.addAll(GroupManager.listGroups());
        return true;
    }
    @Override protected Node createNodeForKey(String key) {
        return new GroupNode(key);
    }
}
