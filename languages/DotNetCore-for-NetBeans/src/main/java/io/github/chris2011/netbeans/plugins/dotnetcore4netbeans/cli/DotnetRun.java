package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.cli;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables.DotnetSdk;
import java.io.File;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.regex.Pattern;
import org.netbeans.api.extexecution.ExecutionDescriptor;
import org.netbeans.api.extexecution.ExecutionService;
import org.netbeans.api.extexecution.print.LineConvertor;
import org.netbeans.api.extexecution.print.LineConvertors;
import org.openide.filesystems.FileUtil;

/** Runs the .NET CLI in the Output window, with links from errors to the source. */
public final class DotnetRun {

    /** {@code C:\App\Program.cs(5,16): error CS0029: ...} */
    static final Pattern PROBLEM = Pattern.compile("^\\s*(.+?)\\((\\d+)(?:,\\d+)*\\): (?:error|warning) .*");

    private DotnetRun() {
    }

    /** @return the exit code, when the command is through */
    public static Future<Integer> start(String title, File folder, List<String> arguments) {
        return start(title, folder, arguments.contains("run"), () -> DotnetSdk.command(arguments));
    }

    static Future<Integer> start(String title, File folder, boolean input, Callable<ProcessBuilder> command) {
        ExecutionDescriptor descriptor = new ExecutionDescriptor()
                .frontWindow(true)
                .controllable(true)
                .inputVisible(input)
                .showProgress(true)
                .outConvertorFactory(DotnetRun::links)
                .postExecution(() -> FileUtil.refreshFor(folder));
        return ExecutionService.newService(() -> command.call().directory(folder).redirectErrorStream(true).start(),
                descriptor, title).run();
    }

    private static LineConvertor links() {
        LineConvertor problems = LineConvertors.filePattern(
                name -> FileUtil.toFileObject(FileUtil.normalizeFile(new File(name))), PROBLEM, null, 1, 2);
        return LineConvertors.proxy(problems, LineConvertors.httpUrl());
    }
}
