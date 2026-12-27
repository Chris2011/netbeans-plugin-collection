package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal;

import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import org.netbeans.spi.project.ui.support.ProjectChooser;
import org.openide.WizardDescriptor;
import org.openide.filesystems.FileUtil;
import org.openide.util.HelpCtx;

/**
 * Second wizard panel for configuring project details.
 */
public class ProjectConfigurationWizardPanel implements WizardDescriptor.Panel<WizardDescriptor> {

    private ProjectConfigurationVisualPanel component;
    private WizardDescriptor wizard;

    @Override
    public Component getComponent() {
        if (component == null) {
            component = new ProjectConfigurationVisualPanel(this);
        }
        return component;
    }

    @Override
    public HelpCtx getHelp() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public boolean isValid() {
        return component != null && component.isValid();
    }

    @Override
    public void addChangeListener(javax.swing.event.ChangeListener l) {
        this.changeListener = l;
        if (component != null) {
            component.addChangeListener(l);
        }
    }

    @Override
    public void removeChangeListener(javax.swing.event.ChangeListener l) {
        if (this.changeListener == l) {
            this.changeListener = null;
        }
        if (component != null) {
            component.removeChangeListener(l);
        }
    }

    @Override
    public void readSettings(WizardDescriptor wiz) {
        this.wizard = wiz;
        if (component != null) {
            component.readSettings(wiz);
        }
    }

    @Override
    public void storeSettings(WizardDescriptor wiz) {
        if (component != null) {
            component.storeSettings(wiz);
        }
    }

    void fireChangeEvent() {
        // Notify wizard that validation state changed
        if (changeListener != null) {
            changeListener.stateChanged(new javax.swing.event.ChangeEvent(this));
        }
    }

    private javax.swing.event.ChangeListener changeListener;

    /**
     * Visual panel for project configuration.
     */
    static class ProjectConfigurationVisualPanel extends JPanel {

        private final ProjectConfigurationWizardPanel wizardPanel;
        private JTextField projectNameField;
        private JComboBox<String> languageCombo;
        private DotNetTemplate selectedTemplate;
        private javax.swing.event.ChangeListener changeListener;
        private Map<String, Component> parameterComponents = new HashMap<>(); // Dynamic parameter fields
        private int currentRow = 0;

        // Solution configuration fields
        private JRadioButton createSolutionWithProjectRadio;
        private JRadioButton createProjectOnlyRadio;
        private JRadioButton createSolutionOnlyRadio;
        private JRadioButton addToExistingSolutionRadio;
        private JTextField solutionNameField;
        private JTextField solutionDirectoryField;
        private JButton browseButton;
        private JCheckBox sameDirectoryCheck;
        private JTextField existingSolutionField;
        private JButton browseSolutionButton;

        public ProjectConfigurationVisualPanel(ProjectConfigurationWizardPanel wizardPanel) {
            this.wizardPanel = wizardPanel;
            initComponents();
        }

        private void initComponents() {
            setLayout(new GridBagLayout());
            currentRow = 0;

            // Show loading message initially
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridy = 0;
            gbc.gridwidth = 3;
            gbc.anchor = GridBagConstraints.CENTER;
            gbc.fill = GridBagConstraints.BOTH;
            gbc.weightx = 1.0;
            gbc.weighty = 1.0;

            JLabel loadingLabel = new JLabel("Loading template configuration...", JLabel.CENTER);
            add(loadingLabel, gbc);

            // The actual UI will be built in readSettings() when template data is available
        }

        private void addSectionHeader(String title) {
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridy = currentRow;
            gbc.gridwidth = 3;
            gbc.anchor = GridBagConstraints.NORTHWEST;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.insets = new Insets(currentRow == 0 ? 5 : 15, 10, 5, 10);

            JLabel headerLabel = new JLabel("<html><b>" + title + "</b></html>");
            add(headerLabel, gbc);

            currentRow++;
        }

        private void addSolutionModeOptions() {
            ButtonGroup modeGroup = new ButtonGroup();

            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridwidth = 3;
            gbc.anchor = GridBagConstraints.NORTHWEST;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.insets = new Insets(5, 20, 2, 10);

            // Create solution with project (default)
            gbc.gridy = currentRow++;
            createSolutionWithProjectRadio = new JRadioButton("Create new solution with project", true);
            createSolutionWithProjectRadio.addActionListener(this::solutionModeChanged);
            modeGroup.add(createSolutionWithProjectRadio);
            add(createSolutionWithProjectRadio, gbc);

            // Create project only
            gbc.gridy = currentRow++;
            createProjectOnlyRadio = new JRadioButton("Create project only (no solution file)");
            createProjectOnlyRadio.addActionListener(this::solutionModeChanged);
            modeGroup.add(createProjectOnlyRadio);
            add(createProjectOnlyRadio, gbc);

            // Create solution only
            gbc.gridy = currentRow++;
            createSolutionOnlyRadio = new JRadioButton("Create empty solution only");
            createSolutionOnlyRadio.addActionListener(this::solutionModeChanged);
            modeGroup.add(createSolutionOnlyRadio);
            add(createSolutionOnlyRadio, gbc);

            // Add to existing solution
            gbc.gridy = currentRow++;
            addToExistingSolutionRadio = new JRadioButton("Add project to existing solution");
            addToExistingSolutionRadio.addActionListener(this::solutionModeChanged);
            modeGroup.add(addToExistingSolutionRadio);
            add(addToExistingSolutionRadio, gbc);
        }

        private void addSolutionDirectoryField() {
            GridBagConstraints gbc = new GridBagConstraints();

            // Label
            gbc.gridx = 0;
            gbc.gridy = currentRow;
            gbc.anchor = GridBagConstraints.NORTHWEST;
            gbc.insets = new Insets(5, 10, 5, 5);
            add(new JLabel("Directory:"), gbc);

            // TextField
            gbc.gridx = 1;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.weightx = 1.0;
            gbc.insets = new Insets(5, 5, 5, 5);
            solutionDirectoryField = new JTextField(getDefaultSolutionDirectory(), 20);
            solutionDirectoryField.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) { fireChange(); }
                @Override
                public void removeUpdate(DocumentEvent e) { fireChange(); }
                @Override
                public void changedUpdate(DocumentEvent e) { fireChange(); }
            });
            add(solutionDirectoryField, gbc);

            // Browse button
            gbc.gridx = 2;
            gbc.fill = GridBagConstraints.NONE;
            gbc.weightx = 0.0;
            gbc.insets = new Insets(5, 5, 5, 10);
            browseButton = new JButton("Browse...");
            browseButton.addActionListener(this::browseForDirectory);
            add(browseButton, gbc);

            currentRow++;
        }

        private void addSameDirectoryCheckbox() {
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridy = currentRow;
            gbc.gridwidth = 3;
            gbc.anchor = GridBagConstraints.NORTHWEST;
            gbc.insets = new Insets(5, 20, 5, 10);

            sameDirectoryCheck = new JCheckBox("Place solution and project in the same directory");
            sameDirectoryCheck.addActionListener(e -> fireChange());
            add(sameDirectoryCheck, gbc);

            currentRow++;
        }

        private void addExistingSolutionField() {
            GridBagConstraints gbc = new GridBagConstraints();

            // Label
            gbc.gridx = 0;
            gbc.gridy = currentRow;
            gbc.anchor = GridBagConstraints.NORTHWEST;
            gbc.insets = new Insets(5, 10, 5, 5);
            JLabel existingSolutionLabel = new JLabel("Existing Solution:");
            add(existingSolutionLabel, gbc);

            // TextField
            gbc.gridx = 1;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.weightx = 1.0;
            gbc.insets = new Insets(5, 5, 5, 5);
            existingSolutionField = new JTextField(20);
            existingSolutionField.setEnabled(false);
            add(existingSolutionField, gbc);

            // Browse button
            gbc.gridx = 2;
            gbc.fill = GridBagConstraints.NONE;
            gbc.weightx = 0.0;
            gbc.insets = new Insets(5, 5, 5, 10);
            browseSolutionButton = new JButton("Browse...");
            browseSolutionButton.setEnabled(false);
            browseSolutionButton.addActionListener(this::browseForSolution);
            add(browseSolutionButton, gbc);

            currentRow++;

            // Initially hide these
            existingSolutionLabel.setVisible(false);
            existingSolutionField.setVisible(false);
            browseSolutionButton.setVisible(false);
        }

        private void addFinalSpacer() {
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.gridx = 0;
            gbc.gridy = currentRow;
            gbc.gridwidth = 3;
            gbc.fill = GridBagConstraints.BOTH;
            gbc.weightx = 1.0;
            gbc.weighty = 1.0;
            JPanel spacer = new JPanel();
            spacer.setOpaque(false);
            add(spacer, gbc);
        }

        private JTextField createProjectNameField() {
            JTextField field = new JTextField("MyProject", 20);
            field.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) { fireChange(); }
                @Override
                public void removeUpdate(DocumentEvent e) { fireChange(); }
                @Override
                public void changedUpdate(DocumentEvent e) { fireChange(); }
            });
            return field;
        }

        private JComboBox<String> createLanguageCombo() {
            JComboBox<String> combo = new JComboBox<>(new String[]{"C#"});
            combo.addActionListener(e -> fireChange());
            return combo;
        }

        private JTextField createSolutionNameField() {
            JTextField field = new JTextField("MySolution", 20);
            field.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) { fireChange(); }
                @Override
                public void removeUpdate(DocumentEvent e) { fireChange(); }
                @Override
                public void changedUpdate(DocumentEvent e) { fireChange(); }
            });
            return field;
        }

        private String getDefaultSolutionDirectory() {
            File projectsDir = ProjectChooser.getProjectsFolder();
            return projectsDir != null ? projectsDir.getAbsolutePath() : System.getProperty("user.home");
        }

        private void solutionModeChanged(ActionEvent e) {
            // Show/hide fields based on selected mode
            boolean isAddToExisting = addToExistingSolutionRadio.isSelected();
            boolean isCreateSolutionOnly = createSolutionOnlyRadio.isSelected();
            boolean isCreateProjectOnly = createProjectOnlyRadio.isSelected();

            // Project name is disabled when creating solution only
            if (projectNameField != null) {
                projectNameField.setEnabled(!isCreateSolutionOnly);
            }

            // Solution name is always enabled except for "add to existing"
            if (solutionNameField != null) {
                solutionNameField.setEnabled(!isAddToExisting);
            }

            // Show existing solution field only when adding to existing
            Component[] components = getComponents();
            for (Component comp : components) {
                if (comp instanceof JLabel) {
                    JLabel label = (JLabel) comp;
                    if (label.getText().equals("Existing Solution:")) {
                        label.setVisible(isAddToExisting);
                    }
                }
            }
            if (existingSolutionField != null) {
                existingSolutionField.setVisible(isAddToExisting);
                existingSolutionField.setEnabled(isAddToExisting);
            }
            if (browseSolutionButton != null) {
                browseSolutionButton.setVisible(isAddToExisting);
                browseSolutionButton.setEnabled(isAddToExisting);
            }

            // Same directory checkbox is hidden for "add to existing" and "project only"
            if (sameDirectoryCheck != null) {
                sameDirectoryCheck.setVisible(!isAddToExisting && !isCreateProjectOnly);
            }

            fireChange();
            revalidate();
            repaint();
        }

        private void browseForDirectory(ActionEvent e) {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            chooser.setCurrentDirectory(new File(solutionDirectoryField.getText()));

            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                solutionDirectoryField.setText(chooser.getSelectedFile().getAbsolutePath());
            }
        }

        private void browseForSolution(ActionEvent e) {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
            chooser.setFileFilter(new javax.swing.filechooser.FileFilter() {
                @Override
                public boolean accept(File f) {
                    return f.isDirectory() || f.getName().endsWith(".sln");
                }

                @Override
                public String getDescription() {
                    return "Solution Files (*.sln)";
                }
            });

            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                existingSolutionField.setText(chooser.getSelectedFile().getAbsolutePath());
            }
        }

        private void addField(String label, Component component) {
            GridBagConstraints gbc = new GridBagConstraints();

            // Label
            gbc.gridx = 0;
            gbc.gridy = currentRow;
            gbc.anchor = GridBagConstraints.NORTHWEST;
            gbc.insets = new Insets(5, 10, 5, 5);
            add(new JLabel(label), gbc);

            // Component - spans 2 columns to account for optional browse button column
            gbc.gridx = 1;
            gbc.gridwidth = 2;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.weightx = 1.0;
            gbc.anchor = GridBagConstraints.NORTHWEST;
            gbc.insets = new Insets(5, 5, 5, 10);
            add(component, gbc);

            currentRow++;
        }

        private void buildDynamicUI(List<DotNetTemplateParameter> parameters) {
            System.out.println("[ProjectConfig Panel] Building dynamic UI for " + parameters.size() + " parameters");
            System.out.println("[ProjectConfig Panel] Current component count: " + getComponentCount());

            // Clear ALL components and rebuild from scratch
            removeAll();
            parameterComponents.clear();
            currentRow = 0;

            // === PROJECT CONFIGURATION SECTION ===
            addSectionHeader("Project Configuration");

            // Re-add static project fields
            addField("Project Name:", projectNameField = createProjectNameField());
            addField("Language:", languageCombo = createLanguageCombo());

            // Add dynamic parameter fields
            for (DotNetTemplateParameter param : parameters) {
                System.out.println("[ProjectConfig Panel]   Adding field for: " + param.getName());

                Component component = createComponentForParameter(param);
                if (component != null) {
                    parameterComponents.put(param.getName(), component);
                    addField(param.getName() + ":", component);
                }
            }

            // === SOLUTION CONFIGURATION SECTION ===
            addSectionHeader("Solution Configuration");

            // Solution mode radio buttons
            addSolutionModeOptions();

            // Solution name
            addField("Solution Name:", solutionNameField = createSolutionNameField());

            // Solution directory
            addSolutionDirectoryField();

            // Same directory checkbox
            addSameDirectoryCheckbox();

            // Existing solution field (initially hidden)
            addExistingSolutionField();

            // Add spacer at bottom to push everything to the top
            addFinalSpacer();

            // Force immediate UI update
            invalidate();
            revalidate();
            repaint();

            // Also force parent to update
            if (getParent() != null) {
                getParent().revalidate();
                getParent().repaint();
            }

            System.out.println("[ProjectConfig Panel] Dynamic UI built successfully");
        }

        private Component createComponentForParameter(DotNetTemplateParameter param) {
            if (param.isBoolean()) {
                JCheckBox checkbox = new JCheckBox();
                checkbox.setSelected(param.getDefaultValue() != null && param.getDefaultValue().equalsIgnoreCase("true"));
                checkbox.addActionListener(e -> fireChange());
                return checkbox;
            } else if (param.isChoice()) {
                JComboBox<String> combo = new JComboBox<>();
                for (String choice : param.getChoices()) {
                    combo.addItem(choice);
                }
                if (param.getDefaultValue() != null) {
                    combo.setSelectedItem(param.getDefaultValue());
                }
                combo.addActionListener(e -> fireChange());
                return combo;
            } else {
                // Default: text field
                JTextField field = new JTextField(param.getDefaultValue() != null ? param.getDefaultValue() : "", 20);
                field.setToolTipText(param.getDescription());
                field.getDocument().addDocumentListener(new DocumentListener() {
                    @Override
                    public void insertUpdate(DocumentEvent e) { fireChange(); }
                    @Override
                    public void removeUpdate(DocumentEvent e) { fireChange(); }
                    @Override
                    public void changedUpdate(DocumentEvent e) { fireChange(); }
                });
                return field;
            }
        }

        private void fireChange() {
            if (changeListener != null) {
                changeListener.stateChanged(new javax.swing.event.ChangeEvent(this));
            }
        }

        public boolean isValid() {
            // Null check to prevent NPE during component initialization
            if (projectNameField == null) {
                return false;
            }

            // Determine selected mode
            boolean isCreateSolutionOnly = createSolutionOnlyRadio != null && createSolutionOnlyRadio.isSelected();
            boolean isCreateProjectOnly = createProjectOnlyRadio != null && createProjectOnlyRadio.isSelected();
            boolean isAddToExisting = addToExistingSolutionRadio != null && addToExistingSolutionRadio.isSelected();

            // Validate project name (not required if creating solution only)
            if (!isCreateSolutionOnly) {
                String projectName = projectNameField.getText().trim();
                if (projectName.isEmpty() || !isValidProjectName(projectName)) {
                    return false;
                }
            }

            // Validate solution name (not required if adding to existing)
            if (!isAddToExisting && solutionNameField != null) {
                String solutionName = solutionNameField.getText().trim();
                if (solutionName.isEmpty() || !isValidProjectName(solutionName)) {
                    return false;
                }
            }

            // Validate solution directory
            if (solutionDirectoryField != null) {
                String dirPath = solutionDirectoryField.getText().trim();
                if (dirPath.isEmpty()) {
                    return false;
                }
            }

            // Validate existing solution path if adding to existing
            if (isAddToExisting && existingSolutionField != null) {
                String existingSolutionPath = existingSolutionField.getText().trim();
                if (existingSolutionPath.isEmpty() || !existingSolutionPath.endsWith(".sln")) {
                    return false;
                }
            }

            return true;
        }

        private boolean isValidProjectName(String name) {
            // Basic validation - no invalid file system characters
            if (name.isEmpty()) return false;

            String invalidChars = "<>:\"/\\|?*";
            for (char c : invalidChars.toCharArray()) {
                if (name.indexOf(c) >= 0) return false;
            }

            return true;
        }

        public void addChangeListener(javax.swing.event.ChangeListener l) {
            this.changeListener = l;
        }

        public void removeChangeListener(javax.swing.event.ChangeListener l) {
            if (this.changeListener == l) {
                this.changeListener = null;
            }
        }

        public void readSettings(WizardDescriptor wizard) {
            System.out.println("[ProjectConfig Panel] ========================================");
            System.out.println("[ProjectConfig Panel] readSettings() called");

            if (wizard == null) {
                System.out.println("[ProjectConfig Panel] ERROR: wizard is null!");
                return;
            }

            // Update UI based on selected template
            selectedTemplate = (DotNetTemplate) wizard.getProperty("projectTemplate");
            System.out.println("[ProjectConfig Panel] Selected template: " + (selectedTemplate != null ? selectedTemplate.getDisplayName() : "null"));

            // Build dynamic UI based on template parameters
            System.out.println("[ProjectConfig Panel] Checking for template parameters...");
            Object paramsObj = wizard.getProperty("templateParameters");

            List<DotNetTemplateParameter> parameters = new java.util.ArrayList<>();
            if (paramsObj instanceof List) {
                @SuppressWarnings("unchecked")
                List<DotNetTemplateParameter> paramsList = (List<DotNetTemplateParameter>) paramsObj;
                parameters.addAll(paramsList);
                System.out.println("[ProjectConfig Panel] Found " + parameters.size() + " template parameters");
            } else {
                System.out.println("[ProjectConfig Panel] No template parameters found, using empty list");
            }

            // ALWAYS build UI - this creates all fields including projectNameField and languageCombo
            System.out.println("[ProjectConfig Panel] Building UI...");
            buildDynamicUI(parameters);
            System.out.println("[ProjectConfig Panel] UI built, now applying template-specific values");

            // NOW apply template-specific values (AFTER buildDynamicUI created the fields)
            if (selectedTemplate != null && languageCombo != null && projectNameField != null) {
                System.out.println("[ProjectConfig Panel] Applying template-specific configuration");

                // Update language options
                List<String> languages = selectedTemplate.getLanguages();
                languageCombo.removeAllItems();
                if (languages != null && !languages.isEmpty()) {
                    for (String lang : languages) {
                        if (lang != null && !lang.trim().isEmpty()) {
                            languageCombo.addItem(lang);
                        }
                    }
                }

                // Set default project name based on template
                String templateName = selectedTemplate.getDisplayName();
                if (templateName != null) {
                    if (templateName.contains("Console")) {
                        projectNameField.setText("ConsoleApp");
                    } else if (templateName.contains("Web") || templateName.contains("API")) {
                        projectNameField.setText("WebApp");
                    } else if (templateName.contains("Library") || templateName.contains("Lib")) {
                        projectNameField.setText("ClassLibrary");
                    } else if (templateName.contains("Test")) {
                        projectNameField.setText("TestProject");
                    } else {
                        projectNameField.setText("MyProject");
                    }
                }

                projectNameField.selectAll();
            }

            // Apply previous wizard values if available (overrides defaults)
            if (projectNameField != null) {
                String existingProjectName = (String) wizard.getProperty("projectName");
                if (existingProjectName != null && !existingProjectName.trim().isEmpty()) {
                    projectNameField.setText(existingProjectName);
                }
            }

            if (languageCombo != null) {
                String existingLanguage = (String) wizard.getProperty("language");
                if (existingLanguage != null && languageCombo.getItemCount() > 0) {
                    for (int i = 0; i < languageCombo.getItemCount(); i++) {
                        if (existingLanguage.equals(languageCombo.getItemAt(i))) {
                            languageCombo.setSelectedIndex(i);
                            break;
                        }
                    }
                }
            }

            System.out.println("[ProjectConfig Panel] readSettings() completed");
            System.out.println("[ProjectConfig Panel] ========================================");
        }

        public void storeSettings(WizardDescriptor wizard) {
            if (wizard != null) {
                // Store project configuration
                if (projectNameField != null) {
                    wizard.putProperty("projectName", projectNameField.getText().trim());
                }
                if (languageCombo != null) {
                    wizard.putProperty("language", (String) languageCombo.getSelectedItem());
                }

                // Store dynamic template parameters
                for (Map.Entry<String, Component> entry : parameterComponents.entrySet()) {
                    String paramName = entry.getKey();
                    Component component = entry.getValue();

                    if (component instanceof JTextField) {
                        wizard.putProperty("param_" + paramName, ((JTextField) component).getText());
                    } else if (component instanceof JCheckBox) {
                        wizard.putProperty("param_" + paramName, ((JCheckBox) component).isSelected());
                    } else if (component instanceof JComboBox) {
                        wizard.putProperty("param_" + paramName, ((JComboBox<?>) component).getSelectedItem());
                    }
                }

                // Store solution configuration
                String solutionMode;
                if (createSolutionWithProjectRadio != null && createSolutionWithProjectRadio.isSelected()) {
                    solutionMode = "projectWithSolution";
                } else if (createProjectOnlyRadio != null && createProjectOnlyRadio.isSelected()) {
                    solutionMode = "projectOnly";
                } else if (createSolutionOnlyRadio != null && createSolutionOnlyRadio.isSelected()) {
                    solutionMode = "solutionOnly";
                } else if (addToExistingSolutionRadio != null && addToExistingSolutionRadio.isSelected()) {
                    solutionMode = "addToExisting";
                } else {
                    solutionMode = "projectWithSolution"; // default
                }
                wizard.putProperty("solutionMode", solutionMode);

                if (solutionNameField != null) {
                    wizard.putProperty("solutionName", solutionNameField.getText().trim());
                }

                if (solutionDirectoryField != null) {
                    String dirPath = solutionDirectoryField.getText().trim();
                    wizard.putProperty("solutionDir", new File(dirPath));
                }

                if (sameDirectoryCheck != null) {
                    wizard.putProperty("sameDir", sameDirectoryCheck.isSelected());
                }

                if (existingSolutionField != null && addToExistingSolutionRadio != null && addToExistingSolutionRadio.isSelected()) {
                    wizard.putProperty("existingSolution", existingSolutionField.getText().trim());
                }
            }
        }

        @Override
        public String getName() {
            return "Configure Project";
        }
    }
}