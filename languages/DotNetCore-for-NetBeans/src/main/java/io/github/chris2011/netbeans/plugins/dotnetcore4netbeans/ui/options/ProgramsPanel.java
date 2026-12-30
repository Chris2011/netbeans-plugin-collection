package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.ui.options;

import io.github.chris2011.netbeans.common.utils.FileUtils;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.cli.MsBuild;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.debug.NetCoreDbg;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.options.DotnetCliOptions;
import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import org.netbeans.spi.options.OptionsPanelController;
import org.openide.awt.StatusDisplayer;
import org.openide.filesystems.FileChooserBuilder;
import org.openide.util.ChangeSupport;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;

/** The programs the plugin uses. An empty debugger or MSBuild field means: the one below it, found by the plugin. */
@OptionsPanelController.Keywords(keywords = {"#KW.ProgramsPanel"}, location = ".NET Core", tabTitle = ".NET Core CLI")
@Messages({
    "TITLE_ChooseProgram=Select Program",
    "MSG_NoCli=No .NET CLI on the PATH.",
    "# {0} - address",
    "LBL_DebuggerMissing=Not installed. Install loads it (4 MB) from {0}",
    "LBL_NoDebugger=There is no file to download for this computer. Select your own build.",
    "LBL_Installing=Installing...",
    "LBL_NoMsBuild=Not found. Only needed for projects in the format before the .NET SDK."
})
public final class ProgramsPanel extends JPanel {

    private static final Logger LOG = Logger.getLogger(ProgramsPanel.class.getName());
    private static final RequestProcessor RP = new RequestProcessor(ProgramsPanel.class);
    private static final int DELAY = 300;

    private final transient ChangeSupport changeSupport = new ChangeSupport(this);
    private final transient RequestProcessor.Task check = RP.create(this::check);

    public ProgramsPanel() {
        initComponents();
        DocumentListener listener = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                changeSupport.fireChange();
                check.schedule(DELAY);
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                insertUpdate(e);
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                // only the look
            }
        };
        List.of(cliField, debuggerField, msbuildField).forEach(f -> f.getDocument().addDocumentListener(listener));
        cliBrowseButton.addActionListener(e -> choose(cliField));
        debuggerBrowseButton.addActionListener(e -> choose(debuggerField));
        msbuildBrowseButton.addActionListener(e -> choose(msbuildField));
        cliSearchButton.addActionListener(e -> search());
        debuggerInstallButton.addActionListener(e -> install());
        debuggerInstallButton.setEnabled(NetCoreDbg.address() != null);
    }

    void addChangeListener(ChangeListener listener) {
        changeSupport.addChangeListener(listener);
    }

    void load(DotnetCliOptions options) {
        cliField.setText(options.getDotnetCli());
        debuggerField.setText(options.getPath(DotnetCliOptions.DEBUGGER_PATH));
        msbuildField.setText(options.getPath(DotnetCliOptions.MSBUILD_PATH));
        check.schedule(0);
    }

    void store(DotnetCliOptions options) {
        options.setDotnetCli(cliField.getText().trim());
        options.setPath(DotnetCliOptions.DEBUGGER_PATH, debuggerField.getText().trim());
        options.setPath(DotnetCliOptions.MSBUILD_PATH, msbuildField.getText().trim());
        check.schedule(0);
    }

    boolean isChanged(DotnetCliOptions options) {
        String cli = options.getDotnetCli();
        return !cliField.getText().trim().equals(cli == null ? "" : cli)
                || !debuggerField.getText().trim().equals(options.getPath(DotnetCliOptions.DEBUGGER_PATH))
                || !msbuildField.getText().trim().equals(options.getPath(DotnetCliOptions.MSBUILD_PATH));
    }

    private void choose(JTextField field) {
        File file = new FileChooserBuilder(ProgramsPanel.class).setFilesOnly(true)
                .setTitle(Bundle.TITLE_ChooseProgram()).showOpenDialog();
        if (file != null) {
            field.setText(file.getAbsolutePath());
        }
    }

    private void search() {
        List<String> found = FileUtils.findFileOnUsersPath(DotnetCliOptions.DOTNET_CLI_NAME);
        if (found.isEmpty()) {
            StatusDisplayer.getDefault().setStatusText(Bundle.MSG_NoCli());
        } else {
            cliField.setText(found.get(0));
        }
    }

    private void install() {
        debuggerStatus.setText(Bundle.LBL_Installing());
        NetCoreDbg.install(() -> SwingUtilities.invokeLater(() -> {
            debuggerField.setText(""); // the new one, not another
            check.schedule(0);
        }));
    }

    /** Looks at the files and asks the CLI for its version: too slow for the event thread. */
    private void check() {
        String[] paths = new String[3];
        try {
            SwingUtilities.invokeAndWait(() -> {
                paths[0] = cliField.getText().trim();
                paths[1] = debuggerField.getText().trim();
                paths[2] = msbuildField.getText().trim();
            });
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return;
        } catch (InvocationTargetException ex) {
            LOG.log(Level.WARNING, null, ex);
            return;
        }
        show(cliStatus, ProgramStatus.version(paths[0]));
        show(debuggerStatus, ProgramStatus.of(paths[1], NetCoreDbg::find, NetCoreDbg.address() == null ? Bundle.LBL_NoDebugger()
                : Bundle.LBL_DebuggerMissing(NetCoreDbg.address())));
        show(msbuildStatus, ProgramStatus.of(paths[2], MsBuild::find, Bundle.LBL_NoMsBuild()));
    }

    private static void show(JLabel label, String text) {
        SwingUtilities.invokeLater(() -> label.setText(text));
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

        cliLabel = new javax.swing.JLabel();
        cliField = new javax.swing.JTextField();
        cliBrowseButton = new javax.swing.JButton();
        cliSearchButton = new javax.swing.JButton();
        cliStatus = new javax.swing.JLabel();
        debuggerLabel = new javax.swing.JLabel();
        debuggerField = new javax.swing.JTextField();
        debuggerBrowseButton = new javax.swing.JButton();
        debuggerInstallButton = new javax.swing.JButton();
        debuggerStatus = new javax.swing.JLabel();
        msbuildLabel = new javax.swing.JLabel();
        msbuildField = new javax.swing.JTextField();
        msbuildBrowseButton = new javax.swing.JButton();
        msbuildStatus = new javax.swing.JLabel();
        filler = new javax.swing.JLabel();

        setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 8, 8, 8));
        setLayout(new java.awt.GridBagLayout());

        cliLabel.setLabelFor(cliField);
        cliLabel.setText(org.openide.util.NbBundle.getMessage(ProgramsPanel.class, "ProgramsPanel.cliLabel.text"));
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        add(cliLabel, gridBagConstraints);

        cliField.setColumns(30);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(0, 6, 0, 0);
        add(cliField, gridBagConstraints);

        cliBrowseButton.setText(org.openide.util.NbBundle.getMessage(ProgramsPanel.class, "ProgramsPanel.cliBrowseButton.text"));
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 6, 0, 0);
        add(cliBrowseButton, gridBagConstraints);

        cliSearchButton.setText(org.openide.util.NbBundle.getMessage(ProgramsPanel.class, "ProgramsPanel.cliSearchButton.text"));
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 3;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 6, 0, 0);
        add(cliSearchButton, gridBagConstraints);

        cliStatus.setText(" ");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(2, 6, 0, 0);
        add(cliStatus, gridBagConstraints);

        debuggerLabel.setLabelFor(debuggerField);
        debuggerLabel.setText(org.openide.util.NbBundle.getMessage(ProgramsPanel.class, "ProgramsPanel.debuggerLabel.text"));
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(12, 0, 0, 0);
        add(debuggerLabel, gridBagConstraints);

        debuggerField.setColumns(30);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(12, 6, 0, 0);
        add(debuggerField, gridBagConstraints);

        debuggerBrowseButton.setText(org.openide.util.NbBundle.getMessage(ProgramsPanel.class, "ProgramsPanel.debuggerBrowseButton.text"));
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(12, 6, 0, 0);
        add(debuggerBrowseButton, gridBagConstraints);

        debuggerInstallButton.setText(org.openide.util.NbBundle.getMessage(ProgramsPanel.class, "ProgramsPanel.debuggerInstallButton.text"));
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 3;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(12, 6, 0, 0);
        add(debuggerInstallButton, gridBagConstraints);

        debuggerStatus.setText(" ");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(2, 6, 0, 0);
        add(debuggerStatus, gridBagConstraints);

        msbuildLabel.setLabelFor(msbuildField);
        msbuildLabel.setText(org.openide.util.NbBundle.getMessage(ProgramsPanel.class, "ProgramsPanel.msbuildLabel.text"));
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(12, 0, 0, 0);
        add(msbuildLabel, gridBagConstraints);

        msbuildField.setColumns(30);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(12, 6, 0, 0);
        add(msbuildField, gridBagConstraints);

        msbuildBrowseButton.setText(org.openide.util.NbBundle.getMessage(ProgramsPanel.class, "ProgramsPanel.msbuildBrowseButton.text"));
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(12, 6, 0, 0);
        add(msbuildBrowseButton, gridBagConstraints);

        msbuildStatus.setText(" ");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(2, 6, 0, 0);
        add(msbuildStatus, gridBagConstraints);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 6;
        gridBagConstraints.gridwidth = 4;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weighty = 1.0;
        add(filler, gridBagConstraints);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton cliBrowseButton;
    private javax.swing.JTextField cliField;
    private javax.swing.JLabel cliLabel;
    private javax.swing.JButton cliSearchButton;
    private javax.swing.JLabel cliStatus;
    private javax.swing.JButton debuggerBrowseButton;
    private javax.swing.JTextField debuggerField;
    private javax.swing.JButton debuggerInstallButton;
    private javax.swing.JLabel debuggerLabel;
    private javax.swing.JLabel debuggerStatus;
    private javax.swing.JLabel filler;
    private javax.swing.JButton msbuildBrowseButton;
    private javax.swing.JTextField msbuildField;
    private javax.swing.JLabel msbuildLabel;
    private javax.swing.JLabel msbuildStatus;
    // End of variables declaration//GEN-END:variables
}
