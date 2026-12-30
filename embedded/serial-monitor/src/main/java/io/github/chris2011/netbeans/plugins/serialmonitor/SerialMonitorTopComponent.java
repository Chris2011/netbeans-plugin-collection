package io.github.chris2011.netbeans.plugins.serialmonitor;

import io.github.chris2011.netbeans.plugins.serialmonitor.SerialPorts.Port;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;
import javax.swing.JScrollBar;
import javax.swing.SwingUtilities;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.util.NbBundle.Messages;
import org.openide.util.NbPreferences;
import org.openide.util.RequestProcessor;
import org.openide.windows.TopComponent;

/** The window: text of the board, a field to answer, buttons for the connection (Matisse form). */
@TopComponent.Description(preferredID = "SerialMonitorTopComponent",
        iconBase = "io/github/chris2011/netbeans/plugins/serialmonitor/serialPort.png",
        persistenceType = TopComponent.PERSISTENCE_ONLY_OPENED)
@TopComponent.Registration(mode = "output", openAtStartup = false)
@ActionID(category = "Window", id = "io.github.chris2011.netbeans.plugins.serialmonitor.SerialMonitorTopComponent")
@ActionReference(path = "Menu/Window/Tools", position = 950)
@TopComponent.OpenActionRegistration(displayName = "#CTL_SerialMonitor", preferredID = "SerialMonitorTopComponent")
@Messages({
    "CTL_SerialMonitor=Serial Monitor",
    "# {0} - port",
    "CTL_Connected=Serial Monitor - {0}",
    "HINT_SerialMonitor=Shows what the board sends and sends text to it",
    "# {0} - port", "# {1} - baud rate",
    "MSG_Connected=Connected to {0} with {1} baud",
    "# {0} - port",
    "MSG_Disconnected=Disconnected from {0}",
    "# {0} - port",
    "MSG_Lost=Lost {0}, waiting for it to come back",
    "# {0} - port",
    "MSG_PluggedIn={0} plugged in",
    "# {0} - port",
    "MSG_Unplugged={0} unplugged",
    "MSG_Waiting=Plug in a board, or choose a port in the settings",
    "CTL_Settings=Serial Port Settings",
    "CTL_Connect=Connect"
})
public final class SerialMonitorTopComponent extends TopComponent {

    private static final RequestProcessor RP = new RequestProcessor("Serial Monitor", 1);
    private static final int CHECK_INTERVAL_MS = 1000;
    private static final int MAX_CHARS = 500_000; // a board can send for days

    private final SimpleAttributeSet sentStyle = new SimpleAttributeSet();
    private final SimpleAttributeSet noticeStyle = new SimpleAttributeSet();
    private final SerialConnection connection = new SerialConnection(new ComPorts(), RP, new Output());
    private ScheduledFuture<?> checks;
    private List<Port> ports = List.of();
    private SerialMonitorConfigPanel openSettings;

    public SerialMonitorTopComponent() {
        initComponents();
        setName(Bundle.CTL_SerialMonitor());
        setToolTipText(Bundle.HINT_SerialMonitor());
        StyleConstants.setBold(sentStyle, true);
        StyleConstants.setItalic(noticeStyle, true);

        inputField.addActionListener(e -> send());
        sendButton.addActionListener(e -> send());
        configureButton.addActionListener(e -> configure());
        disconnectButton.addActionListener(e -> connection.disconnect());
        reconnectButton.addActionListener(e -> connection.reconnect());
        clearButton.addActionListener(e -> textPane.setText(""));
        textPane.addKeyListener(new KeyAdapter() { // typing in the output goes to the input
            @Override
            public void keyTyped(KeyEvent e) {
                if (inputField.isEnabled() && !e.isControlDown() && !e.isAltDown() && e.getKeyChar() >= ' ') {
                    inputField.requestFocusInWindow();
                    inputField.replaceSelection(String.valueOf(e.getKeyChar()));
                }
            }
        });
    }

    @Override
    public void componentOpened() {
        PortSettings saved = PortSettings.load(prefs());
        if (saved.port().isEmpty()) {
            print(Bundle.MSG_Waiting() + "\n", noticeStyle);
        }
        connection.start(saved);
        checks = RP.scheduleWithFixedDelay(connection::check, 0, CHECK_INTERVAL_MS, TimeUnit.MILLISECONDS);
    }

    @Override
    public void componentClosed() {
        checks.cancel(false);
        connection.disconnect();
    }

    private static Preferences prefs() {
        return NbPreferences.forModule(SerialMonitorTopComponent.class);
    }

    private void configure() {
        SerialMonitorConfigPanel panel = new SerialMonitorConfigPanel();
        panel.show(PortSettings.load(prefs()), ports);
        DialogDescriptor dialog = new DialogDescriptor(panel, Bundle.CTL_Settings());
        dialog.setOptions(new Object[] {Bundle.CTL_Connect(), DialogDescriptor.CANCEL_OPTION});
        panel.setValidListener(dialog::setValid);
        openSettings = panel;
        Object answer = DialogDisplayer.getDefault().notify(dialog);
        openSettings = null;
        if (Bundle.CTL_Connect().equals(answer) && panel.hasPort()) {
            PortSettings chosen = panel.settings();
            chosen.save(prefs());
            connection.connect(chosen);
        }
    }

    private void send() {
        String end = (crSwitch.isSelected() ? "\r" : "") + (lfSwitch.isSelected() ? "\n" : "");
        String text = inputField.getText() + end;
        if (!text.isEmpty()) {
            inputField.setText("");
            connection.send(text);
        }
    }

    private void showState(boolean connected, boolean waiting, String title) {
        inputField.setEnabled(connected);
        sendButton.setEnabled(connected);
        disconnectButton.setEnabled(connected || waiting);
        reconnectButton.setEnabled(true);
        setName(title);
    }

    private void print(String text, AttributeSet style) {
        Document document = textPane.getDocument();
        JScrollBar bar = scrollPane.getVerticalScrollBar();
        boolean atEnd = bar.getValue() + bar.getVisibleAmount() >= bar.getMaximum() - bar.getBlockIncrement(1);
        boolean selected = textPane.getSelectionStart() != textPane.getSelectionEnd();
        try {
            document.insertString(document.getLength(), text, style);
            if (document.getLength() > MAX_CHARS) {
                document.remove(0, document.getLength() - MAX_CHARS * 9 / 10);
            }
        } catch (BadLocationException ex) {
            throw new IllegalStateException(ex);
        }
        if (atEnd && !selected) {
            textPane.setCaretPosition(document.getLength());
        }
    }

    /** Brings the events of the connection to the event thread. */
    private final class Output implements SerialConnection.Listener {

        @Override
        public void portsChanged(List<Port> now, List<Port> added, List<Port> removed) {
            SwingUtilities.invokeLater(() -> {
                ports = now;
                added.forEach(p -> notice(Bundle.MSG_PluggedIn(p)));
                removed.forEach(p -> notice(Bundle.MSG_Unplugged(p)));
                if (openSettings != null) {
                    openSettings.setPorts(now);
                }
            });
        }

        @Override
        public void connected(PortSettings s) {
            SwingUtilities.invokeLater(() -> {
                s.save(prefs());
                showState(true, false, Bundle.CTL_Connected(s.port()));
                notice(Bundle.MSG_Connected(s.port(), Integer.toString(s.baudRate())));
            });
        }

        @Override
        public void disconnected(PortSettings s, boolean lost) {
            SwingUtilities.invokeLater(() -> {
                showState(false, lost, Bundle.CTL_SerialMonitor());
                notice(lost ? Bundle.MSG_Lost(s.port()) : Bundle.MSG_Disconnected(s.port()));
            });
        }

        @Override
        public void failed(PortSettings s, String message) {
            SwingUtilities.invokeLater(() -> {
                reconnectButton.setEnabled(true);
                notice(message);
            });
        }

        @Override
        public void received(String text) {
            SwingUtilities.invokeLater(() -> print(text, SimpleAttributeSet.EMPTY));
        }

        @Override
        public void sent(String text) {
            SwingUtilities.invokeLater(() -> print(text.stripTrailing() + "\n", sentStyle));
        }

        private void notice(String text) {
            Document document = textPane.getDocument();
            boolean midLine = false;
            try {
                midLine = document.getLength() > 0 && !"\n".equals(document.getText(document.getLength() - 1, 1));
            } catch (BadLocationException ex) {
                throw new IllegalStateException(ex);
            }
            print((midLine ? "\n" : "") + "== " + text + " ==\n", noticeStyle);
        }
    }

    /** This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always regenerated by the Form Editor.
     */
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        sidePane = new javax.swing.JPanel();
        disconnectButton = new javax.swing.JButton();
        reconnectButton = new javax.swing.JButton();
        clearButton = new javax.swing.JButton();
        configureButton = new javax.swing.JButton();
        topPane = new javax.swing.JPanel();
        inputField = new javax.swing.JTextField();
        sendButton = new javax.swing.JButton();
        crSwitch = new javax.swing.JToggleButton();
        lfSwitch = new javax.swing.JToggleButton();
        scrollPane = new javax.swing.JScrollPane();
        textPane = new javax.swing.JTextPane();

        setAlignmentX(0.0F);
        setAlignmentY(0.0F);

        sidePane.setBorder(javax.swing.BorderFactory.createMatteBorder(0, 0, 0, 1, javax.swing.UIManager.getDefaults().getColor("Separator.foreground")));

        disconnectButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/io/github/chris2011/netbeans/plugins/serialmonitor/disconnect.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(disconnectButton, org.openide.util.NbBundle.getMessage(SerialMonitorTopComponent.class, "SerialMonitorTopComponent.disconnectButton.text")); // NOI18N
        disconnectButton.setEnabled(false);

        reconnectButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/io/github/chris2011/netbeans/plugins/serialmonitor/reconnect.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(reconnectButton, org.openide.util.NbBundle.getMessage(SerialMonitorTopComponent.class, "SerialMonitorTopComponent.reconnectButton.text")); // NOI18N
        reconnectButton.setEnabled(false);

        clearButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/io/github/chris2011/netbeans/plugins/serialmonitor/clear.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(clearButton, org.openide.util.NbBundle.getMessage(SerialMonitorTopComponent.class, "SerialMonitorTopComponent.clearButton.text")); // NOI18N

        configureButton.setIcon(new javax.swing.ImageIcon(getClass().getResource("/io/github/chris2011/netbeans/plugins/serialmonitor/settings.png"))); // NOI18N
        org.openide.awt.Mnemonics.setLocalizedText(configureButton, org.openide.util.NbBundle.getMessage(SerialMonitorTopComponent.class, "SerialMonitorTopComponent.configureButton.text")); // NOI18N

        javax.swing.GroupLayout sidePaneLayout = new javax.swing.GroupLayout(sidePane);
        sidePane.setLayout(sidePaneLayout);
        sidePaneLayout.setHorizontalGroup(
            sidePaneLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(disconnectButton, javax.swing.GroupLayout.DEFAULT_SIZE, 124, Short.MAX_VALUE)
            .addComponent(reconnectButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(clearButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addComponent(configureButton, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
        );
        sidePaneLayout.setVerticalGroup(
            sidePaneLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(sidePaneLayout.createSequentialGroup()
                .addComponent(configureButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(disconnectButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(reconnectButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(clearButton)
                .addContainerGap(154, Short.MAX_VALUE))
        );

        inputField.setColumns(40);
        inputField.setText(org.openide.util.NbBundle.getMessage(SerialMonitorTopComponent.class, "SerialMonitorTopComponent.inputField.text")); // NOI18N
        inputField.setEnabled(false);

        org.openide.awt.Mnemonics.setLocalizedText(sendButton, org.openide.util.NbBundle.getMessage(SerialMonitorTopComponent.class, "SerialMonitorTopComponent.sendButton.text")); // NOI18N
        sendButton.setEnabled(false);

        crSwitch.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(crSwitch, org.openide.util.NbBundle.getMessage(SerialMonitorTopComponent.class, "SerialMonitorTopComponent.crSwitch.text")); // NOI18N
        crSwitch.setToolTipText(org.openide.util.NbBundle.getMessage(SerialMonitorTopComponent.class, "SerialMonitorTopComponent.crSwitch.toolTipText")); // NOI18N

        lfSwitch.setSelected(true);
        org.openide.awt.Mnemonics.setLocalizedText(lfSwitch, org.openide.util.NbBundle.getMessage(SerialMonitorTopComponent.class, "SerialMonitorTopComponent.lfSwitch.text")); // NOI18N
        lfSwitch.setToolTipText(org.openide.util.NbBundle.getMessage(SerialMonitorTopComponent.class, "SerialMonitorTopComponent.lfSwitch.toolTipText")); // NOI18N

        javax.swing.GroupLayout topPaneLayout = new javax.swing.GroupLayout(topPane);
        topPane.setLayout(topPaneLayout);
        topPaneLayout.setHorizontalGroup(
            topPaneLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(topPaneLayout.createSequentialGroup()
                .addComponent(inputField, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(sendButton)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED, 20, Short.MAX_VALUE)
                .addComponent(crSwitch)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(lfSwitch)
                .addContainerGap())
        );
        topPaneLayout.setVerticalGroup(
            topPaneLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(topPaneLayout.createSequentialGroup()
                .addContainerGap()
                .addGroup(topPaneLayout.createParallelGroup(javax.swing.GroupLayout.Alignment.BASELINE)
                    .addComponent(inputField)
                    .addComponent(sendButton)
                    .addComponent(crSwitch)
                    .addComponent(lfSwitch))
                .addContainerGap())
        );

        textPane.setEditable(false);
        scrollPane.setViewportView(textPane);

        javax.swing.GroupLayout layout = new javax.swing.GroupLayout(this);
        this.setLayout(layout);
        layout.setHorizontalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addGroup(layout.createSequentialGroup()
                .addComponent(sidePane, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addGroup(layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                    .addComponent(scrollPane)
                    .addComponent(topPane, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)))
        );
        layout.setVerticalGroup(
            layout.createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
            .addComponent(sidePane, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, Short.MAX_VALUE)
            .addGroup(layout.createSequentialGroup()
                .addComponent(topPane, javax.swing.GroupLayout.PREFERRED_SIZE, javax.swing.GroupLayout.DEFAULT_SIZE, javax.swing.GroupLayout.PREFERRED_SIZE)
                .addPreferredGap(javax.swing.LayoutStyle.ComponentPlacement.RELATED)
                .addComponent(scrollPane))
        );
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton clearButton;
    private javax.swing.JButton configureButton;
    private javax.swing.JToggleButton crSwitch;
    private javax.swing.JButton disconnectButton;
    private javax.swing.JTextField inputField;
    private javax.swing.JToggleButton lfSwitch;
    private javax.swing.JButton reconnectButton;
    private javax.swing.JScrollPane scrollPane;
    private javax.swing.JButton sendButton;
    private javax.swing.JPanel sidePane;
    private javax.swing.JTextPane textPane;
    private javax.swing.JPanel topPane;
    // End of variables declaration//GEN-END:variables
}
