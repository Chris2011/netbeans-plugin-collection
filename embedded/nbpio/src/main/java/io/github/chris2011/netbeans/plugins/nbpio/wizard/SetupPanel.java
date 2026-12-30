package io.github.chris2011.netbeans.plugins.nbpio.wizard;

import io.github.chris2011.netbeans.plugins.nbpio.cli.Board;
import io.github.chris2011.netbeans.plugins.nbpio.examples.ArduinoExample;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JComboBox;
import javax.swing.event.ChangeListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import org.jdesktop.swingx.autocomplete.AutoCompleteDecorator;
import org.openide.filesystems.FileChooserBuilder;
import org.openide.util.ChangeSupport;
import org.openide.util.NbBundle.Messages;

/** Name, location, board and example of a new project (Matisse form). Platform, board and framework depend on each other. */
@Messages({
    "ERR_Name=Enter a name that is a valid folder name.",
    "ERR_Location=The project location is not a folder.",
    "ERR_Exists=The project folder already exists and is not empty.",
    "LBL_NoExample=Empty sketch"
})
final class SetupPanel extends javax.swing.JPanel {

    private final ChangeSupport changes = new ChangeSupport(this);
    private Map<String, List<Board>> boards = Map.of();

    SetupPanel() {
        initComponents();
        for (JComboBox<?> combo : List.of(platformCombo, boardCombo, exampleCombo)) {
            AutoCompleteDecorator.decorate(combo);
        }
        DocumentListener listener = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                showFolder();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                showFolder();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
            }
        };
        nameField.getDocument().addDocumentListener(listener);
        locationField.getDocument().addDocumentListener(listener);
        browseButton.addActionListener(e -> browse());
        platformCombo.addActionListener(e -> showBoards());
        boardCombo.addActionListener(e -> showFrameworks());
        frameworkCombo.addActionListener(e -> showExamples());
        showExamples();
    }

    void addChangeListener(ChangeListener listener) {
        changes.addChangeListener(listener);
    }

    /** Fills in the location and a name that is free there. */
    void setLocation(File location) {
        String name = "PlatformIOProject";
        for (int i = 1; new File(location, name).exists(); i++) {
            name = "PlatformIOProject" + i;
        }
        locationField.setText(location.getPath());
        nameField.setText(name);
    }

    void setExamples(List<ArduinoExample> examples) {
        DefaultComboBoxModel<Object> model = new DefaultComboBoxModel<>();
        model.addElement(Bundle.LBL_NoExample());
        model.addAll(examples);
        exampleCombo.setModel(model);
    }

    /** Starts with the Arduino Uno, the board most people begin with. */
    void setBoards(List<Board> all) {
        boards = all.stream().collect(Collectors.groupingBy(Board::platform, TreeMap::new, Collectors.toList()));
        platformCombo.setModel(new DefaultComboBoxModel<>(boards.keySet().toArray(String[]::new)));
        all.stream().filter(b -> b.id().equals("uno")).findAny()
                .ifPresent(uno -> platformCombo.setSelectedItem(uno.platform()));
        platformCombo.setEnabled(!all.isEmpty());
        boardCombo.setEnabled(!all.isEmpty());
        showBoards();
        all.stream().filter(b -> b.id().equals("uno")).findAny().ifPresent(boardCombo::setSelectedItem);
    }

    /** What is wrong with name and location, null: nothing. */
    String problem() {
        String name = nameField.getText().strip();
        if (name.isEmpty() || name.endsWith(".") || name.matches(".*[\\\\/:*?\"<>|].*")) {
            return Bundle.ERR_Name();
        }
        if (!new File(locationField.getText().strip()).isDirectory()) {
            return Bundle.ERR_Location();
        }
        File folder = folder();
        String[] content = folder.list();
        return folder.isFile() || content != null && content.length > 0 ? Bundle.ERR_Exists() : null;
    }

    boolean hasBoard() {
        return boardCombo.getSelectedItem() instanceof Board;
    }

    ProjectCreator.Request request() {
        Object example = exampleCombo.isEnabled() ? exampleCombo.getSelectedItem() : null;
        return new ProjectCreator.Request(folder().toPath().toAbsolutePath(), (Board) boardCombo.getSelectedItem(),
                (String) frameworkCombo.getSelectedItem(), example instanceof ArduinoExample e ? e : null);
    }

    private File folder() {
        return new File(locationField.getText().strip(), nameField.getText().strip());
    }

    private void showFolder() {
        folderField.setText(folder().getPath());
        changes.fireChange();
    }

    private void showBoards() {
        List<Board> ofPlatform = boards.getOrDefault((String) platformCombo.getSelectedItem(), List.of());
        boardCombo.setModel(new DefaultComboBoxModel<>(ofPlatform.toArray(Board[]::new)));
        showFrameworks();
    }

    private void showFrameworks() {
        List<String> frameworks = boardCombo.getSelectedItem() instanceof Board b ? b.frameworks() : List.of();
        Object before = frameworkCombo.getSelectedItem();
        frameworkCombo.setModel(new DefaultComboBoxModel<>(frameworks.toArray(String[]::new)));
        frameworkCombo.setSelectedItem(before != null && frameworks.contains(before) ? before
                : frameworks.contains(ProjectCreator.ARDUINO) ? ProjectCreator.ARDUINO : frameworkCombo.getItemAt(0));
        frameworkCombo.setEnabled(!frameworks.isEmpty());
        showExamples();
        changes.fireChange();
    }

    private void showExamples() {
        exampleCombo.setEnabled(ProjectCreator.ARDUINO.equals(frameworkCombo.getSelectedItem()));
    }

    private void browse() {
        File location = new FileChooserBuilder(SetupPanel.class).setDirectoriesOnly(true)
                .setDefaultWorkingDirectory(new File(locationField.getText())).forceUseOfDefaultWorkingDirectory(true)
                .showOpenDialog();
        if (location != null) {
            locationField.setText(location.getPath());
        }
    }

    /** This method is called from within the constructor to initialize the form.
     * WARNING: Do NOT modify this code. The content of this method is always regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        nameLabel = new javax.swing.JLabel();
        nameField = new javax.swing.JTextField();
        locationLabel = new javax.swing.JLabel();
        locationField = new javax.swing.JTextField();
        browseButton = new javax.swing.JButton();
        folderLabel = new javax.swing.JLabel();
        folderField = new javax.swing.JTextField();
        platformLabel = new javax.swing.JLabel();
        platformCombo = new javax.swing.JComboBox<>();
        boardLabel = new javax.swing.JLabel();
        boardCombo = new javax.swing.JComboBox<>();
        frameworkLabel = new javax.swing.JLabel();
        frameworkCombo = new javax.swing.JComboBox<>();
        exampleLabel = new javax.swing.JLabel();
        exampleCombo = new javax.swing.JComboBox<>();
        filler = new javax.swing.JPanel();

        setLayout(new java.awt.GridBagLayout());

        nameLabel.setLabelFor(nameField);
        org.openide.awt.Mnemonics.setLocalizedText(nameLabel, org.openide.util.NbBundle.getMessage(SetupPanel.class, "SetupPanel.nameLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(0, 0, 0, 12);
        add(nameLabel, gridBagConstraints);

        nameField.setColumns(30);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        add(nameField, gridBagConstraints);

        locationLabel.setLabelFor(locationField);
        org.openide.awt.Mnemonics.setLocalizedText(locationLabel, org.openide.util.NbBundle.getMessage(SetupPanel.class, "SetupPanel.locationLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 12);
        add(locationLabel, gridBagConstraints);

        locationField.setColumns(30);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 0);
        add(locationField, gridBagConstraints);

        org.openide.awt.Mnemonics.setLocalizedText(browseButton, org.openide.util.NbBundle.getMessage(SetupPanel.class, "SetupPanel.browseButton.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 2;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 6, 0, 0);
        add(browseButton, gridBagConstraints);

        folderLabel.setLabelFor(folderField);
        org.openide.awt.Mnemonics.setLocalizedText(folderLabel, org.openide.util.NbBundle.getMessage(SetupPanel.class, "SetupPanel.folderLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 12);
        add(folderLabel, gridBagConstraints);

        folderField.setEditable(false);
        folderField.setColumns(30);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 0);
        add(folderField, gridBagConstraints);

        platformLabel.setLabelFor(platformCombo);
        org.openide.awt.Mnemonics.setLocalizedText(platformLabel, org.openide.util.NbBundle.getMessage(SetupPanel.class, "SetupPanel.platformLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(18, 0, 0, 12);
        add(platformLabel, gridBagConstraints);

        platformCombo.setEnabled(false);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(18, 0, 0, 0);
        add(platformCombo, gridBagConstraints);

        boardLabel.setLabelFor(boardCombo);
        org.openide.awt.Mnemonics.setLocalizedText(boardLabel, org.openide.util.NbBundle.getMessage(SetupPanel.class, "SetupPanel.boardLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 12);
        add(boardLabel, gridBagConstraints);

        boardCombo.setEnabled(false);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 4;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 0);
        add(boardCombo, gridBagConstraints);

        frameworkLabel.setLabelFor(frameworkCombo);
        org.openide.awt.Mnemonics.setLocalizedText(frameworkLabel, org.openide.util.NbBundle.getMessage(SetupPanel.class, "SetupPanel.frameworkLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 12);
        add(frameworkLabel, gridBagConstraints);

        frameworkCombo.setEnabled(false);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 5;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 0);
        add(frameworkCombo, gridBagConstraints);

        exampleLabel.setLabelFor(exampleCombo);
        org.openide.awt.Mnemonics.setLocalizedText(exampleLabel, org.openide.util.NbBundle.getMessage(SetupPanel.class, "SetupPanel.exampleLabel.text")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 6;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 12);
        add(exampleLabel, gridBagConstraints);

        exampleCombo.setToolTipText(org.openide.util.NbBundle.getMessage(SetupPanel.class, "SetupPanel.exampleCombo.toolTipText")); // NOI18N
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 6;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(6, 0, 0, 0);
        add(exampleCombo, gridBagConstraints);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 7;
        gridBagConstraints.gridwidth = 3;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.WEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        add(filler, gridBagConstraints);
    }// </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JComboBox<Board> boardCombo;
    private javax.swing.JLabel boardLabel;
    private javax.swing.JButton browseButton;
    private javax.swing.JComboBox<Object> exampleCombo;
    private javax.swing.JLabel exampleLabel;
    private javax.swing.JPanel filler;
    private javax.swing.JTextField folderField;
    private javax.swing.JLabel folderLabel;
    private javax.swing.JComboBox<String> frameworkCombo;
    private javax.swing.JLabel frameworkLabel;
    private javax.swing.JTextField locationField;
    private javax.swing.JLabel locationLabel;
    private javax.swing.JTextField nameField;
    private javax.swing.JLabel nameLabel;
    private javax.swing.JComboBox<String> platformCombo;
    private javax.swing.JLabel platformLabel;
    // End of variables declaration//GEN-END:variables
}
