package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.cli;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;

/** Builds and runs projects from before the SDK, with the MSBuild of Visual Studio. */
@Messages({
    "MSG_NoMsBuild=<html>This project has the old format. The .NET CLI cannot build it, only MSBuild can.<br>"
    + "Install Visual Studio or its Build Tools, or set the path in Tools | Options | .NET Core.",
    "MSG_NoTestsOfOldProjects=Tests of projects in the old format cannot be run here.",
    "MSG_NoDebugOfOldProjects=The debugger only knows .NET, not .NET Framework. Use Run instead."
})
final class OldProjects {

    private static final Logger LOG = Logger.getLogger(OldProjects.class.getName());
    private static final RequestProcessor RP = new RequestProcessor(OldProjects.class.getName(), 4);

    private OldProjects() {
    }

    static void start(DotnetCommand command, File target, String title) {
        if (command == DotnetCommand.TEST || command == DotnetCommand.DEBUG) {
            tell(command == DotnetCommand.TEST ? Bundle.MSG_NoTestsOfOldProjects() : Bundle.MSG_NoDebugOfOldProjects());
            return;
        }
        RP.post(() -> {
            File msbuild = MsBuild.find();
            if (msbuild == null) {
                tell(Bundle.MSG_NoMsBuild());
                return;
            }
            try {
                Integer exit = DotnetRun.start(title, target.getParentFile(), false, () -> MsBuild.command(msbuild, command, target)).get();
                Path program = command == DotnetCommand.RUN && exit != null && exit == 0 ? MsBuild.program(target) : null;
                if (program != null) {
                    DotnetRun.start(title, program.getParent().toFile(), true, () -> new ProcessBuilder(program.toString()));
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (CancellationException ex) {
                // stopped by the user
            } catch (ExecutionException | IOException ex) {
                LOG.log(Level.WARNING, null, ex);
            }
        });
    }

    private static void tell(String text) {
        DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(text));
    }
}
