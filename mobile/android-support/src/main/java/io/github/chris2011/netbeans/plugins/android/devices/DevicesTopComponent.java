package io.github.chris2011.netbeans.plugins.android.devices;

import io.github.chris2011.netbeans.plugins.android.sdk.AndroidSdk;
import org.netbeans.api.options.OptionsDisplayer;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.StatusDisplayer;
import org.openide.explorer.ExplorerManager;
import org.openide.explorer.ExplorerUtils;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.Children;
import org.openide.nodes.Node;
import org.openide.util.NbBundle.Messages;
import org.openide.windows.TopComponent;

/** The window with emulators, devices and their files (Matisse form). */
@TopComponent.Description(preferredID = "AndroidDevicesTopComponent",
        iconBase = "io/github/chris2011/netbeans/plugins/android/devices/phone.svg",
        persistenceType = TopComponent.PERSISTENCE_ONLY_OPENED)
@TopComponent.Registration(mode = "explorer", openAtStartup = false)
@ActionID(category = "Window", id = "io.github.chris2011.netbeans.plugins.android.devices.DevicesTopComponent")
@ActionReference(path = "Menu/Android", position = 100)
@TopComponent.OpenActionRegistration(displayName = "#CTL_Devices", preferredID = "AndroidDevicesTopComponent")
@Messages({
    "CTL_Devices=Android Devices",
    "HINT_Devices=Emulators, connected devices and their files",
    "CTL_NewEmulator=New Emulator",
    "# {0} - emulator", "MSG_CreatingEmulator=Creating {0}",
    "MSG_NoSdk=Android SDK not found, choose its folder",
    "MSG_NoTools=New emulators need the \"Android SDK Command-line Tools\" and a system image. Install both with the SDK Manager."
})
public final class DevicesTopComponent extends TopComponent implements ExplorerManager.Provider {

    private final transient ExplorerManager manager = new ExplorerManager();
    private final transient Targets targets = new Targets();

    public DevicesTopComponent() {
        initComponents();
        setName(Bundle.CTL_Devices());
        setToolTipText(Bundle.HINT_Devices());
        tree.setRootVisible(false);
        manager.setRootContext(new AbstractNode(Children.create(targets, true)));
        manager.addPropertyChangeListener(e -> updateButtons());
        associateLookup(ExplorerUtils.createLookup(manager, getActionMap()));
        startButton.addActionListener(e -> selected().start());
        stopButton.addActionListener(e -> selected().stop());
        newButton.addActionListener(e -> create());
        updateButtons();
    }

    @Override
    public ExplorerManager getExplorerManager() {
        return manager;
    }

    @Override
    protected void componentShowing() {
        targets.watch();
        if (AndroidSdk.find() == null) {
            StatusDisplayer.getDefault().setStatusText(Bundle.MSG_NoSdk());
        }
    }

    @Override
    protected void componentHidden() {
        targets.rest();
    }

    private TargetNode selected() {
        Node[] nodes = manager.getSelectedNodes();
        return nodes.length == 1 && nodes[0] instanceof TargetNode target ? target : null;
    }

    private void updateButtons() {
        TargetNode node = selected();
        startButton.setEnabled(node != null && node.canStart());
        stopButton.setEnabled(node != null && node.canStop());
    }

    private void create() {
        AndroidSdk sdk = AndroidSdk.find();
        if (sdk == null) {
            OptionsDisplayer.getDefault().open("Advanced/Android");
            return;
        }
        if (sdk.avdManager() == null || sdk.systemImages().isEmpty()) {
            DialogDisplayer.getDefault().notify(new DialogDescriptor.Message(Bundle.MSG_NoTools()));
            return;
        }
        NewEmulatorPanel panel = new NewEmulatorPanel();
        panel.show(sdk.systemImages(), Emulators.names());
        DeviceTasks.run(Bundle.CTL_NewEmulator(), () -> panel.showProfiles(Emulators.profiles(sdk)), () -> { });
        DialogDescriptor dialog = new DialogDescriptor(panel, Bundle.CTL_NewEmulator());
        panel.setValidListener(dialog::setValid);
        if (DialogDisplayer.getDefault().notify(dialog) == DialogDescriptor.OK_OPTION) {
            String name = panel.emulatorName();
            String image = panel.systemImage();
            String profile = panel.profile();
            DeviceTasks.run(Bundle.MSG_CreatingEmulator(name), () -> Emulators.create(sdk, name, image, profile), targets::lookNow);
        }
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        startButton = new javax.swing.JButton();
        stopButton = new javax.swing.JButton();
        newButton = new javax.swing.JButton();
        tree = new org.openide.explorer.view.BeanTreeView();

        setLayout(new java.awt.GridBagLayout());

        org.openide.awt.Mnemonics.setLocalizedText(startButton, org.openide.util.NbBundle.getMessage(DevicesTopComponent.class, "DevicesTopComponent.startButton.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(4, 4, 4, 4);
        add(startButton, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(stopButton, org.openide.util.NbBundle.getMessage(DevicesTopComponent.class, "DevicesTopComponent.stopButton.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(4, 0, 4, 4);
        add(stopButton, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(newButton, org.openide.util.NbBundle.getMessage(DevicesTopComponent.class, "DevicesTopComponent.newButton.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(4, 0, 4, 4);
        add(newButton, gridBagConstraints);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        add(tree, gridBagConstraints);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton newButton;
    private javax.swing.JButton startButton;
    private javax.swing.JButton stopButton;
    private org.openide.explorer.view.BeanTreeView tree;
    // End of variables declaration//GEN-END:variables
}
