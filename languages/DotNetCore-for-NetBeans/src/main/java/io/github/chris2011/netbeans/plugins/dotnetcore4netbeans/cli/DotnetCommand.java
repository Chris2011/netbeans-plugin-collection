package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.cli;

import java.util.ArrayList;
import java.util.List;
import org.netbeans.spi.project.ActionProvider;
import org.openide.util.NbBundle;

/** What the .NET CLI does with a project or a solution. */
@NbBundle.Messages({
    "CMD_BUILD=Build",
    "CMD_REBUILD=Rebuild",
    "CMD_CLEAN=Clean",
    "CMD_RUN=Run",
    "CMD_DEBUG=Debug",
    "CMD_TEST=Test",
    "CMD_RESTORE=Restore Packages",
    "CMD_PUBLISH=Publish"
})
enum DotnetCommand {

    BUILD(ActionProvider.COMMAND_BUILD, "build"),
    REBUILD(ActionProvider.COMMAND_REBUILD, "build", "--no-incremental"),
    CLEAN(ActionProvider.COMMAND_CLEAN, "clean"),
    RUN(ActionProvider.COMMAND_RUN, "run", "--project"),
    /** The CLI only builds, the debugger starts the program. */
    DEBUG(ActionProvider.COMMAND_DEBUG, "build", "-c", "Debug"),
    TEST(ActionProvider.COMMAND_TEST, "test"),
    RESTORE("dotnet.restore", "restore"),
    PUBLISH("dotnet.publish", "publish");

    /** Its name in an {@link ActionProvider}. */
    final String action;
    private final List<String> arguments;

    DotnetCommand(String action, String... arguments) {
        this.action = action;
        this.arguments = List.of(arguments);
    }

    /** @param target path of the project or solution file */
    List<String> arguments(String target) {
        List<String> result = new ArrayList<>(arguments);
        result.add(this == RUN ? result.size() : 1, target);
        return result;
    }

    String title() {
        return NbBundle.getMessage(DotnetCommand.class, "CMD_" + name());
    }
}
