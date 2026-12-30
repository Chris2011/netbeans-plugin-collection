package io.github.chris2011.netbeans.plugins.serialmonitor;

import static org.junit.Assert.assertEquals;

import io.github.chris2011.netbeans.plugins.serialmonitor.SerialPorts.Port;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.Test;

public class SerialConnectionTest {

    private static final Port UNO = new Port("COM5", "Arduino Uno");
    private static final Port ESP = new Port("COM7", "CP2102");

    private final FakePorts ports = new FakePorts();
    private final Log log = new Log();
    private final SerialConnection connection = new SerialConnection(ports, Runnable::run, log);

    @Test
    public void connectsToABoardThatIsPluggedIn() {
        connection.start(PortSettings.DEFAULT);
        connection.check();
        log.expect("ports 0 +[] -[]");

        ports.plugged = List.of(UNO);
        connection.check();
        log.expect("ports 1 +[COM5] -[]", "connected COM5");
    }

    @Test
    public void leavesPortsAloneThatWereThereBefore() {
        ports.plugged = List.of(ESP); // a Bluetooth port, for example
        connection.start(PortSettings.DEFAULT);
        connection.check();
        log.expect("ports 1 +[] -[]");
    }

    @Test
    public void usesThePortOfTheLastTime() {
        ports.plugged = List.of(ESP, UNO);
        connection.start(PortSettings.DEFAULT.withPort("COM5"));
        connection.check();
        log.expect("ports 2 +[] -[]", "connected COM5");
    }

    @Test
    public void connectsAgainWhenTheBoardIsBack() {
        connected();
        ports.plugged = List.of();
        connection.check();
        log.expect("ports 0 +[] -[COM5]", "lost COM5");
        assertEquals("closed", 0, ports.open);

        ports.plugged = List.of(ESP); // another one does not count as "back"
        connection.check();
        log.expect("ports 1 +[COM7] -[]");

        ports.plugged = List.of(ESP, UNO);
        ports.failure = "busy"; // Windows needs a moment
        connection.check();
        connection.check();
        log.expect("ports 2 +[COM5] -[]", "failed busy");
        ports.failure = null;
        connection.check();
        log.expect("connected COM5");
    }

    @Test
    public void thePortReportsTheLossFirst() {
        connected();
        Runnable oldPort = ports.lost;
        ports.lost.run();
        log.expect("lost COM5");
        connection.check(); // was only a hiccup
        log.expect("connected COM5");
        oldPort.run();
        log.expect();
    }

    @Test
    public void staysDisconnectedWhenTheUserSaysSo() {
        connected();
        connection.disconnect();
        log.expect("disconnected COM5");
        ports.plugged = List.of(UNO, ESP);
        connection.check();
        log.expect("ports 2 +[COM7] -[]");
        connection.reconnect();
        log.expect("connected COM5");
    }

    @Test
    public void stopsWaitingWhenTheUserSaysSo() {
        connected();
        ports.plugged = List.of();
        connection.check();
        log.lines.clear();
        connection.disconnect();
        log.expect("disconnected COM5");
        ports.plugged = List.of(UNO);
        connection.check();
        log.expect("ports 1 +[COM5] -[]");
    }

    @Test
    public void sendsAndReceives() {
        connected();
        connection.send("Grüße\r\n");
        assertEquals("Grüße\r\n", new String(ports.sent, StandardCharsets.UTF_8));
        log.expect("sent Grüße\r\n");

        byte[] data = "21 °C €".getBytes(StandardCharsets.UTF_8);
        for (byte b : data) { // characters arrive in pieces
            ports.received.accept(new byte[] {b});
        }
        assertEquals("21 °C €", log.received.toString());
        ports.received.accept(new byte[] {(byte) 0xff, 'x'}); // wrong baud rate: garbage, no exception
        assertEquals("21 °C €\ufffdx", log.received.toString());
    }

    @Test
    public void saysWhyAPortDoesNotOpen() {
        ports.plugged = List.of(UNO);
        ports.failure = "busy";
        connection.start(PortSettings.DEFAULT);
        connection.connect(PortSettings.DEFAULT.withPort("COM5"));
        log.expect("failed busy");
    }

    private void connected() {
        ports.plugged = List.of(UNO);
        connection.start(PortSettings.DEFAULT.withPort("COM5"));
        connection.check();
        log.lines.clear();
    }

    private static final class FakePorts implements SerialPorts {

        private List<Port> plugged = List.of();
        private String failure;
        private Consumer<byte[]> received;
        private Runnable lost;
        private byte[] sent;
        private int open;

        @Override
        public List<Port> list() {
            return plugged;
        }

        @Override
        public Link open(PortSettings settings, Consumer<byte[]> received, Runnable lost) throws IOException {
            if (failure != null) {
                throw new IOException(failure);
            }
            this.received = received;
            this.lost = lost;
            open++;
            return new Link() {
                @Override
                public void send(byte[] data) {
                    sent = data;
                }

                @Override
                public void close() {
                    open--;
                }
            };
        }
    }

    private static final class Log implements SerialConnection.Listener {

        private final List<String> lines = new ArrayList<>();
        private final StringBuilder received = new StringBuilder();

        void expect(String... expected) {
            assertEquals(List.of(expected), lines);
            lines.clear();
        }

        @Override
        public void portsChanged(List<Port> now, List<Port> added, List<Port> removed) {
            lines.add("ports " + now.size() + " +" + names(added) + " -" + names(removed));
        }

        @Override
        public void connected(PortSettings settings) {
            lines.add("connected " + settings.port());
        }

        @Override
        public void disconnected(PortSettings settings, boolean lost) {
            lines.add((lost ? "lost " : "disconnected ") + settings.port());
        }

        @Override
        public void failed(PortSettings settings, String message) {
            lines.add("failed " + message);
        }

        @Override
        public void received(String text) {
            received.append(text);
        }

        @Override
        public void sent(String text) {
            lines.add("sent " + text);
        }

        private static List<String> names(List<Port> ports) {
            return ports.stream().map(Port::name).toList();
        }
    }
}
