package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables.DotnetSdk;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables.HelperProgram;
import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.notebook.Notebook.Cell;
import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.SwingUtilities;
import org.json.JSONObject;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.modules.Places;
import org.openide.util.NbBundle.Messages;
import org.openide.util.RequestProcessor;

/** Runs cells in a .NET program of its own, which keeps the variables until it is stopped. For the event thread. */
@Messages({
    "MSG_Starting=Running...",
    "MSG_Stopped=Stopped. The session is over, its variables are gone.",
    "MSG_MoreOutput=... the rest is left out"
})
final class NotebookRunner {

    static final List<String> SOURCES = List.of("Kernel.csproj", "Kernel.cs", "Session.cs", "Notebook.cs", "Libraries.cs");
    private static final RequestProcessor OUTPUT = new RequestProcessor(NotebookRunner.class);
    private static final int MOST = 200_000;

    /** A cell with the text it had when it was started. */
    private record Job(Cell cell, String code) {
    }

    private final RequestProcessor processor = new RequestProcessor(NotebookRunner.class.getName(), 1);
    private final FileObject file;
    private final NotebookPanel panel;
    private final Runnable changed;
    private HelperProgram program;
    private int running;
    private int count;
    private volatile int stops;

    /** @param changed is called when cells have new output */
    NotebookRunner(FileObject file, NotebookPanel panel, Runnable changed) {
        this.file = file;
        this.panel = panel;
        this.changed = changed;
    }

    boolean isRunning() {
        return running > 0;
    }

    /** One after the other, until one fails. */
    void run(List<Cell> cells) {
        List<Job> jobs = cells.stream().filter(c -> c.isCode() && !c.source().isBlank()).map(c -> new Job(c, c.source())).toList();
        if (jobs.isEmpty()) {
            return;
        }
        jobs.forEach(j -> show(j.cell(), CellPanel::showRunning));
        running++;
        panel.setRunning(true);
        panel.showMessage(Bundle.MSG_Starting());
        if (program == null) {
            File folder = FileUtil.toFile(file.getParent());
            program = new HelperProgram(new HelperProgram.Kind(NotebookRunner.class, SOURCES, "",
                    Places.getCacheSubdirectory("dotnet-notebook")), folder, DotnetSdk.command(List.of()).command().get(0));
        }
        HelperProgram session = program;
        int started = stops;
        processor.post(() -> {
            boolean good = true;
            for (Job job : jobs) {
                good = good && started == stops && run(session, job, started);
            }
            SwingUtilities.invokeLater(() -> finished(jobs));
        });
    }

    private void finished(List<Job> jobs) {
        jobs.forEach(j -> show(j.cell(), CellPanel::showOutput)); // also those that did not run
        if (--running == 0) {
            panel.setRunning(false);
            panel.showMessage(" ");
        }
    }

    private boolean run(HelperProgram session, Job job, int started) {
        StringBuffer printed = new StringBuffer();
        RequestProcessor.Task refresh = OUTPUT.create(() -> SwingUtilities.invokeLater(
                () -> show(job.cell(), p -> p.showOutput(printed.toString(), false))));
        String result = null;
        String error;
        try {
            JSONObject answer = session.ask(new JSONObject().put("code", job.code()), text -> {
                if (printed.length() < MOST) {
                    printed.append(text);
                    if (printed.length() >= MOST) {
                        printed.append('\n').append(Bundle.MSG_MoreOutput());
                    }
                    refresh.schedule(100);
                }
            });
            result = answer.optString("result", null);
            error = answer.optString("error", null);
        } catch (IOException | IllegalStateException ex) { // no SDK, or the program ended
            error = started == stops ? String.valueOf(ex.getMessage() == null ? ex : ex.getMessage()) : Bundle.MSG_Stopped();
        }
        refresh.cancel();
        String shown = result;
        String failure = error;
        SwingUtilities.invokeLater(() -> {
            job.cell().setOutputs(++count, printed.toString(), shown, failure);
            show(job.cell(), CellPanel::showOutput);
            changed.run();
        });
        return failure == null;
    }


    private void show(Cell cell, Consumer<CellPanel> action) {
        CellPanel shown = panel.panelOf(cell);
        if (shown != null) {
            action.accept(shown);
        }
    }

    /** Ends the session. */
    void stop() {
        stops++;
        count = 0;
        if (program != null) {
            program.close();
            program = null;
        }
    }
}
