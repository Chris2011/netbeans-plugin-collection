package io.github.chris2011.netbeans.plugins.ftp.client.explorer;

import io.github.chris2011.netbeans.plugins.ftp.client.connection.FtpConnection;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpClient;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.FtpFile;
import io.github.chris2011.netbeans.plugins.ftp.client.transfer.upload.UploadManager;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.FtpIcons;
import io.github.chris2011.netbeans.plugins.ftp.client.shared.RemoteErrors;
import java.awt.CardLayout;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.IOException;
import java.util.List;
import java.util.prefs.Preferences;
import javax.swing.SwingUtilities;
import org.netbeans.api.progress.ProgressHandle;
import org.openide.awt.NotificationDisplayer;
import org.openide.awt.StatusDisplayer;
import org.openide.explorer.ExplorerManager;
import org.openide.explorer.ExplorerUtils;
import org.openide.util.NbBundle.Messages;
import org.openide.util.NbPreferences;
import org.openide.util.RequestProcessor;
import org.openide.windows.TopComponent;
import org.openide.windows.WindowManager;

/**
 * Explorer window of one connection: toolbar plus Miller column and tree view.
 * Layout is designed with the Matisse GUI builder (FtpExplorerTopComponent.form).
 */
@Messages({
    "LBL_Connect=Connect",
    "LBL_Disconnect=Disconnect",
    "LBL_MillerColumns=Miller Columns",
    "LBL_TreeView=Tree View",
    "LBL_Upload=Upload \u2026",
    "HINT_Upload=Upload files/folders to the current directory",
    "LBL_Refresh=Refresh",
    "LBL_ShowHidden=Hidden files",
    "HINT_ShowHidden=Show files and folders whose name starts with a dot",
    "# {0} - connection",
    "CTL_Explorer=FTP: {0}",
    "# {0} - connection",
    "HINT_Explorer=FTP Explorer for {0}",
    "# {0} - connection",
    "MSG_Connecting=Connecting to {0}...",
    "# {0} - connection",
    "MSG_Connected=Connected to {0}",
    "# {0} - connection",
    "MSG_Disconnected=Disconnected from {0}",
    "# {0} - connection",
    "MSG_ConnectionFailed=Connection failed: {0}",
    "# {0} - connection",
    "ERR_ConnectionFailed=Connection to {0} failed",
    "TITLE_ConnectionError=Connection error",
    "TITLE_Notification=FTP Connection"
})
public class FtpExplorerTopComponent extends TopComponent implements ExplorerManager.Provider, PropertyChangeListener {

    private static final long serialVersionUID = 1L;

    private static final String MILLER_VIEW = "miller";
    private static final String TREE_VIEW = "tree";
    private static final String PREF_SHOW_HIDDEN = "showHiddenFiles";

    private static final RequestProcessor RP = new RequestProcessor(FtpExplorerTopComponent.class);

    private final FtpConnection connection;
    private FtpClient ftpClient;
    private final ExplorerManager explorerManager = new ExplorerManager();
    private boolean isConnected = false;

    public FtpExplorerTopComponent(FtpConnection connection) {
        this.connection = connection;
        this.ftpClient = FtpClient.getInstance(connection);

        initComponents();
        millerPanel.attach(this);
        treePanel.attach(this);
        chkShowHidden.setSelected(prefs().getBoolean(PREF_SHOW_HIDDEN, true));
        wireEvents();

        associateLookup(ExplorerUtils.createLookup(explorerManager, getActionMap()));
        updateWindowMetadata();

        // Listen to FtpClient events
        ftpClient.addPropertyChangeListener(this);
    }

    private static Preferences prefs() {
        return NbPreferences.forModule(FtpExplorerTopComponent.class);
    }

    private void wireEvents() {
        btnConnect.addActionListener(e -> connectToServer());
        btnDisconnect.addActionListener(e -> disconnectFromServer());
        tglMiller.addActionListener(e -> switchToMillerView());
        tglTree.addActionListener(e -> switchToTreeView());
        btnUpload.addActionListener(e -> UploadManager.chooseAndUpload(
            this, ftpClient, currentView().getCurrentDirectory(), this::refreshPath));
        btnRefresh.addActionListener(e -> refreshPath(currentView().getCurrentDirectory()));
        chkShowHidden.addActionListener(e -> {
            prefs().putBoolean(PREF_SHOW_HIDDEN, chkShowHidden.isSelected());
            if (isConnected) {
                millerPanel.reloadAll();
                treePanel.reloadAll();
            }
        });
    }

    public static TopComponent openForConnection(FtpConnection connection) {
        // Check all open TopComponents for existing instance
        for (TopComponent openTc : WindowManager.getDefault().getRegistry().getOpened()) {
            if (openTc instanceof FtpExplorerTopComponent ftpTc
                    && ftpTc.connection.getId().equals(connection.getId())) {
                openTc.requestActive();
                return openTc;
            }
        }
        TopComponent tc = new FtpExplorerTopComponent(connection);
        tc.open();
        tc.requestActive();
        return tc;
    }

    public static String preferredIdFor(FtpConnection connection) {
        return "FtpClientPlugin.FtpExplorer." + connection.getId();
    }

    /**
     * @return true if entries whose name starts with "." are shown
     */
    public boolean isShowHidden() {
        return chkShowHidden == null || chkShowHidden.isSelected();
    }

    public void connectToServer() {
        if (isConnected()) {
            StatusDisplayer.getDefault().setStatusText(Bundle.MSG_Connected(connection.getDisplayName()));
            return;
        }

        btnConnect.setEnabled(false);
        StatusDisplayer.getDefault().setStatusText(Bundle.MSG_Connecting(connection.getDisplayName()));

        ProgressHandle handle = ProgressHandle.createHandle(Bundle.MSG_Connecting(connection.getDisplayName()));
        handle.start();
        handle.switchToIndeterminate();

        RP.post(() -> {
            try {
                ftpClient.connect(); // FtpClient fires events on a new connection
                SwingUtilities.invokeLater(() -> {
                    handle.finish();
                    // Client was already connected (no event fired) - sync the UI state
                    if (!isConnected && ftpClient.isConnected()) {
                        applyConnectedState();
                    }
                });
            } catch (IOException ex) {
                SwingUtilities.invokeLater(() -> {
                    handle.finish();
                    handleConnectionFailure(ex);
                });
            }
        });
    }

    private void handleConnectionFailure(IOException ex) {
        setConnectedUi(false);
        millerPanel.clear();
        treePanel.clear();
        StatusDisplayer.getDefault().setStatusText(Bundle.MSG_ConnectionFailed(connection.getDisplayName()));
        RemoteErrors.show(Bundle.TITLE_ConnectionError(), Bundle.ERR_ConnectionFailed(connection.getDisplayName()), ex);
    }

    public void reconnect() {
        // Force disconnect first to ensure clean state (off the EDT), then connect again
        isConnected = false;
        btnConnect.setEnabled(false);
        btnDisconnect.setEnabled(false);
        millerPanel.clear();
        treePanel.clear();
        FtpClient client = ftpClient;
        RP.post(() -> {
            client.disconnect();
            SwingUtilities.invokeLater(this::connectToServer);
        });
    }

    public void disconnectFromServer() {
        setConnectedUi(false);
        millerPanel.clear();
        treePanel.clear();

        // logout is a network round trip and may wait for a running transfer - not on the EDT
        FtpClient client = ftpClient;
        RP.post(client::disconnect);

        StatusDisplayer.getDefault().setStatusText(Bundle.MSG_Disconnected(connection.getDisplayName()));
        updateWindowMetadata();
    }

    private void setConnectedUi(boolean connected) {
        isConnected = connected;
        btnConnect.setEnabled(!connected);
        btnDisconnect.setEnabled(connected);
        btnUpload.setEnabled(connected);
        btnRefresh.setEnabled(connected);
    }

    private BaseViewPanel currentView() {
        return tglMiller.isSelected() ? millerPanel : treePanel;
    }

    /**
     * Reloads a directory in both views (may be called from any thread).
     */
    public void refreshPath(String path) {
        SwingUtilities.invokeLater(() -> {
            if (isConnected) {
                millerPanel.refreshPath(path);
                treePanel.refreshPath(path);
            }
        });
    }

    private void switchToMillerView() {
        tglMiller.setSelected(true);
        tglTree.setSelected(false);
        ((CardLayout) viewPanel.getLayout()).show(viewPanel, MILLER_VIEW);
        if (isConnected) {
            millerPanel.refresh();
        }
    }

    private void switchToTreeView() {
        tglMiller.setSelected(false);
        tglTree.setSelected(true);
        ((CardLayout) viewPanel.getLayout()).show(viewPanel, TREE_VIEW);
        if (isConnected) {
            treePanel.refresh();
        }
    }

    private void refreshCurrentView() {
        if (isConnected) {
            currentView().refresh();
        }
    }

    public List<FtpFile> listFiles(String path) throws IOException {
        return ftpClient.listFiles(path);
    }

    public boolean isConnected() {
        return isConnected && ftpClient.isConnected();
    }

    public FtpClient getFtpClient() {
        return ftpClient;
    }

    public FtpConnection getConnection() {
        return connection;
    }

    public void refreshConnectionMetadata() {
        updateWindowMetadata();
    }

    @Override
    public int getPersistenceType() {
        return TopComponent.PERSISTENCE_NEVER;
    }

    @Override
    protected void componentClosed() {
        super.componentClosed();
        ftpClient.removePropertyChangeListener(this);
        disconnectFromServer();
    }

    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        if (FtpClient.PROP_CONNECTED.equals(evt.getPropertyName())) {
            SwingUtilities.invokeLater(this::applyConnectedState);
        } else if (FtpClient.PROP_DISCONNECTED.equals(evt.getPropertyName())) {
            SwingUtilities.invokeLater(() -> {
                setConnectedUi(false);
                millerPanel.clear();
                treePanel.clear();
                updateWindowMetadata();
                StatusDisplayer.getDefault().setStatusText(Bundle.MSG_Disconnected(connection.getDisplayName()));
            });
        }
    }

    private void applyConnectedState() {
        if (isConnected) {
            return;
        }
        setConnectedUi(true);
        refreshCurrentView();
        updateWindowMetadata();

        StatusDisplayer.getDefault().setStatusText(Bundle.MSG_Connected(connection.getDisplayName()));
        NotificationDisplayer.getDefault().notify(
            Bundle.TITLE_Notification(),
            FtpIcons.getNotificationIcon(),
            Bundle.MSG_Connected(connection.getDisplayName()),
            null,
            NotificationDisplayer.Priority.LOW
        );
    }

    @Override
    public String preferredID() {
        return preferredIdFor(connection);
    }

    @Override
    public ExplorerManager getExplorerManager() {
        return explorerManager;
    }

    private void updateWindowMetadata() {
        setName(connection.getName());
        String baseDisplay = Bundle.CTL_Explorer(connection.getDisplayName());
        setDisplayName(baseDisplay);
        setToolTipText(Bundle.HINT_Explorer(connection.getDisplayName()));
        if (connection.isConnected()) {
            setHtmlDisplayName("<html>" + baseDisplay + " <font color='#388E3C'>(connected)</font></html>");
        } else {
            setHtmlDisplayName(baseDisplay);
        }
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        toolBar = new javax.swing.JToolBar();
        btnConnect = new javax.swing.JButton();
        btnDisconnect = new javax.swing.JButton();
        jSeparator1 = new javax.swing.JToolBar.Separator();
        tglMiller = new javax.swing.JToggleButton();
        tglTree = new javax.swing.JToggleButton();
        jSeparator2 = new javax.swing.JToolBar.Separator();
        btnUpload = new javax.swing.JButton();
        btnRefresh = new javax.swing.JButton();
        jSeparator3 = new javax.swing.JToolBar.Separator();
        chkShowHidden = new javax.swing.JCheckBox();
        viewPanel = new javax.swing.JPanel();
        millerPanel = new io.github.chris2011.netbeans.plugins.ftp.client.explorer.miller.MillerColumnsPanel();
        treePanel = new io.github.chris2011.netbeans.plugins.ftp.client.explorer.tree.FtpTreePanel();

        setLayout(new java.awt.BorderLayout());

        toolBar.setFloatable(false);
        toolBar.setRollover(true);

        btnConnect.setText(Bundle.LBL_Connect());
        btnConnect.setFocusable(false);
        toolBar.add(btnConnect);

        btnDisconnect.setEnabled(false);
        btnDisconnect.setText(Bundle.LBL_Disconnect());
        btnDisconnect.setFocusable(false);
        toolBar.add(btnDisconnect);
        toolBar.add(jSeparator1);

        tglMiller.setText(Bundle.LBL_MillerColumns());
        tglMiller.setFocusable(false);
        tglMiller.setSelected(true);
        toolBar.add(tglMiller);

        tglTree.setText(Bundle.LBL_TreeView());
        tglTree.setFocusable(false);
        toolBar.add(tglTree);
        toolBar.add(jSeparator2);

        btnUpload.setEnabled(false);
        btnUpload.setText(Bundle.LBL_Upload());
        btnUpload.setFocusable(false);
        btnUpload.setToolTipText(Bundle.HINT_Upload());
        toolBar.add(btnUpload);

        btnRefresh.setEnabled(false);
        btnRefresh.setText(Bundle.LBL_Refresh());
        btnRefresh.setFocusable(false);
        toolBar.add(btnRefresh);
        toolBar.add(jSeparator3);

        chkShowHidden.setSelected(true);
        chkShowHidden.setText(Bundle.LBL_ShowHidden());
        chkShowHidden.setToolTipText(Bundle.HINT_ShowHidden());
        chkShowHidden.setFocusable(false);
        chkShowHidden.setOpaque(false);
        toolBar.add(chkShowHidden);
        add(toolBar, java.awt.BorderLayout.NORTH);

        viewPanel.setLayout(new java.awt.CardLayout());
        viewPanel.add(millerPanel, "miller");
        viewPanel.add(treePanel, "tree");
        add(viewPanel, java.awt.BorderLayout.CENTER);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnConnect;
    private javax.swing.JButton btnDisconnect;
    private javax.swing.JButton btnRefresh;
    private javax.swing.JButton btnUpload;
    private javax.swing.JCheckBox chkShowHidden;
    private javax.swing.JToolBar.Separator jSeparator1;
    private javax.swing.JToolBar.Separator jSeparator2;
    private javax.swing.JToolBar.Separator jSeparator3;
    private io.github.chris2011.netbeans.plugins.ftp.client.explorer.miller.MillerColumnsPanel millerPanel;
    private javax.swing.JToggleButton tglMiller;
    private javax.swing.JToggleButton tglTree;
    private javax.swing.JToolBar toolBar;
    private io.github.chris2011.netbeans.plugins.ftp.client.explorer.tree.FtpTreePanel treePanel;
    private javax.swing.JPanel viewPanel;
    // End of variables declaration//GEN-END:variables
}
