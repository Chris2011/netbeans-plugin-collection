package org.netbeans.modules.project.groups;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import org.openide.nodes.ChildFactory;
import org.openide.nodes.Node;

final class ProjectChildFactory extends ChildFactory<File> {

    private final String groupName;

    public ProjectChildFactory(String groupName) {
        this.groupName = groupName;
    }

    @Override
    protected boolean createKeys(List<File> toPopulate) {
        List<Path> paths = JsonGroupStorage.getInstance().getProjects(groupName);
        for (Path p : paths) {
            toPopulate.add(p.toFile());
        }
        return true;
    }

    @Override
    protected Node createNodeForKey(File key) {
        return new ProjectNode(groupName, key);
    }
}
