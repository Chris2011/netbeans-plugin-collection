package io.github.chris2011.netbeans.plugins.android.preview;

import io.github.chris2011.netbeans.plugins.android.preview.Preview.Request;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.util.function.IntConsumer;
import org.openide.filesystems.FileUtil;
import org.openide.modules.Places;
import org.openide.util.RequestProcessor;

/** Draws layouts for all editors, one after the other. The process lives as long as an editor does. */
public final class PreviewService {

    private static final PreviewService INSTANCE = new PreviewService();

    private final RequestProcessor worker = new RequestProcessor("Android layout preview", 1);
    private PreviewLibraries libraries;
    private RenderProcess process;
    private int editors;

    private PreviewService() {
    }

    public static PreviewService getInstance() {
        return INSTANCE;
    }

    /** Where everything that uses this service runs. */
    public RequestProcessor worker() {
        return worker;
    }

    private synchronized PreviewLibraries libraries() {
        if (libraries == null) {
            libraries = new PreviewLibraries(Places.getUserDirectory());
        }
        return libraries;
    }

    public boolean isInstalled() {
        return libraries().isReady();
    }

    public int megabytes() {
        return libraries().megabytes();
    }

    public void install(IntConsumer progress) throws IOException {
        libraries().download(progress);
    }

    public Preview draw(Request request) throws IOException {
        return process().render(request);
    }

    private synchronized RenderProcess process() {
        if (process == null) {
            process = new RenderProcess(libraries(), pluginJar());
        }
        return process;
    }

    /** Its name has the version in it, so it cannot be looked up by name. */
    private static File pluginJar() {
        URL location = PreviewService.class.getProtectionDomain().getCodeSource().getLocation();
        return FileUtil.archiveOrDirForURL(FileUtil.isArchiveArtifact(location) ? location : FileUtil.getArchiveRoot(location));
    }

    public synchronized void editorOpened() {
        editors++;
    }

    public void editorClosed() {
        synchronized (this) {
            editors--;
        }
        worker.post(this::stopWithoutEditors);
    }

    private void stopWithoutEditors() {
        RenderProcess idle;
        synchronized (this) {
            idle = editors == 0 ? process : null;
        }
        if (idle != null) {
            idle.stop();
        }
    }
}
