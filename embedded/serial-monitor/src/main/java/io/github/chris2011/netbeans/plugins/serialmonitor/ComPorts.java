package io.github.chris2011.netbeans.plugins.serialmonitor;

import com.fazecast.jSerialComm.SerialPort;
import com.fazecast.jSerialComm.SerialPortDataListener;
import com.fazecast.jSerialComm.SerialPortEvent;
import com.fazecast.jSerialComm.SerialPortInvalidPortException;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.openide.util.NbBundle.Messages;

/** The real ports, through jSerialComm. */
@Messages({
    "# {0} - port",
    "# {1} - error code",
    "ERR_Open=Cannot open {0}, another program may use it (error {1})",
    "# {0} - port",
    "ERR_Write=Cannot write to {0}"
})
final class ComPorts implements SerialPorts {

    private static final int WRITE_TIMEOUT_MS = 2000;

    static {
        // a folder of its own for the native library, so that no other program replaces it
        System.setProperty("fazecast.jSerialComm.appid", "netbeans-serial-monitor");
    }

    @Override
    public List<Port> list() {
        return Stream.of(SerialPort.getCommPorts())
                .map(p -> new Port(p.getSystemPortName(), p.getPortDescription())).toList();
    }

    @Override
    public Link open(PortSettings s, Consumer<byte[]> received, Runnable lost) throws IOException {
        SerialPort port;
        try {
            port = SerialPort.getCommPort(s.port());
        } catch (SerialPortInvalidPortException ex) {
            throw new IOException(ex.getMessage(), ex);
        }
        port.setComPortParameters(s.baudRate(), s.dataBits(),
                s.stopBits() == 2 ? SerialPort.TWO_STOP_BITS : SerialPort.ONE_STOP_BIT, parity(s.parity()));
        port.setFlowControl(flowControl(s.flowControl()));
        port.setComPortTimeouts(SerialPort.TIMEOUT_WRITE_BLOCKING, 0, WRITE_TIMEOUT_MS);
        if (!port.openPort()) {
            throw new IOException(Bundle.ERR_Open(s.port(), Integer.toString(port.getLastErrorCode())));
        }
        port.setDTR(); // boards with USB of their own send nothing without it
        port.addDataListener(new SerialPortDataListener() {
            @Override
            public int getListeningEvents() {
                return SerialPort.LISTENING_EVENT_DATA_RECEIVED | SerialPort.LISTENING_EVENT_PORT_DISCONNECTED;
            }

            @Override
            public void serialEvent(SerialPortEvent event) {
                if (event.getEventType() == SerialPort.LISTENING_EVENT_PORT_DISCONNECTED) {
                    lost.run();
                } else {
                    received.accept(event.getReceivedData());
                }
            }
        });
        return new OpenPort(port);
    }

    private static int parity(PortSettings.Parity parity) {
        return switch (parity) {
            case NONE -> SerialPort.NO_PARITY;
            case ODD -> SerialPort.ODD_PARITY;
            case EVEN -> SerialPort.EVEN_PARITY;
            case MARK -> SerialPort.MARK_PARITY;
            case SPACE -> SerialPort.SPACE_PARITY;
        };
    }

    private static int flowControl(PortSettings.FlowControl flowControl) {
        return switch (flowControl) {
            case NONE -> SerialPort.FLOW_CONTROL_DISABLED;
            case RTSCTS_IN -> SerialPort.FLOW_CONTROL_RTS_ENABLED;
            case RTSCTS_OUT -> SerialPort.FLOW_CONTROL_CTS_ENABLED;
            case XONXOFF_IN -> SerialPort.FLOW_CONTROL_XONXOFF_IN_ENABLED;
            case XONXOFF_OUT -> SerialPort.FLOW_CONTROL_XONXOFF_OUT_ENABLED;
        };
    }

    private record OpenPort(SerialPort port) implements Link {

        @Override
        public void send(byte[] data) throws IOException {
            if (port.writeBytes(data, data.length) != data.length) {
                throw new IOException(Bundle.ERR_Write(port.getSystemPortName()));
            }
        }

        @Override
        public void close() {
            port.removeDataListener();
            port.closePort();
        }
    }
}
