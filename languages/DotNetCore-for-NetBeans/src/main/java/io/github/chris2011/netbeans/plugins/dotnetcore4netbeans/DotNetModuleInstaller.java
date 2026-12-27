package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal.DotNetTemplateService;
import org.openide.modules.ModuleInstall;
import org.openide.util.RequestProcessor;

/**
 * Module installer to preload .NET templates at IDE startup.
 * This ensures templates are immediately available when user opens "New Project" dialog.
 */
public class DotNetModuleInstaller extends ModuleInstall {

    private static final RequestProcessor RP = new RequestProcessor("DotNet Template Preloader", 1);

    @Override
    public void restored() {
        System.out.println("[DotNet Module Installer] ========================================");
        System.out.println("[DotNet Module Installer] IDE STARTED - Preloading templates...");
        System.out.println("[DotNet Module Installer] ========================================");

        // Preload templates in background to avoid delaying IDE startup
        RP.post(() -> {
            try {
                long startTime = System.currentTimeMillis();
                System.out.println("[DotNet Module Installer] Starting template preload in background...");

                DotNetTemplateService service = DotNetTemplateService.getInstance();
                service.preloadTemplates();

                long elapsed = System.currentTimeMillis() - startTime;
                System.out.println("[DotNet Module Installer] ✓ Templates preloaded in " + elapsed + "ms");
                System.out.println("[DotNet Module Installer] Templates are now cached and ready!");
            } catch (Exception e) {
                System.err.println("[DotNet Module Installer] ERROR preloading templates: " + e.getMessage());
                e.printStackTrace();
                // Don't fail - templates will be loaded on-demand if preload fails
            }
        });
    }
}
