package io.github.chris2011.netbeans.plugins.nbpio.project;

import io.github.chris2011.netbeans.common.utils.ExternalExecutable;
import io.github.chris2011.netbeans.common.utils.NotificationUtils;
import io.github.chris2011.netbeans.plugins.nbpio.cli.PlatformIoCli;
import io.github.chris2011.netbeans.plugins.nbpio.options.PlatformIoOptions;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import org.netbeans.spi.project.ActionProvider;
import org.openide.LifecycleManager;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;

/** Build, clean and upload through the PlatformIO command, with its output in the Output window. */
@Messages({
    "# {0} - project",
    "CTL_Build={0} (build)",
    "# {0} - project",
    "CTL_Clean={0} (clean)",
    "# {0} - project",
    "CTL_Upload={0} (upload)",
    "MSG_Failed=PlatformIO could not be started"
})
final class PlatformIoActions implements ActionProvider {

    private static final RequestProcessor RP = new RequestProcessor(PlatformIoActions.class.getName(), 4);

    private final FileObject folder;

    PlatformIoActions(FileObject folder) {
        this.folder = folder;
    }

    @Override
    public String[] getSupportedActions() {
        return new String[] {COMMAND_BUILD, COMMAND_CLEAN, COMMAND_REBUILD, COMMAND_RUN};
    }

    @Override
    public boolean isActionEnabled(String command, Lookup context) {
        return true;
    }

    @Override
    public void invokeAction(String command, Lookup context) {
        LifecycleManager.getDefault().saveAll();
        String name = folder.getNameExt();
        RP.post(() -> {
            switch (command) {
                case COMMAND_BUILD -> pio(Bundle.CTL_Build(name), "run");
                case COMMAND_CLEAN -> pio(Bundle.CTL_Clean(name), "run", "--target", "clean");
                case COMMAND_REBUILD -> {
                    if (pio(Bundle.CTL_Clean(name), "run", "--target", "clean")) {
                        pio(Bundle.CTL_Build(name), "run");
                    }
                }
                case COMMAND_RUN -> pio(Bundle.CTL_Upload(name), "run", "--target", "upload");
                default -> throw new IllegalArgumentException(command);
            }
        });
    }

    /** Waits for the end. */
    private boolean pio(String title, String... arguments) {
        try {
            String command = PlatformIoCli.path();
            Future<Integer> exit = new ExternalExecutable(command)
                    .workDir(FileUtil.toFile(folder)).displayName(title).optionsPath(PlatformIoOptions.ID)
                    .additionalParameters(List.of(arguments)).run();
            if (exit == null) { // it refuses a command that does not exist
                throw new FileNotFoundException(command);
            }
            return exit.get() == 0;
        } catch (IOException | ExecutionException ex) {
            NotificationUtils.showError(Bundle.MSG_Failed(), ex);
        } catch (CancellationException ex) {
            // stopped by the user
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        return false;
    }
}
