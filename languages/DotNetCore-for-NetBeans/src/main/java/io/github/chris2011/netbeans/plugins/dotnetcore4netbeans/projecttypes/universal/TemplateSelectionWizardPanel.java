package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal;

import java.awt.BorderLayout;
import java.awt.Component;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTree;
import javax.swing.ListSelectionModel;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.TreeSelectionEvent;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeCellRenderer;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreeSelectionModel;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.options.DotnetCliOptions;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.ui.options.DotnetCliOptionsPanelController;
import org.netbeans.api.options.OptionsDisplayer;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.WizardDescriptor;
import org.openide.util.HelpCtx;
import org.openide.util.NbBundle;

/**
 * First wizard panel for selecting .NET project template.
 */
public class TemplateSelectionWizardPanel implements WizardDescriptor.Panel<WizardDescriptor> {

    private TemplateSelectionVisualPanel component;
    private WizardDescriptor wizard;

    @Override
    public Component getComponent() {
        if (component == null) {
            component = new TemplateSelectionVisualPanel(this);
        }
        return component;
    }

    @Override
    public HelpCtx getHelp() {
        return HelpCtx.DEFAULT_HELP;
    }

    @Override
    public boolean isValid() {
        return component != null && component.getSelectedTemplate() != null;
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
            wiz.putProperty("projectTemplate", component.getSelectedTemplate());
        }
    }

    void fireChangeEvent() {
        // This will be called by the visual panel when selection changes
        // We need to notify the wizard that validation state changed
        if (changeListener != null) {
            changeListener.stateChanged(new javax.swing.event.ChangeEvent(this));
        }
    }

    private javax.swing.event.ChangeListener changeListener;

    /**
     * Visual panel for template selection.
     */
    static class TemplateSelectionVisualPanel extends JPanel {

        private final TemplateSelectionWizardPanel wizardPanel;
        private final DotNetTemplateService templateService;
        private JTree categoryTree;
        private JList<DotNetTemplate> templateList;
        private JLabel descriptionLabel;
        private Map<String, List<DotNetTemplate>> templatesByCategory;
        private javax.swing.event.ChangeListener changeListener;
        private String categoryFilter; // Filter for specific category

        public TemplateSelectionVisualPanel(TemplateSelectionWizardPanel wizardPanel) {
            this.wizardPanel = wizardPanel;
            this.templateService = DotNetTemplateService.getInstance();
            initComponents();
            loadTemplates();
        }

        private void initComponents() {
            setLayout(new BorderLayout());

            // Create category tree
            categoryTree = new JTree();
            categoryTree.getSelectionModel().setSelectionMode(TreeSelectionModel.SINGLE_TREE_SELECTION);
            categoryTree.setCellRenderer(new CategoryTreeCellRenderer());
            categoryTree.addTreeSelectionListener(this::categorySelectionChanged);

            // Create template list
            templateList = new JList<>(new DefaultListModel<>());
            templateList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            templateList.setCellRenderer(new TemplateListCellRenderer());
            templateList.addListSelectionListener(this::templateSelectionChanged);

            // Create description label
            descriptionLabel = new JLabel("<html><body style='width: 300px'>Select a project template to see its description.</body></html>");
            descriptionLabel.setVerticalAlignment(JLabel.TOP);

            // Layout
            JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);
            mainSplit.setLeftComponent(new JScrollPane(categoryTree));

            JPanel rightPanel = new JPanel(new BorderLayout());
            rightPanel.add(new JScrollPane(templateList), BorderLayout.CENTER);
            rightPanel.add(new JScrollPane(descriptionLabel), BorderLayout.SOUTH);

            mainSplit.setRightComponent(rightPanel);
            mainSplit.setDividerLocation(200);

            add(mainSplit, BorderLayout.CENTER);

            // Add loading indicator
            add(new JLabel("Loading templates..."), BorderLayout.NORTH);
        }

        @NbBundle.Messages({
            "TemplateSelectionWizardPanel.noCli.title=.NET CLI Not Found",
            "TemplateSelectionWizardPanel.noCli.message=The .NET CLI (dotnet) could not be found on your system.\nWould you like to configure the .NET CLI path in the options?",
            "TemplateSelectionWizardPanel.noCli.openOptions=Open Options",
            "TemplateSelectionWizardPanel.noCli.cancel=Cancel"
        })
        private void loadTemplates() {
            System.out.println("[DotNet Template Panel] ========================================");
            System.out.println("[DotNet Template Panel] loadTemplates() CALLED");
            System.out.println("[DotNet Template Panel] Thread: " + Thread.currentThread().getName());
            System.out.println("[DotNet Template Panel] ========================================");

            // Check if .NET CLI is available before loading templates
            String dotnetCli = DotnetCliOptions.getInstance().getDotnetCli();
            System.out.println("[DotNet Template Panel] CLI path: " + dotnetCli);

            if (dotnetCli == null || dotnetCli.trim().isEmpty()) {
                System.err.println("[DotNet Template Panel] ERROR: CLI not configured!");
                // CLI not found - show notification with option to open settings
                NotifyDescriptor nd = new NotifyDescriptor(
                    Bundle.TemplateSelectionWizardPanel_noCli_message(),
                    Bundle.TemplateSelectionWizardPanel_noCli_title(),
                    NotifyDescriptor.YES_NO_OPTION,
                    NotifyDescriptor.WARNING_MESSAGE,
                    new Object[]{
                        Bundle.TemplateSelectionWizardPanel_noCli_openOptions(),
                        Bundle.TemplateSelectionWizardPanel_noCli_cancel()
                    },
                    Bundle.TemplateSelectionWizardPanel_noCli_openOptions()
                );

                Object result = DialogDisplayer.getDefault().notify(nd);

                if (result.equals(Bundle.TemplateSelectionWizardPanel_noCli_openOptions())) {
                    // Open options dialog
                    OptionsDisplayer.getDefault().open(DotnetCliOptionsPanelController.OPTIONS_PATH);
                }

                // Update loading label to show error
                if (getComponentCount() > 0 && getComponent(0) instanceof JLabel) {
                    ((JLabel) getComponent(0)).setText("Error: .NET CLI not configured. Please configure it in the options.");
                }
                return;
            }

            // Load templates SYNCHRONOUSLY in background thread
            System.out.println("[DotNet Template Panel] Starting RequestProcessor task...");
            org.openide.util.RequestProcessor.getDefault().post(() -> {
                try {
                    System.out.println("[DotNet Template Panel] >>> Inside RequestProcessor thread: " + Thread.currentThread().getName());
                    System.out.println("[DotNet Template Panel] >>> Calling templateService.getTemplatesByCategory()...");
                    long startTime = System.currentTimeMillis();

                    // BLOCKING call - wait for templates (this is synchronous within this thread)
                    final Map<String, List<DotNetTemplate>> loadedTemplates = templateService.getTemplatesByCategory();

                    long elapsed = System.currentTimeMillis() - startTime;
                    System.out.println("[DotNet Template Panel] >>> Templates loaded in " + elapsed + "ms");
                    System.out.println("[DotNet Template Panel] >>> Found " + loadedTemplates.size() + " categories");

                    for (Map.Entry<String, List<DotNetTemplate>> entry : loadedTemplates.entrySet()) {
                        System.out.println("[DotNet Template Panel] >>>   Category: '" + entry.getKey() + "' - " + entry.getValue().size() + " templates");
                    }

                    // Store templates reference (we're in background thread, this is safe)
                    templatesByCategory = loadedTemplates;

                    if (templatesByCategory == null || templatesByCategory.isEmpty()) {
                        System.err.println("[DotNet Template Panel] >>> ERROR: No templates found!");
                    } else {
                        System.out.println("[DotNet Template Panel] >>> SUCCESS: Templates stored in templatesByCategory field");
                    }

                    System.out.println("[DotNet Template Panel] >>> RequestProcessor task COMPLETED");
                } catch (Exception e) {
                    System.err.println("[DotNet Template Panel] >>> ERROR in RequestProcessor: " + e.getMessage());
                    e.printStackTrace();
                }
            }).waitFinished(); // WAIT for RequestProcessor to complete!

            System.out.println("[DotNet Template Panel] RequestProcessor.waitFinished() RETURNED");
            System.out.println("[DotNet Template Panel] templatesByCategory is " + (templatesByCategory == null ? "NULL" : "NOT NULL (" + templatesByCategory.size() + " categories)"));

            // NOW update UI on EDT (we should already be on EDT since this is called from constructor)
            if (templatesByCategory == null || templatesByCategory.isEmpty()) {
                System.err.println("[DotNet Template Panel] No templates to display!");
                if (getComponentCount() > 0 && getComponent(0) instanceof JLabel) {
                    ((JLabel) getComponent(0)).setText("No templates found. Running 'dotnet new list' returned no results.");
                }
            } else {
                System.out.println("[DotNet Template Panel] Updating UI with " + templatesByCategory.size() + " categories...");
                updateCategoryTree();

                // Remove loading label
                if (getComponentCount() > 0 && getComponent(0) instanceof JLabel) {
                    System.out.println("[DotNet Template Panel] Removing loading label...");
                    remove(0);
                }

                revalidate();
                repaint();
                System.out.println("[DotNet Template Panel] ✓✓✓ UI UPDATE COMPLETED ✓✓✓");
            }

            System.out.println("[DotNet Template Panel] loadTemplates() FINISHED");
            System.out.println("[DotNet Template Panel] ========================================");
        }

        private void updateCategoryTree() {
            DefaultMutableTreeNode root = new DefaultMutableTreeNode(".NET Projects");

            System.out.println("[DotNet Template Panel] Updating category tree with filter: " + categoryFilter);

            for (String category : templatesByCategory.keySet()) {
                // Filter by category if specified
                if (categoryFilter != null && !category.equals(categoryFilter)) {
                    System.out.println("[DotNet Template Panel]   Skipping category: " + category + " (filter active)");
                    continue;
                }

                List<DotNetTemplate> templates = templatesByCategory.get(category);
                if (!templates.isEmpty()) {
                    DefaultMutableTreeNode categoryNode = new DefaultMutableTreeNode(category);
                    root.add(categoryNode);
                    System.out.println("[DotNet Template Panel]   Added category: " + category + " (" + templates.size() + " templates)");
                }
            }

            categoryTree.setModel(new DefaultTreeModel(root));
            categoryTree.expandRow(0); // Expand root

            // Select first category by default
            if (root.getChildCount() > 0) {
                categoryTree.setSelectionRow(1);
            }

            System.out.println("[DotNet Template Panel] Category tree updated with " + root.getChildCount() + " categories");
        }

        private void categorySelectionChanged(TreeSelectionEvent e) {
            DefaultMutableTreeNode node = (DefaultMutableTreeNode) categoryTree.getLastSelectedPathComponent();
            if (node == null || node.isRoot()) {
                return;
            }

            // Null-check to prevent NPE when templates are not yet loaded
            if (templatesByCategory == null) {
                return;
            }

            String category = node.toString();
            List<DotNetTemplate> templates = templatesByCategory.get(category);

            DefaultListModel<DotNetTemplate> listModel = (DefaultListModel<DotNetTemplate>) templateList.getModel();
            listModel.clear();

            if (templates != null) {
                for (DotNetTemplate template : templates) {
                    listModel.addElement(template);
                }
            }

            // Clear selection and description
            templateList.clearSelection();
            descriptionLabel.setText("<html><body style='width: 300px'>Select a template from the list above.</body></html>");

            if (changeListener != null) {
                changeListener.stateChanged(new javax.swing.event.ChangeEvent(this));
            }
        }

        private void templateSelectionChanged(ListSelectionEvent e) {
            if (e.getValueIsAdjusting()) {
                return;
            }

            DotNetTemplate selected = templateList.getSelectedValue();
            if (selected != null) {
                System.out.println("[DotNet Template Panel] Template selected: " + selected.getDisplayName());

                // Load parameters for this template in background
                org.openide.util.RequestProcessor.getDefault().post(() -> {
                    System.out.println("[DotNet Template Panel] Loading parameters for: " + selected.getShortName());
                    List<DotNetTemplateParameter> params = templateService.getTemplateParameters(selected.getShortName());
                    System.out.println("[DotNet Template Panel] Loaded " + params.size() + " parameters");

                    // Store parameters in wizard for next step
                    if (wizardPanel != null && wizardPanel.wizard != null) {
                        wizardPanel.wizard.putProperty("templateParameters", params);
                    }
                });

                // Null-safe access to template properties
                String displayName = selected.getDisplayName() != null ? selected.getDisplayName() : "Unknown";
                String shortName = selected.getShortName() != null ? selected.getShortName() : "unknown";
                String languages = selected.getLanguages() != null ? String.join(", ", selected.getLanguages()) : "N/A";
                String tags = selected.getTags() != null ? String.join(", ", selected.getTags()) : "N/A";
                String desc = selected.getDescription() != null ? selected.getDescription() : "";

                String description = String.format(
                    "<html><body style='width: 300px'>" +
                    "<b>%s</b><br/><br/>" +
                    "<b>Short Name:</b> %s<br/>" +
                    "<b>Languages:</b> %s<br/>" +
                    "<b>Tags:</b> %s<br/><br/>" +
                    "%s" +
                    "</body></html>",
                    displayName, shortName, languages, tags, desc
                );
                descriptionLabel.setText(description);
            } else {
                descriptionLabel.setText("<html><body style='width: 300px'>Select a template from the list above.</body></html>");
            }

            if (changeListener != null) {
                changeListener.stateChanged(new javax.swing.event.ChangeEvent(this));
            }
        }

        public DotNetTemplate getSelectedTemplate() {
            return templateList.getSelectedValue();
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
            // Get category filter if specified
            if (wizard != null) {
                Object filter = wizard.getProperty("categoryFilter");
                if (filter instanceof String) {
                    categoryFilter = (String) filter;
                    System.out.println("[DotNet Template Panel] Category filter from wizard: " + categoryFilter);
                }
            }

            // Pre-select template if specified
            if (wizard != null && templateList != null && templateList.getModel() != null) {
                DotNetTemplate template = (DotNetTemplate) wizard.getProperty("projectTemplate");
                if (template != null) {
                    // Find and select the template
                    for (int i = 0; i < templateList.getModel().getSize(); i++) {
                        if (templateList.getModel().getElementAt(i).equals(template)) {
                            templateList.setSelectedIndex(i);
                            break;
                        }
                    }
                }
            }
        }

        @Override
        public String getName() {
            return "Select Project Template";
        }

        /**
         * Get icon for category.
         */
        private Icon getCategoryIcon(String category) {
            String iconPath = null;

            switch (category) {
                case "Console Applications":
                    iconPath = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/projecttypes/dotnetcore/consoleapp/console-16.png";
                    break;
                case "Libraries":
                    iconPath = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/projecttypes/dotnetstandard/classlib/dll-16.png";
                    break;
                case "Web Development":
                case "Desktop Development":
                case "Mobile Development":
                case "Testing":
                case "Services":
                case "Configuration":
                case "Solution":
                case "Other":
                default:
                    iconPath = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/dotnet-core-16.png";
                    break;
            }

            try {
                return new ImageIcon(getClass().getClassLoader().getResource(iconPath));
            } catch (Exception e) {
                System.err.println("[DotNet Template Panel] Failed to load icon: " + iconPath);
                return null;
            }
        }

        /**
         * Custom tree cell renderer with icons for categories.
         */
        private class CategoryTreeCellRenderer extends DefaultTreeCellRenderer {
            @Override
            public Component getTreeCellRendererComponent(JTree tree, Object value,
                    boolean sel, boolean expanded, boolean leaf, int row, boolean hasFocus) {

                super.getTreeCellRendererComponent(tree, value, sel, expanded, leaf, row, hasFocus);

                if (value instanceof DefaultMutableTreeNode) {
                    DefaultMutableTreeNode node = (DefaultMutableTreeNode) value;
                    Object userObject = node.getUserObject();

                    if (!node.isRoot() && userObject != null) {
                        String category = userObject.toString();
                        Icon icon = getCategoryIcon(category);
                        if (icon != null) {
                            setIcon(icon);
                        }
                    }
                }

                return this;
            }
        }

        /**
         * Custom cell renderer for template list.
         */
        private static class TemplateListCellRenderer extends DefaultListCellRenderer {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean isSelected, boolean cellHasFocus) {

                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);

                if (value instanceof DotNetTemplate) {
                    DotNetTemplate template = (DotNetTemplate) value;
                    String displayName = template.getDisplayName();
                    String description = template.getDescription();
                    setText(displayName != null ? displayName : "Unknown Template");
                    setToolTipText(description != null ? description : "");
                }

                return this;
            }
        }
    }
}