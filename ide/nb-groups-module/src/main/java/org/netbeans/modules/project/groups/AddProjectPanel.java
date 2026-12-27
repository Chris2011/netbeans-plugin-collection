package org.netbeans.modules.project.groups;

import java.awt.*;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ProjectUtils;
import org.netbeans.api.project.ui.OpenProjects;
import org.openide.filesystems.FileUtil;

public class AddProjectPanel extends JPanel {

    private final JComboBox<String> groupComboBox;
    private final JTextField newGroupField;
    private final JList<ProjectCheckItem> projectList;
    private final DefaultListModel<ProjectCheckItem> projectListModel;
    private final JButton addFromFilesystemButton;

    public AddProjectPanel() {
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Top panel: Group selection
        JPanel topPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        // Group dropdown
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;
        topPanel.add(new JLabel("Gruppe:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        List<String> groups = GroupManager.listGroups();
        groupComboBox = new JComboBox<>(groups.toArray(new String[0]));
        groupComboBox.setEditable(false);
        topPanel.add(groupComboBox, gbc);

        // New group field
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        topPanel.add(new JLabel("Neue Gruppe:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        newGroupField = new JTextField();
        topPanel.add(newGroupField, gbc);

        add(topPanel, BorderLayout.NORTH);

        // Middle panel: Project list with checkboxes
        JPanel middlePanel = new JPanel(new BorderLayout());
        middlePanel.setBorder(BorderFactory.createTitledBorder("Offene Projekte"));

        projectListModel = new DefaultListModel<>();
        projectList = new JList<>(projectListModel);
        projectList.setCellRenderer(new CheckBoxListRenderer());
        projectList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // Add mouse listener to toggle checkboxes
        projectList.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                int index = projectList.locationToIndex(evt.getPoint());
                if (index != -1) {
                    ProjectCheckItem item = projectListModel.getElementAt(index);
                    item.setSelected(!item.isSelected());
                    projectList.repaint();
                }
            }
        });

        // Load open projects
        loadOpenProjects();

        JScrollPane scrollPane = new JScrollPane(projectList);
        scrollPane.setPreferredSize(new Dimension(400, 200));
        middlePanel.add(scrollPane, BorderLayout.CENTER);

        add(middlePanel, BorderLayout.CENTER);

        // Bottom panel: Filesystem button
        JPanel bottomPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        addFromFilesystemButton = new JButton("Projekt vom Dateisystem hinzufügen...");
        addFromFilesystemButton.addActionListener(e -> addFromFilesystem());
        bottomPanel.add(addFromFilesystemButton);

        add(bottomPanel, BorderLayout.SOUTH);
    }

    private void loadOpenProjects() {
        projectListModel.clear();
        Project[] openProjects = OpenProjects.getDefault().getOpenProjects();
        for (Project p : openProjects) {
            String name = ProjectUtils.getInformation(p).getDisplayName();
            File dir = FileUtil.toFile(p.getProjectDirectory());
            if (dir != null) {
                projectListModel.addElement(new ProjectCheckItem(name, dir, false));
            }
        }
    }

    private void addFromFilesystem() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Projekt auswählen");
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);

        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File selectedDir = chooser.getSelectedFile();
            if (selectedDir != null && selectedDir.isDirectory()) {
                projectListModel.addElement(new ProjectCheckItem(selectedDir.getName(), selectedDir, true));
            }
        }
    }

    public String getSelectedGroup() {
        String newGroup = newGroupField.getText().trim();
        if (!newGroup.isEmpty()) {
            return newGroup;
        }
        return (String) groupComboBox.getSelectedItem();
    }

    public List<File> getSelectedProjects() {
        List<File> result = new ArrayList<>();
        for (int i = 0; i < projectListModel.getSize(); i++) {
            ProjectCheckItem item = projectListModel.getElementAt(i);
            if (item.isSelected()) {
                result.add(item.getProjectDir());
            }
        }
        return result;
    }

    // Inner class for project items with checkbox
    private static class ProjectCheckItem {
        private final String name;
        private final File projectDir;
        private boolean selected;

        public ProjectCheckItem(String name, File projectDir, boolean selected) {
            this.name = name;
            this.projectDir = projectDir;
            this.selected = selected;
        }

        public String getName() {
            return name;
        }

        public File getProjectDir() {
            return projectDir;
        }

        public boolean isSelected() {
            return selected;
        }

        public void setSelected(boolean selected) {
            this.selected = selected;
        }

        @Override
        public String toString() {
            return name + " (" + projectDir.getAbsolutePath() + ")";
        }
    }

    // Custom renderer for checkbox list
    private static class CheckBoxListRenderer extends JCheckBox implements ListCellRenderer<ProjectCheckItem> {

        public CheckBoxListRenderer() {
            setOpaque(true);
        }

        @Override
        public Component getListCellRendererComponent(
                JList<? extends ProjectCheckItem> list,
                ProjectCheckItem value,
                int index,
                boolean isSelected,
                boolean cellHasFocus) {

            setText(value.toString());
            setSelected(value.isSelected());

            if (isSelected) {
                setBackground(list.getSelectionBackground());
                setForeground(list.getSelectionForeground());
            } else {
                setBackground(list.getBackground());
                setForeground(list.getForeground());
            }

            return this;
        }
    }
}
