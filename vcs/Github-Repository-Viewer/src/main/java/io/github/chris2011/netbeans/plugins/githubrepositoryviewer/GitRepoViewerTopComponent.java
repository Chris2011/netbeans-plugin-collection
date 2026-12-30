package io.github.chris2011.netbeans.plugins.githubrepositoryviewer;

import io.github.chris2011.netbeans.plugins.githubrepositoryviewer.GitHub.Repository;
import java.awt.Component;
import java.awt.datatransfer.StringSelection;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.List;
import javax.swing.Icon;
import javax.swing.JPopupMenu;
import javax.swing.JTree;
import javax.swing.SwingUtilities;
import javax.swing.event.TreeExpansionEvent;
import javax.swing.event.TreeWillExpandListener;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreePath;
import org.netbeans.api.settings.ConvertAsProperties;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.HtmlBrowser;
import org.openide.util.ImageUtilities;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;
import org.openide.util.datatransfer.ExClipboard;
import org.openide.windows.TopComponent;

/** Users of GitHub, their repositories and branches (Matisse form). Each level loads when the user opens it. */
@ConvertAsProperties(
        dtd = "-//io.github.chris2011.netbeans.plugins.githubrepositoryviewer//RepoViewer//EN",
        autostore = false
)
@TopComponent.Description(
        preferredID = "GitRepoViewerTopComponent",
        iconBase = "io/github/chris2011/netbeans/plugins/githubrepositoryviewer/resources/world.png"
)
@TopComponent.Registration(mode = "explorer", openAtStartup = false)
@ActionID(category = "Window", id = "io.github.chris2011.netbeans.plugins.githubrepositoryviewer.GitRepoViewerTopComponent")
@ActionReferences({
    @ActionReference(path = "Menu/Window"),
    @ActionReference(path = "Shortcuts", name = "DO-G DO-R")
})
@TopComponent.OpenActionRegistration(
        displayName = "#CTL_GitRepoViewerAction",
        preferredID = "GitRepoViewerTopComponent"
)
@Messages({
    "CTL_GitRepoViewerAction=GitHub Repositories",
    "CTL_GitRepoViewerTopComponent=GitHub Repositories",
    "HINT_GitRepoViewerTopComponent=The GitHub repositories of a user, with their branches",
    "MSG_Loading=Loading...",
    "MSG_Empty=Nothing here",
    "# {0} - user",
    "MSG_Remove=Remove {0} and the saved token?",
    "CTL_Open=Open in Browser",
    "CTL_Copy=Copy Clone URL",
    "CTL_Reload=Reload"
})
public final class GitRepoViewerTopComponent extends TopComponent {

    private static final RequestProcessor RP = new RequestProcessor(GitRepoViewerTopComponent.class.getName(), 3);

    private record User(String name) {

        @Override
        public String toString() {
            return name;
        }
    }

    /** What stands below a node until its children are there. */
    private record Note(String text) {

        @Override
        public String toString() {
            return text;
        }
    }

    private final String api;
    private final DefaultMutableTreeNode root = new DefaultMutableTreeNode();
    private final DefaultTreeModel model = new DefaultTreeModel(root);

    public GitRepoViewerTopComponent() {
        this("https://api.github.com");
    }

    GitRepoViewerTopComponent(String api) {
        this.api = api;
        initComponents();
        setName(Bundle.CTL_GitRepoViewerTopComponent());
        setToolTipText(Bundle.HINT_GitRepoViewerTopComponent());
        _hostTree.setModel(model);
        _hostTree.setRootVisible(false);
        _hostTree.setShowsRootHandles(true);
        _hostTree.setCellRenderer(new Renderer());
        _hostTree.addTreeSelectionListener(e -> _removeHost.setEnabled(selected() instanceof User));
        _hostTree.addTreeWillExpandListener(new TreeWillExpandListener() {
            @Override
            public void treeWillExpand(TreeExpansionEvent e) {
                load((DefaultMutableTreeNode) e.getPath().getLastPathComponent());
            }

            @Override
            public void treeWillCollapse(TreeExpansionEvent e) {
            }
        });
        _hostTree.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                popup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                popup(e);
            }
        });
        Users.all().forEach(u -> append(root, new User(u)));
        model.reload();
    }

    private Object selected() {
        TreePath path = _hostTree.getSelectionPath();
        return path == null ? null : ((DefaultMutableTreeNode) path.getLastPathComponent()).getUserObject();
    }

    private static void append(DefaultMutableTreeNode parent, Object value) {
        DefaultMutableTreeNode node = new DefaultMutableTreeNode(value);
        if (value instanceof User || value instanceof Repository) {
            node.add(new DefaultMutableTreeNode(new Note(Bundle.MSG_Loading())));
        }
        parent.add(node);
    }

    /** Fills a node, unless it is filled already. */
    private void load(DefaultMutableTreeNode node) {
        if (!(((DefaultMutableTreeNode) node.getFirstChild()).getUserObject() instanceof Note)) {
            return;
        }
        Object value = node.getUserObject();
        String user = value instanceof User u ? u.name() : node.getParent().toString();
        RP.post(() -> {
            List<?> children;
            try {
                GitHub gitHub = new GitHub(api, Users.token(user));
                children = value instanceof Repository r ? gitHub.branches(r) : gitHub.repositories(user);
                if (children.isEmpty()) {
                    children = List.of(new Note(Bundle.MSG_Empty()));
                }
            } catch (IOException ex) {
                String message = ex.getLocalizedMessage();
                children = List.of(new Note(message == null ? ex.toString() : message));
            }
            List<?> loaded = children;
            SwingUtilities.invokeLater(() -> {
                node.removeAllChildren();
                loaded.forEach(c -> append(node, c));
                model.nodeStructureChanged(node);
            });
        });
    }

    private void popup(MouseEvent e) {
        TreePath path = _hostTree.getPathForLocation(e.getX(), e.getY());
        if (!e.isPopupTrigger() || path == null) {
            return;
        }
        _hostTree.setSelectionPath(path);
        DefaultMutableTreeNode node = (DefaultMutableTreeNode) path.getLastPathComponent();
        JPopupMenu menu = new JPopupMenu();
        if (node.getUserObject() instanceof Repository repo) {
            menu.add(Bundle.CTL_Open()).addActionListener(a -> HtmlBrowser.URLDisplayer.getDefault().showURLExternal(url(repo)));
            menu.add(Bundle.CTL_Copy()).addActionListener(a -> Lookup.getDefault().lookup(ExClipboard.class)
                    .setContents(new StringSelection(repo.cloneUrl()), null));
        }
        if (!node.isLeaf()) {
            menu.add(Bundle.CTL_Reload()).addActionListener(a -> reload(node));
        }
        if (menu.getComponentCount() > 0) {
            menu.show(_hostTree, e.getX(), e.getY());
        }
    }

    private void reload(DefaultMutableTreeNode node) {
        node.removeAllChildren();
        node.add(new DefaultMutableTreeNode(new Note(Bundle.MSG_Loading())));
        model.nodeStructureChanged(node);
        load(node);
    }

    private static URL url(Repository repo) {
        try {
            return URI.create(repo.page()).toURL();
        } catch (MalformedURLException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    /** This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        _hostScrollPanel = new javax.swing.JScrollPane();
        _hostTree = new javax.swing.JTree();
        _addHost = new javax.swing.JButton();
        _removeHost = new javax.swing.JButton();

        _hostTree.setCursor(new java.awt.Cursor(java.awt.Cursor.DEFAULT_CURSOR));
        _hostScrollPanel.setViewportView(_hostTree);

        _addHost.setMnemonic('o');
        org.openide.awt.Mnemonics.setLocalizedText(_addHost, org.openide.util.NbBundle.getMessage(GitRepoViewerTopComponent.class, "GitRepoViewerTopComponent._addHost.text")); // NOI18N
        _addHost.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                _addHostActionPerformed(evt);
            }
        });

        _removeHost.setMnemonic('m');
        org.openide.awt.Mnemonics.setLocalizedText(_removeHost, org.openide.util.NbBundle.getMessage(GitRepoViewerTopComponent.class, "GitRepoViewerTopComponent._removeHost.text")); // NOI18N
        _removeHost.setEnabled(false);
        _removeHost.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                _removeHostActionPerformed(evt);
            }
        });

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(_hostScrollPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 289, Short.MAX_VALUE)
                    .addGroup(layout.createSequentialGroup()
                        .addComponent(_addHost, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
                        .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                        .addComponent(_removeHost, javax.swing.GroupLayout.PREFERRED_SIZE, 146, javax.swing.GroupLayout.PREFERRED_SIZE)))
                .addContainerGap())
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(javax.swing.GroupLayout.Alignment.TRAILING, layout.createSequentialGroup()
                .addContainerGap()
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(_addHost)
                    .addComponent(_removeHost))
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(_hostScrollPanel, javax.swing.GroupLayout.DEFAULT_SIZE, 283, Short.MAX_VALUE)
                .addContainerGap())
        );
    }// </editor-fold>//GEN-END:initComponents

    private void _addHostActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event__addHostActionPerformed
        AddUsersPanel panel = new AddUsersPanel();
        if (!panel.ask()) {
            return;
        }
        List<String> known = Users.all();
        for (String user : panel.users()) {
            Users.add(user, panel.token());
            if (!known.contains(user)) {
                append(root, new User(user));
            }
        }
        model.reload();
    }//GEN-LAST:event__addHostActionPerformed

    private void _removeHostActionPerformed(java.awt.event.ActionEvent evt) {//GEN-FIRST:event__removeHostActionPerformed
        DefaultMutableTreeNode node = (DefaultMutableTreeNode) _hostTree.getSelectionPath().getLastPathComponent();
        String user = node.toString();
        if (DialogDisplayer.getDefault().notify(new NotifyDescriptor.Confirmation(Bundle.MSG_Remove(user),
                NotifyDescriptor.OK_CANCEL_OPTION)) == NotifyDescriptor.OK_OPTION) {
            Users.remove(user);
            model.removeNodeFromParent(node);
        }
    }//GEN-LAST:event__removeHostActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton _addHost;
    private javax.swing.JScrollPane _hostScrollPanel;
    private javax.swing.JTree _hostTree;
    private javax.swing.JButton _removeHost;
    // End of variables declaration//GEN-END:variables

    void writeProperties(java.util.Properties p) {
        p.setProperty("version", "1.0");
    }

    void readProperties(java.util.Properties p) {
        // nothing to restore: the users are in the preferences
    }

    private static final class Renderer extends DefaultTreeCellRenderer {

        private final Icon user = icon("github");
        private final Icon open = icon("repo");
        private final Icon closed = icon("private");

        private static Icon icon(String name) {
            return ImageUtilities.loadImageIcon(
                    "io/github/chris2011/netbeans/plugins/githubrepositoryviewer/resources/" + name + ".png", false);
        }

        @Override
        public Component getTreeCellRendererComponent(JTree tree, Object node, boolean selected, boolean expanded,
                boolean leaf, int row, boolean focus) {
            super.getTreeCellRendererComponent(tree, node, selected, expanded, leaf, row, focus);
            Object value = ((DefaultMutableTreeNode) node).getUserObject();
            setIcon(value instanceof User ? user : value instanceof Repository r ? (r.isPrivate() ? closed : open) : null);
            return this;
        }
    }
}
