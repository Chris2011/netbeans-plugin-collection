package io.github.chris2011.netbeans.plugins.nbpio.wizard;

import io.github.chris2011.netbeans.plugins.nbpio.cli.Board;
import io.github.chris2011.netbeans.plugins.nbpio.cli.PlatformIoCli;
import io.github.chris2011.netbeans.plugins.nbpio.examples.ArduinoExample;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Creates a project with "pio project init" and puts the first source file into it. */
final class ProjectCreator {

    static final String ARDUINO = "arduino";

    /** @param framework null for a board without one; @param example null for an empty sketch */
    record Request(Path folder, Board board, String framework, ArduinoExample example) {

        List<String> arguments() {
            List<String> result = new ArrayList<>(List.of("project", "init", "--project-dir", folder.toString(),
                    "--board", board.id(), "--no-install-dependencies")); // the first build installs them, with output
            if (framework != null) {
                result.addAll(List.of("--project-option", "framework=" + framework));
            }
            if (example != null && !example.libraries().isEmpty()) {
                result.addAll(List.of("--project-option", "lib_deps=" + String.join(", ", example.libraries())));
            }
            return result;
        }
    }

    private ProjectCreator() {
    }

    /** Returns the source file to open, null when there is none: only for Arduino there is a common start. */
    static Path create(Request request) throws IOException {
        Files.createDirectories(request.folder());
        PlatformIoCli.run(request.arguments().toArray(String[]::new));
        return addSources(request);
    }

    static Path addSources(Request request) throws IOException {
        Path sources = Files.createDirectories(request.folder().resolve("src"));
        if (request.example() != null) {
            for (Map.Entry<String, byte[]> file : request.example().files().entrySet()) {
                Files.write(sources.resolve(file.getKey()), file.getValue());
            }
            return sources.resolve(request.example().name() + ".ino");
        }
        if (!ARDUINO.equals(request.framework())) {
            return null;
        }
        Path main = sources.resolve("main.cpp");
        try (InputStream in = ProjectCreator.class.getResourceAsStream("main.cpp")) {
            Files.write(main, in.readAllBytes());
        }
        return main;
    }
}
