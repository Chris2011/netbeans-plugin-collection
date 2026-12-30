package io.github.chris2011.netbeans.plugins.nbpio.wizard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import io.github.chris2011.netbeans.plugins.nbpio.cli.Board;
import io.github.chris2011.netbeans.plugins.nbpio.cli.PlatformIoCli;
import io.github.chris2011.netbeans.plugins.nbpio.examples.ArduinoExample;
import io.github.chris2011.netbeans.plugins.nbpio.examples.ArduinoExamples;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class ProjectCreatorTest {

    private static final Board LEONARDO = new Board("leonardo", "Arduino Leonardo", "atmelavr", List.of("arduino"));

    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void hasTheExamplesOfTheArduinoIde() throws IOException {
        List<ArduinoExample> examples = ArduinoExamples.all();
        assertEquals(81, examples.size());
        assertEquals("01.Basics / AnalogReadSerial", examples.get(0).toString());
        assertEquals("a header comes along", 2, example("toneMelody").files().size());
        assertEquals(List.of(), example("Blink").libraries());
        assertEquals(List.of("arduino-libraries/Keyboard", "arduino-libraries/Mouse"),
                example("KeyboardAndMouseControl").libraries());
    }

    @Test
    public void copiesTheExample() throws IOException {
        Path folder = temp.getRoot().toPath();
        Path source = ProjectCreator.addSources(request(folder, "arduino", example("toneMelody")));
        assertEquals(folder.resolve("src/toneMelody.ino"), source);
        assertTrue(Files.readString(source).contains("void setup()"));
        assertTrue(Files.exists(folder.resolve("src/pitches.h")));
    }

    @Test
    public void startsWithAnEmptySketchForArduinoOnly() throws IOException {
        Path folder = temp.getRoot().toPath();
        assertNull(ProjectCreator.addSources(request(folder, "espidf", null)));
        Path source = ProjectCreator.addSources(request(folder, "arduino", null));
        assertTrue(Files.readString(source).contains("#include <Arduino.h>"));
    }

    @Test
    public void createsAProjectWithTheRealCommand() throws IOException {
        Assume.assumeFalse("PlatformIO is not installed here", PlatformIoCli.detect().isEmpty());
        Path folder = temp.getRoot().toPath().resolve("my project");
        ProjectCreator.create(request(folder, "arduino", example("KeyboardAndMouseControl")));
        String ini = Files.readString(folder.resolve("platformio.ini"));
        assertTrue(ini, ini.contains("board = leonardo"));
        assertTrue(ini, ini.contains("framework = arduino"));
        assertTrue(ini, ini.contains("arduino-libraries/Mouse"));
    }

    private static ProjectCreator.Request request(Path folder, String framework, ArduinoExample example) {
        return new ProjectCreator.Request(folder, LEONARDO, framework, example);
    }

    private static ArduinoExample example(String name) throws IOException {
        return ArduinoExamples.all().stream().filter(e -> e.name().equals(name)).findAny().orElseThrow();
    }
}
