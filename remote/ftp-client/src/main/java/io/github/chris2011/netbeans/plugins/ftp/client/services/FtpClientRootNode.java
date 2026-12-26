package io.github.chris2011.netbeans.plugins.ftp.client.services;

import io.github.chris2011.netbeans.plugins.ftp.client.explorer.FtpExplorerTopComponent;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnectionDialog;
import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnectionManager;

import java.awt.Image;
import java.awt.event.ActionEvent;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.List;
import javax.swing.AbstractAction;
import javax.swing.Action;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.ChildFactory;
import org.openide.nodes.Children;
import org.openide.nodes.Node;
import org.openide.util.ImageUtilities;

public class FtpClientRootNode extends AbstractNode {

    public FtpClientRootNode() {
        super(Children.create(new FtpConnectionChildFactory(), true));
        setName("FTP Client");
        setDisplayName("FTP Client");
        setShortDescription("See all FTP Client connections");
        setIconBaseWithExtension("io/github/chris2011/netbeans/plugins/ftp/client/ftp_client.svg");
    }

    @Override
    public Image getOpenedIcon(int type) {
        return ImageUtilities.loadImage("io/github/chris2011/netbeans/plugins/ftp/client/ftp_client.svg");
    }

    @Override
    public Action[] getActions(boolean context) {
        return new Action[]{
            new AddConnectionAction()
        };
    }

    private static class FtpConnectionChildFactory extends ChildFactory<FtpConnection> implements PropertyChangeListener {

        public FtpConnectionChildFactory() {
            FtpConnectionManager.getInstance().addPropertyChangeListener(this);
        }

        @Override
        protected boolean createKeys(List<FtpConnection> toPopulate) {
            List<FtpConnection> connections = FtpConnectionManager.getInstance().getConnections();
            toPopulate.addAll(connections);
            return true;
        }

        @Override
        protected Node createNodeForKey(FtpConnection connection) {
            return new FtpConnectionNode(connection);
        }

        @Override
        public void propertyChange(PropertyChangeEvent evt) {
            if (FtpConnectionManager.PROP_CONNECTIONS_CHANGED.equals(evt.getPropertyName())) {
                refresh(true);
            }
        }
    }

    private static class AddConnectionAction extends AbstractAction {

        public AddConnectionAction() {
            putValue(NAME, "Add Connection...");
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            FtpConnectionDialog dialog = new FtpConnectionDialog();
            if (dialog.showDialog()) {
                FtpConnection connection = dialog.getConnection();
                FtpConnectionManager.getInstance().addConnection(connection);

                openFtpExplorer(connection);
            }
        }

        private void openFtpExplorer(FtpConnection connection) {
            // The dialog's button is "Verbinden": open the explorer and connect right away
            // (the password entered in the dialog is still in memory)
            org.openide.windows.TopComponent tc = FtpExplorerTopComponent.openForConnection(connection);
            if (tc instanceof FtpExplorerTopComponent explorer) {
                javax.swing.SwingUtilities.invokeLater(explorer::connectToServer);
            }
        }

        @Override
        public Object clone() throws CloneNotSupportedException {
            return super.clone();
        }
    }
}
