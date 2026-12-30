package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.designer;

import io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables.DotnetSdk;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import javax.imageio.ImageIO;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Draws with WPF and Windows Forms themselves: a small .NET program that is built once from the sources in this module and
 * then waits for the next text. Slow, not for the event thread.
 */
final class DesignerProcess implements AutoCloseable {

    /** An element of the picture; {@code start} is its place in the source. */
    record Box(int id, String name, int start, Rectangle area) {
    }

    /** What a text looks like. */
    record Picture(String text, BufferedImage image, List<Box> boxes) {
    }

    /** A change of the text: {@code length} characters at {@code start} become {@code text}. */
    record Edit(int start, int length, String text) {
    }

    /** The source cannot be drawn, the message says where it is wrong. */
    static final class InvalidSourceException extends Exception {

        InvalidSourceException(String message) {
            super(message);
        }
    }

    private static final List<String> SOURCES = List.of("Designer.csproj", "Designer.cs", "XamlDesigner.cs", "XamlSource.cs",
            "XamlFilter.cs", "FormsDesigner.cs", "FormsCode.cs");

    private final File folder;
    private final String kind;
    private Process process;
    private DataInputStream in;
    private DataOutputStream out;

    /**
     * @param folder for the program, stays for the next start
     * @param kind of the texts: xaml or forms
     */
    DesignerProcess(File folder, String kind) {
        this.folder = folder;
        this.kind = kind;
    }

    synchronized Picture draw(String text) throws IOException, InvalidSourceException {
        JSONObject answer = ask(new JSONObject().put("text", text));
        List<Box> boxes = new ArrayList<>();
        JSONArray found = answer.getJSONArray("boxes");
        for (int i = 0; i < found.length(); i++) {
            JSONObject box = found.getJSONObject(i);
            boxes.add(new Box(box.getInt("Id"), box.getString("Name"), box.getInt("Start"), new Rectangle(round(box, "X"),
                    round(box, "Y"), round(box, "Width"), round(box, "Height"))));
        }
        return new Picture(text, ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(answer.getString("picture")))), boxes);
    }

    private static int round(JSONObject box, String side) {
        return (int) Math.round(box.getDouble(side));
    }

    /**
     * @param change how far the element moves (x, y) and how much larger it gets
     * @return the changes of the text that was drawn last, none when the element cannot be there
     */
    synchronized List<Edit> change(int id, Rectangle change) throws IOException, InvalidSourceException {
        JSONArray found = ask(new JSONObject().put("change", new JSONObject().put("Id", id).put("X", change.x).put("Y", change.y)
                .put("Width", change.width).put("Height", change.height))).getJSONArray("edits");
        List<Edit> edits = new ArrayList<>();
        for (int i = 0; i < found.length(); i++) {
            JSONObject edit = found.getJSONObject(i);
            edits.add(new Edit(edit.getInt("Start"), edit.getInt("Length"), edit.getString("Text")));
        }
        return edits;
    }

    private JSONObject ask(JSONObject request) throws IOException, InvalidSourceException {
        if (process == null || !process.isAlive()) {
            process = new ProcessBuilder(program(folder).getPath(), kind).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            in = new DataInputStream(process.getInputStream());
            out = new DataOutputStream(process.getOutputStream());
        }
        byte[] message = request.toString().getBytes(StandardCharsets.UTF_8);
        out.writeInt(message.length);
        out.write(message);
        out.flush();
        JSONObject answer = new JSONObject(new String(in.readNBytes(in.readInt()), StandardCharsets.UTF_8));
        if (answer.has("error")) {
            throw new InvalidSourceException(answer.getString("error"));
        }
        return answer;
    }

    /** Not synchronized: it also ends a drawing that hangs. */
    @Override
    public void close() {
        Process running = process;
        if (running != null) {
            running.destroy();
        }
    }

    /** One editor builds it, the others wait. */
    private static synchronized File program(File folder) throws IOException {
        File program = new File(folder, "out/Designer.exe");
        boolean changed = false;
        for (String name : SOURCES) {
            Path file = folder.toPath().resolve(name);
            String source = source(name).replace("@FRAMEWORK@", "net" + DotnetSdk.newest() + ".0-windows");
            if (!Files.exists(file) || !Files.readString(file).equals(source)) {
                Files.createDirectories(folder.toPath());
                Files.writeString(file, source);
                changed = true;
            }
        }
        if (changed || !program.isFile()) {
            Files.deleteIfExists(program.toPath()); // after a failed build the next one must not take the old program
            List<String> output = DotnetSdk.run(folder, List.of("build", "Designer.csproj", "-c", "Release", "-o", "out"));
            if (!program.isFile()) {
                throw new IOException(String.join("\n", output));
            }
        }
        return program;
    }

    private static String source(String name) throws IOException {
        try (InputStream stream = DesignerProcess.class.getResourceAsStream(name)) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
