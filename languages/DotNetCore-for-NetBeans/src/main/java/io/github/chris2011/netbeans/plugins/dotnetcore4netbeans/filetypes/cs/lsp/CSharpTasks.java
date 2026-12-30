package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.lsp;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Set;
import java.util.function.Consumer;
import org.netbeans.spi.tasklist.PushTaskScanner;
import org.netbeans.spi.tasklist.Task;
import org.netbeans.spi.tasklist.TaskScanningScope;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.util.BaseUtilities;
import org.openide.util.NbBundle.Messages;

/** Shows the errors and warnings of C# in the Action Items window. */
@Messages({
    "LBL_CSharpTasks=C# Errors and Warnings",
    "HINT_CSharpTasks=What the C# compiler finds in the projects whose language server is running"
})
public final class CSharpTasks extends PushTaskScanner {

    private final Consumer<Set<String>> listener = this::update;
    private TaskScanningScope scope;
    private Callback callback;

    public CSharpTasks() {
        super(Bundle.LBL_CSharpTasks(), Bundle.HINT_CSharpTasks(), null);
    }

    @Override
    public synchronized void setScope(TaskScanningScope scope, Callback callback) {
        this.scope = scope;
        this.callback = callback;
        if (scope == null) {
            CSharpDiagnostics.getInstance().removeListener(listener);
        } else {
            CSharpDiagnostics.getInstance().addListener(listener);
            update(CSharpDiagnostics.getInstance().files());
        }
    }

    private synchronized void update(Set<String> files) {
        if (scope == null) {
            return;
        }
        for (String uri : files) {
            FileObject file = file(uri);
            if (file != null && scope.isInScope(file)) {
                callback.setTasks(file, CSharpDiagnostics.getInstance().of(uri).stream().filter(Diagnostic::task)
                        .map(d -> task(file, d)).toList());
            }
        }
    }

    private static Task task(FileObject file, Diagnostic found) {
        return Task.create(file, found.error() ? "nb-tasklist-error" : "nb-tasklist-warning",
                found.code() + ": " + found.message(), found.line() + 1);
    }

    static FileObject file(String uri) {
        try {
            return FileUtil.toFileObject(FileUtil.normalizeFile(BaseUtilities.toFile(new URI(uri))));
        } catch (URISyntaxException | IllegalArgumentException ex) {
            return null; // a source the compiler generated in memory
        }
    }
}
