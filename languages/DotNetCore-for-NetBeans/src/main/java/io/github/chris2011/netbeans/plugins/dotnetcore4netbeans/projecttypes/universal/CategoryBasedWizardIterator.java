package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal;

import java.awt.Component;
import java.io.File;
import java.io.IOException;
import java.text.MessageFormat;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import javax.swing.JComponent;
import javax.swing.event.ChangeListener;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables.CliExecuter;
import org.netbeans.api.extexecution.ExecutionDescriptor;
import org.netbeans.api.extexecution.ExecutionService;
import org.netbeans.api.project.FileOwnerQuery;
import org.netbeans.api.project.Project;
import org.netbeans.api.project.ui.OpenProjects;
import org.netbeans.api.templates.TemplateRegistration;
import org.netbeans.api.templates.TemplateRegistrations;
import org.openide.WizardDescriptor;
import org.openide.awt.NotificationDisplayer;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.Exceptions;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;

/**
 * Category-based wizard iterators that create separate entries in "New Project" for each template category.
 */
public class CategoryBasedWizardIterator {

    /**
     * Base wizard iterator that filters templates by category.
     */
    private static abstract class BaseCategoryWizardIterator implements WizardDescriptor.InstantiatingIterator {
        private int index;
        private WizardDescriptor.Panel[] panels;
        private WizardDescriptor wizard;
        private final String categoryFilter;
        private final boolean autoSelectTemplate; // If true, skip template selection panel

        protected BaseCategoryWizardIterator(String categoryFilter, boolean autoSelectTemplate) {
            this.categoryFilter = categoryFilter;
            this.autoSelectTemplate = autoSelectTemplate;
        }

        @Override
        public Set<FileObject> instantiate() throws IOException {
            Runnable runnable = UniversalDotNetWizardIterator.createProjectFromWizard(wizard);
            RequestProcessor.getDefault().post(runnable);
            return Collections.emptySet();
        }

        @Override
        public void initialize(WizardDescriptor wizard) {
            System.out.println("[Category Wizard] ========================================");
            System.out.println("[Category Wizard] Initializing for category: " + categoryFilter);
            System.out.println("[Category Wizard] Auto-select template: " + autoSelectTemplate);
            System.out.println("[Category Wizard] ========================================");

            this.wizard = wizard;
            index = 0;

            // If auto-selecting template, pick the first one from the category
            if (autoSelectTemplate && categoryFilter != null) {
                DotNetTemplateService service = DotNetTemplateService.getInstance();
                Map<String, List<DotNetTemplate>> templatesByCategory = service.getTemplatesByCategory();
                List<DotNetTemplate> templates = templatesByCategory.get(categoryFilter);

                if (templates != null && !templates.isEmpty()) {
                    DotNetTemplate firstTemplate = templates.get(0);
                    System.out.println("[Category Wizard] Auto-selecting template: " + firstTemplate.getDisplayName());

                    // Store selected template in wizard
                    wizard.putProperty("projectTemplate", firstTemplate);

                    // Load template parameters with progress indicator
                    System.out.println("[Category Wizard] Loading parameters for: " + firstTemplate.getShortName());

                    final String templateShortName = firstTemplate.getShortName();
                    org.openide.util.RequestProcessor.getDefault().post(() -> {
                        System.out.println("[Category Wizard] Background thread: Loading parameters...");
                        List<DotNetTemplateParameter> params = service.getTemplateParameters(templateShortName);
                        wizard.putProperty("templateParameters", params);
                        System.out.println("[Category Wizard] Background thread: Loaded " + params.size() + " parameters");
                    }).waitFinished(); // Wait for completion

                    System.out.println("[Category Wizard] Parameters loaded successfully");
                }
            }

            // Store category filter for template panel (if shown)
            wizard.putProperty("categoryFilter", categoryFilter);

            // Create panels based on whether we auto-select template or not
            panels = createPanels();

            String[] steps = createSteps();
            for (int i = 0; i < panels.length; i++) {
                Component c = panels[i].getComponent();
                if (steps[i] == null) {
                    steps[i] = c.getName();
                }
                if (c instanceof JComponent) {
                    JComponent jc = (JComponent) c;
                    jc.putClientProperty("WizardPanel_contentSelectedIndex", i);
                    jc.putClientProperty("WizardPanel_contentData", steps);
                }
            }
        }

        @Override
        public void uninitialize(WizardDescriptor wizard) {
            if (this.wizard != null) {
                this.wizard.putProperty("projectTemplate", null);
                this.wizard.putProperty("projectName", null);
                this.wizard.putProperty("solutionName", null);
                this.wizard.putProperty("solutionDir", null);
                this.wizard.putProperty("solutionMode", null);
                this.wizard.putProperty("categoryFilter", null);
            }
            this.wizard = null;
            panels = null;
        }

        @Override
        public String name() {
            return MessageFormat.format("{0} of {1}", index + 1, panels.length);
        }

        @Override
        public boolean hasNext() {
            return index < panels.length - 1;
        }

        @Override
        public boolean hasPrevious() {
            return index > 0;
        }

        @Override
        public void nextPanel() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            index++;
        }

        @Override
        public void previousPanel() {
            if (!hasPrevious()) {
                throw new NoSuchElementException();
            }
            index--;
        }

        @Override
        public WizardDescriptor.Panel current() {
            return panels[index];
        }

        @Override
        public void addChangeListener(ChangeListener l) {
        }

        @Override
        public void removeChangeListener(ChangeListener l) {
        }

        private WizardDescriptor.Panel[] createPanels() {
            if (autoSelectTemplate) {
                // Category-specific: Just show unified config panel
                System.out.println("[Category Wizard] Creating 1-panel wizard (Unified Config)");
                return new WizardDescriptor.Panel[]{
                    new ProjectConfigurationWizardPanel()
                };
            } else {
                // All Templates: Show template selection + unified config panel
                System.out.println("[Category Wizard] Creating 2-panel wizard (Template Selection + Unified Config)");
                return new WizardDescriptor.Panel[]{
                    new TemplateSelectionWizardPanel(),
                    new ProjectConfigurationWizardPanel()
                };
            }
        }

        private String[] createSteps() {
            if (autoSelectTemplate) {
                // 1-step wizard with unified config
                return new String[]{
                    "Configure Project and Solution"
                };
            } else {
                // 2-step wizard with template selection + unified config
                return new String[]{
                    "Select Project Template",
                    "Configure Project and Solution"
                };
            }
        }
    }

    // Console Applications - Auto-select first template, skip template selection
    @TemplateRegistration(
        folder = "Project/.NET",
        displayName = "#ConsoleApps_displayName",
        description = "ConsoleAppsDescription.html",
        iconBase = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/projecttypes/dotnetcore/consoleapp/console-16.png",
        position = 100
    )
    @Messages("ConsoleApps_displayName=Console Application")
    public static class ConsoleAppsWizardIterator extends BaseCategoryWizardIterator {
        public ConsoleAppsWizardIterator() {
            super("Console Applications", true); // true = auto-select template
        }
    }

    // Libraries - Auto-select first template, skip template selection
    @TemplateRegistration(
        folder = "Project/.NET",
        displayName = "#Libraries_displayName",
        description = "LibrariesDescription.html",
        iconBase = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/projecttypes/dotnetstandard/classlib/dll-16.png",
        position = 200
    )
    @Messages("Libraries_displayName=Class Library")
    public static class LibrariesWizardIterator extends BaseCategoryWizardIterator {
        public LibrariesWizardIterator() {
            super("Libraries", true); // true = auto-select template
        }
    }

    // Web Development - Auto-select first template, skip template selection
    @TemplateRegistration(
        folder = "Project/.NET",
        displayName = "#WebDev_displayName",
        description = "WebDevDescription.html",
        iconBase = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/dotnet-core-16.png",
        position = 300
    )
    @Messages("WebDev_displayName=Web Application")
    public static class WebDevWizardIterator extends BaseCategoryWizardIterator {
        public WebDevWizardIterator() {
            super("Web Development", true); // true = auto-select template
        }
    }

    // Desktop Development - Auto-select first template, skip template selection
    @TemplateRegistration(
        folder = "Project/.NET",
        displayName = "#DesktopDev_displayName",
        description = "DesktopDevDescription.html",
        iconBase = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/dotnet-core-16.png",
        position = 400
    )
    @Messages("DesktopDev_displayName=Desktop Application")
    public static class DesktopDevWizardIterator extends BaseCategoryWizardIterator {
        public DesktopDevWizardIterator() {
            super("Desktop Development", true); // true = auto-select template
        }
    }

    // All Templates - Show all 3 wizard panels including template selection
    @TemplateRegistration(
        folder = "Project/.NET",
        displayName = "#AllTemplates_displayName",
        description = "AllTemplatesDescription.html",
        iconBase = "io/github/chris2011/netbeans/plugins/dotnetcore4netbeans/dotnet-core-16.png",
        position = 999
    )
    @Messages("AllTemplates_displayName=All .NET Templates")
    public static class AllTemplatesWizardIterator extends BaseCategoryWizardIterator {
        public AllTemplatesWizardIterator() {
            super(null, false); // false = show template selection panel
        }
    }
}
