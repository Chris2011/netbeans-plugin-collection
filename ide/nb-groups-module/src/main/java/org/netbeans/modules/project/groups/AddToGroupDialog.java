package org.netbeans.modules.project.groups;

import java.awt.*;
import java.util.List;
import javax.swing.*;
import org.openide.util.NbBundle;

@NbBundle.Messages({
    "AddToGroupDialog_Title=Zu Gruppe hinzufügen",
    "AddToGroupDialog_SelectGroup=Bestehende Gruppe auswählen:",
    "AddToGroupDialog_OrCreateNew=Oder neue Gruppe erstellen:",
    "AddToGroupDialog_GroupName=Gruppenname:",
    "AddToGroupDialog_NewGroupPlaceholder=Name für neue Gruppe eingeben...",
    "AddToGroupDialog_NoGroups=Keine Gruppen vorhanden"
})
public class AddToGroupDialog extends JPanel {

    private final JRadioButton existingGroupRadio;
    private final JRadioButton newGroupRadio;
    private final JComboBox<String> groupComboBox;
    private final JTextField newGroupField;
    private final ButtonGroup buttonGroup;

    public AddToGroupDialog() {
        setLayout(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        // Load existing groups
        List<String> groups = GroupManager.listGroups();
        boolean hasGroups = !groups.isEmpty();

        // Radio button for existing group
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        existingGroupRadio = new JRadioButton(Bundle.AddToGroupDialog_SelectGroup());
        existingGroupRadio.setSelected(hasGroups);
        existingGroupRadio.setEnabled(hasGroups);
        add(existingGroupRadio, gbc);

        // ComboBox for existing groups
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(0, 30, 5, 5);

        if (hasGroups) {
            groupComboBox = new JComboBox<>(groups.toArray(new String[0]));
        } else {
            groupComboBox = new JComboBox<>(new String[]{Bundle.AddToGroupDialog_NoGroups()});
            groupComboBox.setEnabled(false);
        }

        groupComboBox.setPreferredSize(new Dimension(300, groupComboBox.getPreferredSize().height));
        add(groupComboBox, gbc);

        // Separator
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(15, 5, 10, 5);
        add(new JSeparator(), gbc);

        // Radio button for new group
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 2;
        gbc.insets = new Insets(5, 5, 5, 5);
        newGroupRadio = new JRadioButton(Bundle.AddToGroupDialog_OrCreateNew());
        newGroupRadio.setSelected(!hasGroups);
        add(newGroupRadio, gbc);

        // Text field for new group name
        gbc.gridx = 0;
        gbc.gridy = 4;
        gbc.gridwidth = 1;
        gbc.weightx = 0;
        gbc.insets = new Insets(0, 30, 5, 5);
        add(new JLabel(Bundle.AddToGroupDialog_GroupName()), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(0, 5, 5, 5);
        newGroupField = new JTextField(20);
        newGroupField.putClientProperty("JTextField.placeholderText", Bundle.AddToGroupDialog_NewGroupPlaceholder());
        add(newGroupField, gbc);

        // Button group
        buttonGroup = new ButtonGroup();
        buttonGroup.add(existingGroupRadio);
        buttonGroup.add(newGroupRadio);

        // Add listeners to enable/disable components
        existingGroupRadio.addActionListener(e -> updateComponentState());
        newGroupRadio.addActionListener(e -> updateComponentState());

        updateComponentState();
    }

    private void updateComponentState() {
        boolean existingSelected = existingGroupRadio.isSelected();
        groupComboBox.setEnabled(existingSelected && groupComboBox.getItemCount() > 0
            && !Bundle.AddToGroupDialog_NoGroups().equals(groupComboBox.getItemAt(0)));
        newGroupField.setEnabled(!existingSelected);

        if (!existingSelected) {
            newGroupField.requestFocusInWindow();
        }
    }

    /**
     * Returns the selected or entered group name, or null if invalid
     */
    public String getGroupName() {
        if (newGroupRadio.isSelected()) {
            String name = newGroupField.getText().trim();
            return name.isEmpty() ? null : name;
        } else if (existingGroupRadio.isSelected()) {
            Object selected = groupComboBox.getSelectedItem();
            if (selected != null && !Bundle.AddToGroupDialog_NoGroups().equals(selected)) {
                return selected.toString();
            }
        }
        return null;
    }

    /**
     * Returns true if a new group should be created
     */
    public boolean isCreatingNewGroup() {
        return newGroupRadio.isSelected();
    }
}
