package io.github.chris2011.netbeans.plugins.android.sdk;

import java.io.File;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import org.openide.filesystems.FileChooserBuilder;
import org.openide.util.NbBundle.Messages;

/** Where the Android SDK is (Matisse form). */
@Messages({"MSG_SdkNotFound=No Android SDK found. Choose the folder that contains platform-tools.", "# {0} - folder", "MSG_SdkFound=Found: {0}",
    "MSG_SdkInvalid=This folder has no platform-tools and no emulator."})
final class AndroidOptionsPanel extends javax.swing.JPanel {

    AndroidOptionsPanel() {
        initComponents();
        sdkField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                check();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                check();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                check();
            }
        });
        browseButton.addActionListener(e -> {
            File folder = new FileChooserBuilder(AndroidSdk.class).setDirectoriesOnly(true).showOpenDialog();
            if (folder != null) {
                sdkField.setText(folder.getPath());
            }
        });
    }

    void setSdk(String path) {
        sdkField.setText(path);
        check();
    }

    String sdk() {
        return sdkField.getText().strip();
    }

    boolean isComplete() {
        return sdk().isEmpty() || AndroidSdk.isSdk(new File(sdk()));
    }

    private void check() {
        if (!isComplete()) {
            stateLabel.setText(Bundle.MSG_SdkInvalid());
        } else if (sdk().isEmpty()) {
            AndroidSdk found = AndroidSdk.find("", System.getenv(), new File(System.getProperty("user.home")));
            stateLabel.setText(found == null ? Bundle.MSG_SdkNotFound() : Bundle.MSG_SdkFound(found.folder()));
        } else {
            stateLabel.setText(" ");
        }
        firePropertyChange(AndroidOptionsController.PROP_VALID, null, isComplete());
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        sdkLabel = new javax.swing.JLabel();
        sdkField = new javax.swing.JTextField();
        browseButton = new javax.swing.JButton();
        stateLabel = new javax.swing.JLabel();

        setLayout(new java.awt.GridBagLayout());

        sdkLabel.setLabelFor(sdkField);
        org.openide.awt.Mnemonics.setLocalizedText(sdkLabel, org.openide.util.NbBundle.getMessage(AndroidOptionsPanel.class, "AndroidOptionsPanel.sdkLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 0, 6);
        add(sdkLabel, gridBagConstraints);

        sdkField.setColumns(40);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 6);
        add(sdkField, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(browseButton, org.openide.util.NbBundle.getMessage(AndroidOptionsPanel.class, "AndroidOptionsPanel.browseButton.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 6);
        add(browseButton, gridBagConstraints);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 6);
        add(stateLabel, gridBagConstraints);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton browseButton;
    private javax.swing.JTextField sdkField;
    private javax.swing.JLabel sdkLabel;
    private javax.swing.JLabel stateLabel;
    // End of variables declaration//GEN-END:variables
}
