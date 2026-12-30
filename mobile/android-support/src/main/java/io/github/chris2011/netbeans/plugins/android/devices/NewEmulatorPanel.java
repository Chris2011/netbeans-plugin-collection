package io.github.chris2011.netbeans.plugins.android.devices;

import java.awt.EventQueue;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.DefaultComboBoxModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Name, system and size of a new emulator (Matisse form). */
final class NewEmulatorPanel extends javax.swing.JPanel {

    private static final String USUAL_PROFILE = "medium_phone";

    private List<String> taken = List.of();
    private Consumer<Boolean> validListener = valid -> { };

    NewEmulatorPanel() {
        initComponents();
        nameField.getDocument().addDocumentListener(new DocumentListener() {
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
    }

    void show(List<String> systemImages, List<String> takenNames) {
        taken = takenNames;
        imageCombo.setModel(new DefaultComboBoxModel<>(systemImages.toArray(String[]::new)));
    }

    /** From any thread: the profiles come later than the dialog. */
    void showProfiles(List<String> profiles) {
        EventQueue.invokeLater(() -> {
            profileCombo.setModel(new DefaultComboBoxModel<>(profiles.toArray(String[]::new)));
            profileCombo.setSelectedItem(USUAL_PROFILE);
            check();
        });
    }

    void setValidListener(Consumer<Boolean> listener) {
        validListener = listener;
        check();
    }

    private void check() {
        validListener.accept(isNameValid(emulatorName(), taken) && imageCombo.getSelectedItem() != null && profileCombo.getSelectedItem() != null);
    }

    static boolean isNameValid(String name, List<String> taken) {
        return name.matches("[A-Za-z0-9._][A-Za-z0-9._-]*") && !taken.contains(name);
    }

    String emulatorName() {
        return nameField.getText().strip();
    }

    String systemImage() {
        return (String) imageCombo.getSelectedItem();
    }

    String profile() {
        return (String) profileCombo.getSelectedItem();
    }

    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        nameLabel = new javax.swing.JLabel();
        nameField = new javax.swing.JTextField();
        imageLabel = new javax.swing.JLabel();
        imageCombo = new javax.swing.JComboBox<>();
        profileLabel = new javax.swing.JLabel();
        profileCombo = new javax.swing.JComboBox<>();

        setLayout(new java.awt.GridBagLayout());

        nameLabel.setLabelFor(nameField);
        org.openide.awt.Mnemonics.setLocalizedText(nameLabel, org.openide.util.NbBundle.getMessage(NewEmulatorPanel.class, "NewEmulatorPanel.nameLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 12, 0, 12);
        add(nameLabel, gridBagConstraints);

        nameField.setColumns(30);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 12);
        add(nameField, gridBagConstraints);

        imageLabel.setLabelFor(imageCombo);
        org.openide.awt.Mnemonics.setLocalizedText(imageLabel, org.openide.util.NbBundle.getMessage(NewEmulatorPanel.class, "NewEmulatorPanel.imageLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 12, 0, 12);
        add(imageLabel, gridBagConstraints);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 12);
        add(imageCombo, gridBagConstraints);

        profileLabel.setLabelFor(profileCombo);
        org.openide.awt.Mnemonics.setLocalizedText(profileLabel, org.openide.util.NbBundle.getMessage(NewEmulatorPanel.class, "NewEmulatorPanel.profileLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 12, 0, 12);
        add(profileLabel, gridBagConstraints);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 12);
        add(profileCombo, gridBagConstraints);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JComboBox<String> imageCombo;
    private javax.swing.JLabel imageLabel;
    private javax.swing.JTextField nameField;
    private javax.swing.JLabel nameLabel;
    private javax.swing.JComboBox<String> profileCombo;
    private javax.swing.JLabel profileLabel;
    // End of variables declaration//GEN-END:variables
}
