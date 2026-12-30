package io.github.chris2011.netbeans.plugins.android.preview.renderer;

import com.android.ide.common.rendering.api.ILayoutLog;
import com.android.ide.common.rendering.api.RenderSession;
import com.android.ide.common.rendering.api.ResourceNamespace;
import com.android.ide.common.rendering.api.ViewInfo;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import javax.imageio.ImageIO;

/**
 * Main class of the process that draws. It is one of its own because the renderer is native code: when that crashes, the IDE
 * lives on. Requests come in on the standard input, pictures go out; the other side is RenderProcess.
 */
public final class RenderServer {

    private record Loaded(long state, ResourceFolder folder) {
    }

    private record Libraries(long state, AppLibraries libraries) {
    }

    /** Collects what the layout does wrong, each message once. */
    private static final class Messages implements ILayoutLog {

        private final Set<String> texts = new LinkedHashSet<>();

        @Override
        public void error(String tag, String message, Object cookie, Object data) {
            texts.add(String.valueOf(message));
        }

        @Override
        public void error(String tag, String message, Throwable problem, Object cookie, Object data) {
            texts.add(message == null ? String.valueOf(problem) : message);
            if (problem != null) {
                problem.printStackTrace(); // stderr, which ends up in the log of the IDE
            }
        }
    }

    private final LayoutRenderer renderer;
    private final Messages messages;
    private final Map<String, Loaded> folders = new HashMap<>();
    private final Map<String, Libraries> libraries = new HashMap<>();

    private RenderServer(File data, File res) throws Exception {
        messages = new Messages();
        renderer = new LayoutRenderer(data, res, messages);
    }

    /** @param args folder "data" of the renderer, folder "res" of the system */
    public static void main(String[] args) throws Exception {
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(System.out));
        System.setOut(System.err); // what the renderer prints must not get between the answers
        DataInputStream in = new DataInputStream(System.in);
        RenderServer server = new RenderServer(new File(args[0]), new File(args[1]));
        while (true) {
            String xml;
            try {
                xml = readText(in);
            } catch (EOFException ex) {
                System.exit(0); // the IDE has gone; native threads would keep the process alive
                return;
            }
            server.answer(xml, in, out);
            out.flush();
        }
    }

    private void answer(String xml, DataInputStream in, DataOutputStream out) throws IOException {
        String theme = in.readUTF();
        LayoutRenderer.Screen screen = new LayoutRenderer.Screen(in.readInt(), in.readInt(), in.readInt(), in.readBoolean());
        String libraryList = in.readUTF();
        List<String> resFolders = new ArrayList<>();
        for (int count = in.readInt(); count > 0; count--) {
            resFolders.add(in.readUTF());
        }
        messages.texts.clear();
        RenderSession session = null;
        try {
            AppLibraries app = libraryList.isEmpty() ? AppLibraries.NONE : libraries(libraryList);
            List<ResourceFolder> resources = new ArrayList<>(app.resources);
            for (String folder : resFolders) {
                resources.add(folder(folder));
            }
            session = renderer.render(xml, theme, screen, resources, app, messages);
            ByteArrayOutputStream picture = new ByteArrayOutputStream();
            ImageIO.write(session.getImage(), "png", picture);
            List<int[]> views = new ArrayList<>();
            collect(session.getRootViews(), 0, 0, views);
            out.writeBoolean(true);
            out.writeInt(picture.size());
            picture.writeTo(out);
            out.writeInt(views.size());
            for (int[] view : views) {
                for (int number : view) {
                    out.writeInt(number);
                }
            }
        } catch (Exception | LinkageError | StackOverflowError ex) { // whatever a layout does, the next one may be right
            ex.printStackTrace();
            out.writeBoolean(false);
            messages.texts.add(ex.getMessage() == null ? ex.toString() : ex.getMessage().replaceAll(" in java\\.io\\.StringReader@\\w+", ""));
        } finally {
            if (session != null) {
                session.dispose();
            }
        }
        out.writeInt(messages.texts.size());
        for (String text : messages.texts) {
            writeText(out, text);
        }
    }

    /** Number of the element, left, top, right and bottom, a view before those in it. */
    private static void collect(List<ViewInfo> views, int x, int y, List<int[]> result) {
        for (ViewInfo view : views) {
            int left = x + view.getLeft();
            int top = y + view.getTop();
            if (view.getCookie() instanceof Integer element) {
                result.add(new int[]{element, left, top, x + view.getRight(), y + view.getBottom()});
            }
            collect(view.getChildren(), left, top, result);
        }
    }

    private AppLibraries libraries(String list) throws IOException {
        Path file = Path.of(list);
        long state = Files.getLastModifiedTime(file).toMillis();
        Libraries known = libraries.get(list);
        if (known == null || known.state != state) {
            known = new Libraries(state, AppLibraries.read(file));
            libraries.put(list, known);
        }
        return known.libraries;
    }

    private ResourceFolder folder(String path) {
        long state = state(Path.of(path));
        Loaded known = folders.get(path);
        if (known == null || known.state != state) {
            known = new Loaded(state, new ResourceFolder(ResourceNamespace.RES_AUTO, new File(path)));
            folders.put(path, known);
        }
        return known.folder;
    }

    /** Changes with every file that is saved, added or removed. */
    private static long state(Path folder) {
        try (Stream<Path> files = Files.walk(folder)) {
            return files.mapToLong(file -> 31L * file.hashCode() + file.toFile().lastModified()).sum();
        } catch (IOException | UncheckedIOException ex) {
            return 0;
        }
    }

    private static String readText(DataInputStream in) throws IOException {
        return new String(in.readNBytes(in.readInt()), StandardCharsets.UTF_8);
    }

    private static void writeText(DataOutputStream out, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }
}
