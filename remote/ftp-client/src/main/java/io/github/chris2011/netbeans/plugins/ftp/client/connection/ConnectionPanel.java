package io.github.chris2011.netbeans.plugins.ftp.client.connection;

import java.awt.Window;
import java.awt.event.ItemEvent;
import java.net.MalformedURLException;
import java.net.URL;
import javax.swing.BorderFactory;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import io.github.chris2011.netbeans.plugins.ftp.client.remote.gdrive.GoogleOAuthClient;
import org.openide.awt.HtmlBrowser;
import org.openide.util.NbBundle.Messages;

/**
 * Connection settings (protocol, server, credentials, advanced options incl. PHP helper).
 * Layout is designed with the Matisse GUI builder (ConnectionPanel.form).
 */
@Messages({
    "LBL_Server=Server:",
    "LBL_Port=Port:",
    "LBL_Url=URL:",
    "LBL_Username=Username:",
    "LBL_Password=Password:",
    "LBL_Anonymous=Anonymous login",
    "LBL_SavePassword=Save password",
    "LBL_Advanced=Advanced options",
    "LBL_AdvancedTitle=Advanced options",
    "LBL_PassiveMode=Use passive mode",
    "LBL_ConnectionName=Connection name:",
    "LBL_PhpHelper=PHP helper for packing/unpacking (FTP, WebDAV)",
    "HINT_PhpHelper=<html>Without SSH access the plugin temporarily uploads a PHP script, calls it via the web address and deletes it afterwards.</html>",
    "LBL_WebUrl=Web address:",
    "LBL_WebRoot=Server folder:",
    "HINT_WebUrl=Public address of the website, e.g. https://example.com",
    "HINT_WebRoot=Folder on the server that the web address points to, e.g. /example.com",
    "URL_GoogleDrive=https://www.googleapis.com/drive/v3 (login in the browser)",
    "HINT_GoogleClient=<html><body style='width:320px'>Google Drive needs your own OAuth app: In the Google Cloud Console "
        + "enable the <b>Google Drive API</b>, add your account as a test user on the consent screen "
        + "and create an OAuth client of type <b>Desktop app</b>.</body></html>",
    "HINT_GoogleClientOptional=<html><body style='width:320px'>Optional: your own OAuth app (Google Cloud Console, type "
        + "<b>Desktop app</b>) instead of the built-in one, e.g. if Google rejects the login because of the user limit. "
        + "Leave empty to use the built-in app.</body></html>",
    "ERR_GoogleClientIncomplete=Google Drive: Please enter client ID and client secret (or leave both empty).",
    "LBL_GoogleClientId=Client ID:",
    "LBL_GoogleClientSecret=Client secret:",
    "LBL_GoogleConsole=Open Google Cloud Console",
    "URL_GoogleConsole=https://console.cloud.google.com/apis/credentials",
    "ERR_GoogleClientMissing=Google Drive: Please enter the client ID and client secret of your own OAuth app.",
    "ERR_ServerMissing=Please enter a server.",
    "ERR_UserMissing=Please enter a username.",
    "ERR_WebHelperIncomplete=PHP helper: Please enter web address and server folder (or leave both empty).",
    "ERR_WebUrlInvalid=PHP helper: The web address must start with http:// or https://."
})
public final class ConnectionPanel extends javax.swing.JPanel {

    private static final long serialVersionUID = 1L;

    /** true while fields are filled programmatically (no protocol defaults then) */
    private boolean populating;

    public ConnectionPanel() {
        initComponents();
        // Not in the form: the titled border follows the look and feel at runtime
        pnlAdvanced.setBorder(BorderFactory.createTitledBorder(Bundle.LBL_AdvancedTitle()));
        pnlAdvanced.setVisible(false);
        txtUrl.setForeground(javax.swing.UIManager.getColor("nb.html.link.foreground"));
        txtWebUrl.setToolTipText(Bundle.HINT_WebUrl());
        txtWebRoot.setToolTipText(Bundle.HINT_WebRoot());
        for (Protocol protocol : Protocol.values()) {
            if (protocol.isImplemented()) {
                cmbProtocol.addItem(protocol.getDisplayName());
            }
        }
        wireEvents();
        onProtocolChanged();
    }

    private void wireEvents() {
        cmbProtocol.addActionListener(e -> onProtocolChanged());
        DocumentListener urlUpdater = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateUrlField();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateUrlField();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateUrlField();
            }
        };
        txtServer.getDocument().addDocumentListener(urlUpdater);
        txtUsername.getDocument().addDocumentListener(urlUpdater);
        spnPort.addChangeListener(e -> updateUrlField());
        chkAnonymous.addItemListener(e -> {
            boolean anonymous = e.getStateChange() == ItemEvent.SELECTED;
            txtUsername.setEnabled(!anonymous);
            pwdPassword.setEnabled(!anonymous);
            chkSavePassword.setEnabled(!anonymous);
            txtUsername.setText(anonymous ? "anonymous" : "");
            if (anonymous) {
                pwdPassword.setText("");
            }
        });
        chkAdvanced.addActionListener(e -> {
            pnlAdvanced.setVisible(chkAdvanced.isSelected());
            updateGoogleVisibility();
            packWindow();
        });
        btnGoogleConsole.addActionListener(e -> {
            try {
                HtmlBrowser.URLDisplayer.getDefault().showURLExternal(new URL(Bundle.URL_GoogleConsole()));
            } catch (MalformedURLException ex) {
                throw new IllegalStateException(ex);
            }
        });
    }

    private void packWindow() {
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window != null) {
            window.pack();
        }
    }

    /** Fills the fields from an existing connection. */
    public void setConnection(FtpConnection connection) {
        populating = true;
        try {
            // Protocol first: changing it would reset the port
            cmbProtocol.setSelectedItem(connection.getProtocol().getDisplayName());
            txtName.setText(connection.getName());
            txtServer.setText(connection.getHost());
            spnPort.setValue(connection.getPort());
            txtUsername.setText(connection.getUsername());
            pwdPassword.setText(connection.getPassword());
            chkPassive.setSelected(connection.isPassiveMode());
            chkSavePassword.setSelected(connection.isSavePassword());
            txtWebUrl.setText(connection.getWebUrl() == null ? "" : connection.getWebUrl());
            txtWebRoot.setText(connection.getWebRoot() == null ? "" : connection.getWebRoot());
            txtClientId.setText(connection.getGoogleClientId() == null ? "" : connection.getGoogleClientId());
            pwdClientSecret.setText(connection.getGoogleClientSecret() == null ? "" : connection.getGoogleClientSecret());
        } finally {
            populating = false;
        }
        onProtocolChanged();
        updateUrlField();
    }

    /** Copies the entered values into {@code conn}. */
    public void applyTo(FtpConnection conn) {
        Protocol protocol = selectedProtocol();
        String name = txtName.getText().trim();
        if (name.isEmpty()) {
            name = txtServer.getText().trim();
        }
        if (name.isEmpty()) {
            name = protocol.getDisplayName().replaceFirst("^\\P{L}+", "").trim();
        }
        conn.setName(name);
        conn.setProtocol(protocol);
        conn.setHost(txtServer.getText().trim());
        conn.setPort((Integer) spnPort.getValue());
        conn.setUsername(txtUsername.getText().trim());
        conn.setPassword(new String(pwdPassword.getPassword()));
        conn.setPassiveMode(chkPassive.isSelected());
        conn.setSavePassword(chkSavePassword.isSelected());
        conn.setWebUrl(trimToNull(txtWebUrl.getText()));
        conn.setWebRoot(normalizeRoot(txtWebRoot.getText()));
        conn.setGoogleClientId(protocol.requiresOAuth() ? trimToNull(txtClientId.getText()) : null);
        conn.setGoogleClientSecret(protocol.requiresOAuth() ? trimToNull(new String(pwdClientSecret.getPassword())) : null);
    }

    /**
     * @return an error message for the user, or null if the input is valid
     */
    public String validateInput() {
        if (selectedProtocol().requiresOAuth()) {
            // the login itself happens in the browser; an own OAuth client is optional if one is built in
            boolean hasId = !txtClientId.getText().isBlank();
            boolean hasSecret = pwdClientSecret.getPassword().length > 0;
            if (hasId != hasSecret) {
                return Bundle.ERR_GoogleClientIncomplete();
            }
            return hasId || GoogleOAuthClient.hasBuiltIn() ? null : Bundle.ERR_GoogleClientMissing();
        }
        if (txtServer.getText().trim().isEmpty()) {
            return Bundle.ERR_ServerMissing();
        }
        if (!chkAnonymous.isSelected() && txtUsername.getText().trim().isEmpty()) {
            return Bundle.ERR_UserMissing();
        }
        boolean hasUrl = !txtWebUrl.getText().isBlank();
        boolean hasRoot = !txtWebRoot.getText().isBlank();
        if (hasUrl != hasRoot) {
            return Bundle.ERR_WebHelperIncomplete();
        }
        if (hasUrl && !txtWebUrl.getText().trim().matches("(?i)https?://.+")) {
            return Bundle.ERR_WebUrlInvalid();
        }
        return null;
    }

    private Protocol selectedProtocol() {
        return Protocol.fromDisplayName((String) cmbProtocol.getSelectedItem());
    }

    private void onProtocolChanged() {
        Protocol protocol = selectedProtocol();
        boolean oauth = protocol.requiresOAuth();
        txtServer.setEnabled(!oauth);
        spnPort.setEnabled(!oauth);
        txtUsername.setEnabled(!oauth && !chkAnonymous.isSelected());
        pwdPassword.setEnabled(!oauth && !chkAnonymous.isSelected());
        chkAnonymous.setEnabled(!oauth);
        chkSavePassword.setEnabled(!oauth);
        chkPassive.setEnabled(protocol == Protocol.FTP || protocol == Protocol.FTPS);
        // Google Drive: OAuth client instead of server and credentials
        updateGoogleVisibility();
        for (java.awt.Component c : new java.awt.Component[]{lblServer, txtServer, lblPort, spnPort,
            lblUsername, txtUsername, lblPassword, pwdPassword, chkAnonymous, chkSavePassword}) {
            c.setVisible(!oauth);
        }
        packWindow();
        if (oauth && !populating) {
            txtServer.setText("");
            txtUsername.setText("");
            pwdPassword.setText("");
        }
        if (!populating && !oauth) {
            spnPort.setValue(protocol.getDefaultPort());
        }
        updateUrlField();
    }

    /**
     * Own OAuth client fields: always shown if the build has no built-in client, otherwise only with the
     * advanced options or when the connection already uses its own client.
     */
    private void updateGoogleVisibility() {
        boolean builtIn = GoogleOAuthClient.hasBuiltIn();
        boolean ownClient = !txtClientId.getText().isBlank();
        pnlGoogle.setVisible(selectedProtocol().requiresOAuth() && (!builtIn || chkAdvanced.isSelected() || ownClient));
        lblGoogleHint.setText(builtIn ? Bundle.HINT_GoogleClientOptional() : Bundle.HINT_GoogleClient());
    }

    private void updateUrlField() {
        Protocol protocol = selectedProtocol();
        if (protocol.requiresOAuth()) {
            txtUrl.setText(Bundle.URL_GoogleDrive());
            return;
        }
        String server = txtServer.getText().trim();
        if (server.isEmpty()) {
            txtUrl.setText("");
            return;
        }
        String user = txtUsername.getText().trim();
        int port = (Integer) spnPort.getValue();
        StringBuilder url = new StringBuilder(protocol.getScheme()).append("://");
        if (!user.isEmpty()) {
            url.append(user).append('@');
        }
        url.append(server);
        if (port != protocol.getDefaultPort()) {
            url.append(':').append(port);
        }
        txtUrl.setText(url.append('/').toString());
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String normalizeRoot(String s) {
        String root = trimToNull(s);
        if (root == null) {
            return null;
        }
        root = root.replace('\\', '/');
        if (!root.startsWith("/")) {
            root = "/" + root;
        }
        return root.length() > 1 && root.endsWith("/") ? root.substring(0, root.length() - 1) : root;
    }

    /**
     * This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always
     * regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        cmbProtocol = new javax.swing.JComboBox<>();
        lblServer = new javax.swing.JLabel();
        lblPort = new javax.swing.JLabel();
        txtServer = new javax.swing.JTextField();
        spnPort = new javax.swing.JSpinner();
        lblUrl = new javax.swing.JLabel();
        txtUrl = new javax.swing.JTextField();
        pnlGoogle = new javax.swing.JPanel();
        lblGoogleHint = new javax.swing.JLabel();
        lblClientId = new javax.swing.JLabel();
        txtClientId = new javax.swing.JTextField();
        lblClientSecret = new javax.swing.JLabel();
        pwdClientSecret = new javax.swing.JPasswordField();
        btnGoogleConsole = new javax.swing.JButton();
        lblUsername = new javax.swing.JLabel();
        txtUsername = new javax.swing.JTextField();
        lblPassword = new javax.swing.JLabel();
        pwdPassword = new javax.swing.JPasswordField();
        chkAnonymous = new javax.swing.JCheckBox();
        chkSavePassword = new javax.swing.JCheckBox();
        chkAdvanced = new javax.swing.JCheckBox();
        pnlAdvanced = new javax.swing.JPanel();
        chkPassive = new javax.swing.JCheckBox();
        lblName = new javax.swing.JLabel();
        txtName = new javax.swing.JTextField();
        lblPhpHelper = new javax.swing.JLabel();
        lblPhpHint = new javax.swing.JLabel();
        lblWebUrl = new javax.swing.JLabel();
        txtWebUrl = new javax.swing.JTextField();
        lblWebRoot = new javax.swing.JLabel();
        txtWebRoot = new javax.swing.JTextField();

        setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 16, 8, 16));
        setLayout(new java.awt.GridBagLayout());

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 12, 0);
        add(cmbProtocol, gridBagConstraints);

        lblServer.setText(Bundle.LBL_Server());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 4, 8);
        add(lblServer, gridBagConstraints);

        lblPort.setText(Bundle.LBL_Port());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 4, 0);
        add(lblPort, gridBagConstraints);

        txtServer.setColumns(24);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 8);
        add(txtServer, gridBagConstraints);

        spnPort.setModel(new javax.swing.SpinnerNumberModel(21, 1, 65535, 1));
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 0);
        add(spnPort, gridBagConstraints);

        lblUrl.setText(Bundle.LBL_Url());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 4, 0);
        add(lblUrl, gridBagConstraints);

        txtUrl.setEditable(false);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 12, 0);
        add(txtUrl, gridBagConstraints);

        pnlGoogle.setLayout(new java.awt.GridBagLayout());

        lblGoogleHint.setText(Bundle.HINT_GoogleClient());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 0);
        pnlGoogle.add(lblGoogleHint, gridBagConstraints);

        lblClientId.setText(Bundle.LBL_GoogleClientId());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 4, 8);
        pnlGoogle.add(lblClientId, gridBagConstraints);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 4, 0);
        pnlGoogle.add(txtClientId, gridBagConstraints);

        lblClientSecret.setText(Bundle.LBL_GoogleClientSecret());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 8);
        pnlGoogle.add(lblClientSecret, gridBagConstraints);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 0);
        pnlGoogle.add(pwdClientSecret, gridBagConstraints);

        btnGoogleConsole.setText(Bundle.LBL_GoogleConsole());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        pnlGoogle.add(btnGoogleConsole, gridBagConstraints);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 12, 0);
        add(pnlGoogle, gridBagConstraints);

        lblUsername.setText(Bundle.LBL_Username());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 6;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 4, 0);
        add(lblUsername, gridBagConstraints);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 7;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 0);
        add(txtUsername, gridBagConstraints);

        lblPassword.setText(Bundle.LBL_Password());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 8;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 4, 0);
        add(lblPassword, gridBagConstraints);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 9;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 0);
        add(pwdPassword, gridBagConstraints);

        chkAnonymous.setText(Bundle.LBL_Anonymous());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 10;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        add(chkAnonymous, gridBagConstraints);

        chkSavePassword.setSelected(true);
        chkSavePassword.setText(Bundle.LBL_SavePassword());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 11;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 8, 0);
        add(chkSavePassword, gridBagConstraints);

        chkAdvanced.setText(Bundle.LBL_Advanced());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 12;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        add(chkAdvanced, gridBagConstraints);

        pnlAdvanced.setLayout(new java.awt.GridBagLayout());

        chkPassive.setSelected(true);
        chkPassive.setText(Bundle.LBL_PassiveMode());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        pnlAdvanced.add(chkPassive, gridBagConstraints);

        lblName.setText(Bundle.LBL_ConnectionName());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(8, 0, 4, 0);
        pnlAdvanced.add(lblName, gridBagConstraints);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        pnlAdvanced.add(txtName, gridBagConstraints);

        lblPhpHelper.setFont(lblPhpHelper.getFont().deriveFont(lblPhpHelper.getFont().getStyle() | java.awt.Font.BOLD));
        lblPhpHelper.setText(Bundle.LBL_PhpHelper());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(14, 0, 4, 0);
        pnlAdvanced.add(lblPhpHelper, gridBagConstraints);

        lblPhpHint.setText(Bundle.HINT_PhpHelper());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 6, 0);
        pnlAdvanced.add(lblPhpHint, gridBagConstraints);

        lblWebUrl.setText(Bundle.LBL_WebUrl());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 4, 8);
        pnlAdvanced.add(lblWebUrl, gridBagConstraints);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 4, 0);
        pnlAdvanced.add(txtWebUrl, gridBagConstraints);

        lblWebRoot.setText(Bundle.LBL_WebRoot());
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 6;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 0, 8);
        pnlAdvanced.add(lblWebRoot, gridBagConstraints);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 6;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        pnlAdvanced.add(txtWebRoot, gridBagConstraints);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 13;
        gridBagConstraints.gridwidth = java.awt.GridBagConstraints.REMAINDER;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        add(pnlAdvanced, gridBagConstraints);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnGoogleConsole;
    private javax.swing.JCheckBox chkAdvanced;
    private javax.swing.JCheckBox chkAnonymous;
    private javax.swing.JCheckBox chkPassive;
    private javax.swing.JCheckBox chkSavePassword;
    private javax.swing.JComboBox<String> cmbProtocol;
    private javax.swing.JLabel lblClientId;
    private javax.swing.JLabel lblClientSecret;
    private javax.swing.JLabel lblGoogleHint;
    private javax.swing.JLabel lblName;
    private javax.swing.JLabel lblPassword;
    private javax.swing.JLabel lblPhpHelper;
    private javax.swing.JLabel lblPhpHint;
    private javax.swing.JLabel lblPort;
    private javax.swing.JLabel lblServer;
    private javax.swing.JLabel lblUrl;
    private javax.swing.JLabel lblUsername;
    private javax.swing.JLabel lblWebRoot;
    private javax.swing.JLabel lblWebUrl;
    private javax.swing.JPanel pnlAdvanced;
    private javax.swing.JPanel pnlGoogle;
    private javax.swing.JPasswordField pwdClientSecret;
    private javax.swing.JPasswordField pwdPassword;
    private javax.swing.JSpinner spnPort;
    private javax.swing.JTextField txtClientId;
    private javax.swing.JTextField txtName;
    private javax.swing.JTextField txtServer;
    private javax.swing.JTextField txtUrl;
    private javax.swing.JTextField txtUsername;
    private javax.swing.JTextField txtWebRoot;
    private javax.swing.JTextField txtWebUrl;
    // End of variables declaration//GEN-END:variables
}
