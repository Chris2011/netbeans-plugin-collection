package io.github.chris2011.netbeans.plugins.nbpio.cli;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.io.IOException;
import java.util.List;
import org.junit.Test;

public class BoardsTest {

    @Test
    public void readsTheAnswerOfPlatformIo() throws IOException {
        List<Board> boards = Boards.parse("""
                [{"id": "uno", "name": "Arduino Uno", "platform": "atmelavr", "frameworks": ["arduino"], "ram": 2048},
                 {"id": "8052ah", "name": "8052AH", "platform": "intel_mcs51", "frameworks": []},
                 {"id": "x", "name": "a board", "platform": "p"}]""");
        assertEquals(List.of(new Board("8052ah", "8052AH", "intel_mcs51", List.of()),
                new Board("x", "a board", "p", List.of()),
                new Board("uno", "Arduino Uno", "atmelavr", List.of("arduino"))), boards);
    }

    @Test
    public void refusesSomethingElse() {
        assertThrows(IOException.class, () -> Boards.parse("Please upgrade"));
        assertThrows(IOException.class, () -> Boards.parse("[1]"));
    }
}
