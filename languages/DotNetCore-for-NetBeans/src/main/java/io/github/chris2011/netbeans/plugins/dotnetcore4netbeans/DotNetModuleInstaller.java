package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.projecttypes.universal.DotNetTemplateService;
import org.openide.modules.ModuleInstall;
import org.openide.util.RequestProcessor;

public class DotNetModuleInstaller extends ModuleInstall {

    @Override
    public void restored() {
        // off the startup thread: finding the CLI reads the whole PATH
        RequestProcessor.getDefault().post(() -> DotNetTemplateService.getInstance().preloadTemplates());
    }
}
