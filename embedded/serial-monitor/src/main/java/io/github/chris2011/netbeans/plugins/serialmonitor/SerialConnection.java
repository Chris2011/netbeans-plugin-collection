package io.github.chris2011.netbeans.plugins.serialmonitor;

import io.github.chris2011.netbeans.plugins.serialmonitor.SerialPorts.Link;
import io.github.chris2011.netbeans.plugins.serialmonitor.SerialPorts.Port;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * Keeps the connection to one board: connects when it is plugged in, notices when it is gone and connects again when it
 * is back. All work runs in the executor, which has to run one task after the other; {@link #check} has to be called
 * regularly.
 */
final class SerialConnection {

    /** Called in the executor, {@code received} on a thread of the port. */
    interface Listener {

        void portsChanged(List<Port> now, List<Port> added, List<Port> removed);

        void connected(PortSettings settings);

        /** @param lost the board is gone, false: the user disconnected */
        void disconnected(PortSettings settings, boolean lost);

        void failed(PortSettings settings, String message);

        void received(String text);

        void sent(String text);
    }

    private final SerialPorts ports;
    private final Executor executor;
    private final Listener listener;

    private PortSettings settings = PortSettings.DEFAULT;
    private List<Port> known; // null before the first check
    private Link link;
    private boolean waiting; // for the port of the settings to come (back)
    private boolean paused; // by the user: no connection without being asked
    private boolean failureShown;

    SerialConnection(SerialPorts ports, Executor executor, Listener listener) {
        this.ports = ports;
        this.executor = executor;
        this.listener = listener;
    }

    /** Uses the port of the settings as soon as it is there, or else the first one that is plugged in. */
    void start(PortSettings initial) {
        executor.execute(() -> {
            settings = initial;
            waiting = !initial.port().isEmpty();
            paused = false;
            failureShown = false;
            known = null;
        });
    }

    void connect(PortSettings wanted) {
        executor.execute(() -> {
            close(false);
            settings = wanted;
            paused = false;
            failureShown = false;
            waiting = false;
            open();
        });
    }

    void reconnect() {
        executor.execute(() -> connect(settings));
    }

    void disconnect() {
        executor.execute(() -> {
            boolean waited = link == null && waiting;
            waiting = false;
            paused = true;
            close(false);
            if (waited) {
                listener.disconnected(settings, false);
            }
        });
    }

    void send(String text) {
        executor.execute(() -> {
            if (link == null) {
                return;
            }
            try {
                link.send(text.getBytes(StandardCharsets.UTF_8));
                listener.sent(text);
            } catch (IOException ex) {
                listener.failed(settings, ex.getMessage());
            }
        });
    }

    /** Compares the ports with those of the last call. */
    void check() {
        executor.execute(() -> {
            List<Port> now = ports.list();
            List<Port> before = known;
            known = now;
            if (!now.equals(before)) {
                List<Port> added = before == null ? List.of() : without(now, before);
                List<Port> removed = before == null ? List.of() : without(before, now);
                listener.portsChanged(now, added, removed);
                if (link != null && !contains(now, settings.port())) {
                    close(true);
                } else if (link == null && !waiting && !paused && !added.isEmpty()) {
                    settings = settings.withPort(added.get(0).name());
                    waiting = true;
                    failureShown = false;
                }
            }
            if (link == null && waiting && contains(now, settings.port())) {
                open();
            }
        });
    }

    private void open() {
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE).onUnmappableCharacter(CodingErrorAction.REPLACE);
        ByteBuffer rest = ByteBuffer.allocate(8); // start of a character whose other bytes come with the next data
        Link[] opened = new Link[1];
        try {
            opened[0] = ports.open(settings, data -> listener.received(decode(decoder, rest, data)),
                    () -> executor.execute(() -> {
                        if (link != null && link == opened[0]) { // not a newer connection
                            close(true);
                        }
                    }));
            link = opened[0];
            waiting = false;
            failureShown = false;
            listener.connected(settings);
        } catch (IOException ex) {
            if (!failureShown) { // a board that is just back is often busy for a moment: try again, say it once
                failureShown = true;
                listener.failed(settings, ex.getMessage());
            }
        }
    }

    private void close(boolean lost) {
        if (link != null) {
            link.close();
            link = null;
            waiting = lost;
            listener.disconnected(settings, lost);
        }
    }

    private static String decode(CharsetDecoder decoder, ByteBuffer rest, byte[] data) {
        ByteBuffer in = ByteBuffer.allocate(rest.position() + data.length).put(rest.flip()).put(data).flip();
        CharBuffer out = CharBuffer.allocate(in.remaining() + 1);
        decoder.decode(in, out, false);
        rest.clear().put(in);
        return out.flip().toString();
    }

    private static boolean contains(List<Port> ports, String name) {
        return ports.stream().anyMatch(p -> p.name().equals(name));
    }

    private static List<Port> without(List<Port> ports, List<Port> others) {
        return ports.stream().filter(p -> !contains(others, p.name())).toList();
    }
}
