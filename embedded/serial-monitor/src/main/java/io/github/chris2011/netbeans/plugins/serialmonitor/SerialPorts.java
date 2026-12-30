package io.github.chris2011.netbeans.plugins.serialmonitor;

import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

/** The serial ports of the computer. */
interface SerialPorts {

    record Port(String name, String description) {

        @Override
        public String toString() {
            return description.isBlank() || description.equals(name) ? name : name + " – " + description;
        }
    }

    /** An open port. */
    interface Link {

        void send(byte[] data) throws IOException;

        void close();
    }

    List<Port> list();

    /**
     * May take seconds, for example with a Bluetooth port.
     *
     * @param received gets the data of the board, on a thread of the port
     * @param lost runs when the board is gone, on a thread of the port
     */
    Link open(PortSettings settings, Consumer<byte[]> received, Runnable lost) throws IOException;
}
