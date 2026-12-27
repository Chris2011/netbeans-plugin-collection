package org.netbeans.modules.project.groups;

import java.awt.BorderLayout;
import java.util.Enumeration;
import javax.swing.JToolBar;
import javax.swing.tree.TreeNode;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.explorer.ExplorerManager;
import org.openide.explorer.ExplorerUtils;
import org.openide.explorer.view.BeanTreeView;
import org.openide.nodes.Node;
import org.openide.util.NbBundle;
import org.openide.windows.TopComponent;

@TopComponent.Description(
    preferredID = "ProjectGroupsTopComponent"
)
@TopComponent.Registration(mode = "explorer", openAtStartup = true)
@TopComponent.OpenActionRegistration(
    displayName = "#CTL_ProjectGroupsTopComponent",
    preferredID = "ProjectGroupsTopComponent"
)
@ActionID(category = "Window", id = "org.netbeans.modules.project.groups.ProjectGroupsTopComponent")
//@ActionRegistration(displayName = "#CTL_ProjectGroupsTopComponent")
@ActionReferences({
    @ActionReference(path = "Menu/Window"),
    @ActionReference(path = "Shortcuts", name = "D-P")
})
@NbBundle.Messages({
    "DeleteGroup=Gruppe löschen",
    "OpenGroup=Gruppe öffnen",
    "AddOpenProjects=Aus offenen Projekten hinzufügen",
    "CTL_ProjectGroupsTopComponent=Projektgruppen",
    "HINT_ProjectGroupsTopComponent=Verwalten Sie Ihre Projekte in Gruppen"
})
public final class ProjectGroupsTopComponent extends TopComponent implements ExplorerManager.Provider {

    private final ExplorerManager em = new ExplorerManager();
    private final BeanTreeView tree = new BeanTreeView();

    public ProjectGroupsTopComponent() {
        setName(Bundle.CTL_ProjectGroupsTopComponent());
        setToolTipText(Bundle.HINT_ProjectGroupsTopComponent());
        setLayout(new BorderLayout());

        tree.setRootVisible(false);
        add(tree, BorderLayout.CENTER);

        associateLookup(ExplorerUtils.createLookup(em, getActionMap()));

        JToolBar tb = new JToolBar();
        tb.setFloatable(false);
        tb.add(GroupActions.createNewGroupAction());
        tb.add(GroupActions.addProjectToGroupWithDialogAction());
        add(tb, BorderLayout.NORTH);

        em.setRootContext(new org.openide.nodes.AbstractNode(
            org.openide.nodes.Children.create(new GroupsChildFactory(), true))
        );
        refreshTitle();
    }

    private void refreshTitle() {
        int g = GroupManager.countGroups();
        setDisplayName("Projektgruppen (" + g + ")");
    }

    private void refreshView() {
        refreshView(null);
    }

    private void refreshView(String groupToKeepExpanded) {
        // Save currently expanded groups
        java.util.Set<String> expandedGroups = new java.util.HashSet<>();
        Node rootNode = em.getRootContext();
        for (Node child : rootNode.getChildren().getNodes(true)) {
            if (child instanceof GroupNode) {
                GroupNode groupNode = (GroupNode) child;
                if (tree.isExpanded(groupNode)) {
                    expandedGroups.add(groupNode.getGroupName());
                }
            }
        }

        // Add the group we want to keep expanded
        if (groupToKeepExpanded != null) {
            expandedGroups.add(groupToKeepExpanded);
        }

        // Refresh the tree
        em.setRootContext(new org.openide.nodes.AbstractNode(
            org.openide.nodes.Children.create(new GroupsChildFactory(), true))
        );
        refreshTitle();

        // Restore expanded state
        rootNode = em.getRootContext();
        for (Node child : rootNode.getChildren().getNodes(true)) {
            if (child instanceof GroupNode) {
                GroupNode groupNode = (GroupNode) child;
                if (expandedGroups.contains(groupNode.getGroupName())) {
                    tree.expandNode(groupNode);
                }
            }
        }
    }

    @Override
    public ExplorerManager getExplorerManager() {
        return em;
    }

    @Override
    public void componentOpened() {
        super.componentOpened();
        refreshView();
    }

    public void refresh() {
        refreshView(null);
    }

    public void refresh(String groupToKeepExpanded) {
        refreshView(groupToKeepExpanded);
    }
}
