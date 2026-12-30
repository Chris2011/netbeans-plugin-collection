package io.github.chris2011.netbeans.plugins.android.preview;

import io.github.chris2011.netbeans.plugins.android.preview.Preview.Request;
import io.github.chris2011.netbeans.plugins.android.preview.Preview.View;
import java.awt.Rectangle;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.imageio.ImageIO;
import org.openide.util.RequestProcessor;

/** Runs RenderServer and talks to it. One request at a time; a process that hangs or crashes is replaced by the next request. */
final class RenderProcess {

    private static final Logger LOG = Logger.getLogger(RenderProcess.class.getName());
    private static final RequestProcessor TIMEOUTS = new RequestProcessor("Android preview", 2);
    private static final int TIMEOUT_SECONDS = 60; // the first picture needs the start of the renderer too
    private static final String MAIN_CLASS = "io.github.chris2011.netbeans.plugins.android.preview.renderer.RenderServer";

    private final PreviewLibraries libraries;
    private final File pluginJar;
    private Process process;
    private DataOutputStream out;
    private DataInputStream in;

    RenderProcess(PreviewLibraries libraries, File pluginJar) {
        this.libraries = libraries;
        this.pluginJar = pluginJar;
    }

    synchronized Preview render(Request request) throws IOException {
        if (process == null || !process.isAlive()) {
            start();
        }
        Process current = process;
        ScheduledFuture<?> timeout = TIMEOUTS.schedule(current::destroyForcibly, TIMEOUT_SECONDS, TimeUnit.SECONDS);
        try {
            send(request);
            return receive();
        } catch (IOException ex) {
            stop(); // where the answer broke off nobody knows
            throw ex;
        } finally {
            timeout.cancel(false);
        }
    }

    synchronized void stop() {
        if (process != null) {
            process.destroyForcibly();
            process = null;
        }
    }

    private void start() throws IOException {
        String java = System.getProperty("java.home") + "/bin/java" + (File.separatorChar == '\\' ? ".exe" : "");
        process = new ProcessBuilder(java, "-Xmx1g", "-Djava.awt.headless=true", "--enable-native-access=ALL-UNNAMED", "-cp",
                pluginJar.getPath() + File.pathSeparator + libraries.classPath(), MAIN_CLASS,
                libraries.data().getPath(), libraries.systemResources().getPath()).start();
        out = new DataOutputStream(new BufferedOutputStream(process.getOutputStream()));
        in = new DataInputStream(new BufferedInputStream(process.getInputStream()));
        BufferedReader errors = process.errorReader(StandardCharsets.UTF_8);
        TIMEOUTS.post(() -> errors.lines().forEach(line -> LOG.log(Level.FINE, line)));
    }

    private void send(Request request) throws IOException {
        byte[] xml = request.xml().getBytes(StandardCharsets.UTF_8);
        out.writeInt(xml.length);
        out.write(xml);
        out.writeUTF(request.theme());
        out.writeInt(request.screen().width());
        out.writeInt(request.screen().height());
        out.writeInt(request.screen().density());
        out.writeBoolean(request.screen().night());
        out.writeUTF(request.libraries());
        out.writeInt(request.resFolders().size());
        for (String folder : request.resFolders()) {
            out.writeUTF(folder);
        }
        out.flush();
    }

    private Preview receive() throws IOException {
        boolean drawn = in.readBoolean();
        byte[] picture = drawn ? in.readNBytes(in.readInt()) : null;
        List<View> views = new ArrayList<>();
        for (int count = drawn ? in.readInt() : 0; count > 0; count--) {
            int element = in.readInt();
            int left = in.readInt();
            int top = in.readInt();
            views.add(new View(element, new Rectangle(left, top, in.readInt() - left, in.readInt() - top)));
        }
        List<String> messages = new ArrayList<>();
        for (int count = in.readInt(); count > 0; count--) {
            messages.add(new String(in.readNBytes(in.readInt()), StandardCharsets.UTF_8));
        }
        return new Preview(drawn ? ImageIO.read(new ByteArrayInputStream(picture)) : null, views, messages);
    }
}
