package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.executables;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.json.JSONObject;
import org.openide.util.BaseUtilities;

/**
 * A small .NET program of this plugin: built once from sources in the module, then it answers one request after the other.
 * Each message is its length (4 bytes) and JSON. Slow, not for the event thread.
 */
public final class HelperProgram implements AutoCloseable {

    /** What belongs to one kind of program. The first source is the project, its name is the one of the program. */
    public record Kind(Class<?> owner, List<String> sources, String framework, File folder) {
    }

    private final Kind kind;
    private final File directory;
    private final List<String> arguments;
    private volatile Process process;
    private DataInputStream in;
    private DataOutputStream out;

    /** @param directory where the program runs, null for the current one */
    public HelperProgram(Kind kind, File directory, String... arguments) {
        this.kind = kind;
        this.directory = directory;
        this.arguments = List.of(arguments);
    }

    /**
     * @param output gets what {@code output} messages say before the answer
     * @throws IOException also when the program ended; the next request starts it again
     */
    public synchronized JSONObject ask(JSONObject request, Consumer<String> output) throws IOException {
        if (process == null || !process.isAlive()) {
            List<String> command = new ArrayList<>(List.of(program(kind).getPath()));
            command.addAll(arguments);
            process = new ProcessBuilder(command).directory(directory).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            in = new DataInputStream(process.getInputStream());
            out = new DataOutputStream(process.getOutputStream());
        }
        byte[] message = request.toString().getBytes(StandardCharsets.UTF_8);
        out.writeInt(message.length);
        out.write(message);
        out.flush();
        while (true) {
            JSONObject answer = new JSONObject(new String(in.readNBytes(in.readInt()), StandardCharsets.UTF_8));
            if (!answer.has("output")) {
                return answer;
            }
            output.accept(answer.getString("output"));
        }
    }

    /** Not synchronized: it also ends a request that hangs. */
    @Override
    public void close() {
        Process running = process;
        if (running != null) {
            running.destroy();
        }
    }

    /** One caller builds it, the others wait. */
    private static synchronized File program(Kind kind) throws IOException {
        String project = kind.sources().get(0);
        String name = project.substring(0, project.indexOf('.'));
        File program = new File(kind.folder(), "out/" + name + (BaseUtilities.isWindows() ? ".exe" : ""));
        boolean changed = false;
        for (String source : kind.sources()) {
            Path file = kind.folder().toPath().resolve(source);
            String text = text(kind.owner(), source).replace("@FRAMEWORK@", "net" + DotnetSdk.newest() + ".0" + kind.framework());
            if (!Files.exists(file) || !Files.readString(file).equals(text)) {
                Files.createDirectories(kind.folder().toPath());
                Files.writeString(file, text);
                changed = true;
            }
        }
        if (changed || !program.isFile()) {
            Files.deleteIfExists(program.toPath()); // after a failed build the next one must not take the old program
            List<String> lines = DotnetSdk.run(kind.folder(), List.of("build", project, "-c", "Release", "-o", "out"));
            if (!program.isFile()) {
                throw new IOException(String.join("\n", lines));
            }
        }
        return program;
    }

    private static String text(Class<?> owner, String name) throws IOException {
        try (InputStream stream = owner.getResourceAsStream(name)) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
