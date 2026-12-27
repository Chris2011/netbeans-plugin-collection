package io.github.chris2011.netbeans.plugins.nbsshfs.project;

import io.github.chris2011.netbeans.plugins.nbsshfs.icons.RemoteIcons;
import io.github.chris2011.netbeans.plugins.nbsshfs.internal.PathUtils;
import java.awt.Image;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.Action;
import org.netbeans.api.project.ProjectInformation;
import org.netbeans.spi.project.ui.support.CommonProjectActions;
import org.openide.loaders.DataObjectNotFoundException;
import org.openide.nodes.FilterNode;
import org.openide.nodes.Node;
import org.openide.util.Lookup;
import org.openide.util.Utilities;
import org.openide.util.lookup.Lookups;
import org.openide.util.lookup.ProxyLookup;

class RemoteProjectNode extends FilterNode implements PropertyChangeListener {

    private final RemoteProject project;

    RemoteProjectNode(Node node, RemoteProject project) throws DataObjectNotFoundException {
        super(node,
              new FilterNode.Children(node),
              new ProxyLookup(Lookups.singleton(project), node.getLookup()));
        this.project = project;
    }

    @Override
    public String getDisplayName() {
        return project.folderName() + " (" + project.getUsername() + "@" + project.getHost() + ")";
    }

    @Override
    public String getHtmlDisplayName() {
        return PathUtils.htmlEscape(project.folderName())
                + " <font color='!controlShadow'>("
                + PathUtils.htmlEscape(project.getUsername() + "@" + project.getHost())
                + ")</font>";
    }

    @Override
    public String getShortDescription() {
        return project.getRemotePath() + " on " + project.getUsername() + "@" + project.getHost();
    }

    @Override
    public Image getIcon(int type) {
        return RemoteIcons.getProjectIcon();
    }

    @Override
    public Image getOpenedIcon(int type) {
        return RemoteIcons.getProjectIcon();
    }

    @Override
    public Action[] getActions(boolean context) {
        List<Action> actions = new ArrayList<>();
        actions.add(CommonProjectActions.newFileAction());
        actions.add(null);
        actions.add(CommonProjectActions.setAsMainProjectAction());
        actions.add(null);
        actions.add(CommonProjectActions.closeProjectAction());
        actions.add(null);
        actions.add(CommonProjectActions.renameProjectAction());
        actions.add(CommonProjectActions.moveProjectAction());
        actions.add(CommonProjectActions.copyProjectAction());
        actions.add(CommonProjectActions.deleteProjectAction());
        actions.add(null);
        actions.addAll(Utilities.actionsForPath("Projects/Actions"));
        actions.addAll(Utilities.actionsForPath("Projects/" + RemoteProject.TYPE_NAME + "/Actions"));
        List<Action> superActions = Arrays.asList(super.getActions(context));
        if (!superActions.isEmpty()) {
            actions.add(null);
            superActions.stream()
                    .filter(a -> a == null || !a.getClass().getName().contains("Properties"))
                    .forEach(actions::add);
        }
        actions.add(null);
        actions.add(CommonProjectActions.customizeProjectAction());
        return actions.toArray(new Action[0]);
    }

    @Override
    public void propertyChange(PropertyChangeEvent e) {
        if (ProjectInformation.PROP_DISPLAY_NAME.equals(e.getPropertyName())) {
            fireDisplayNameChange(e.getOldValue() + "", e.getNewValue() + "");
        }
    }
}
