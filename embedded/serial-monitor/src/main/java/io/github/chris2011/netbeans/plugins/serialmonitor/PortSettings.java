package io.github.chris2011.netbeans.plugins.serialmonitor;

import java.util.prefs.Preferences;

/** How to open a serial port. {@code port} is empty as long as the user has not chosen one. */
record PortSettings(String port, int baudRate, FlowControl flowControl, int dataBits, Parity parity, int stopBits) {

    enum FlowControl { NONE, RTSCTS_IN, RTSCTS_OUT, XONXOFF_IN, XONXOFF_OUT }

    enum Parity { NONE, ODD, EVEN, MARK, SPACE }

    static final PortSettings DEFAULT = new PortSettings("", 9600, FlowControl.NONE, 8, Parity.NONE, 1);

    PortSettings withPort(String name) {
        return new PortSettings(name, baudRate, flowControl, dataBits, parity, stopBits);
    }

    void save(Preferences prefs) {
        prefs.put("port", port);
        prefs.putInt("baudRate", baudRate);
        prefs.put("flowControl", flowControl.name());
        prefs.putInt("dataBits", dataBits);
        prefs.put("parity", parity.name());
        prefs.putInt("stopBits", stopBits);
    }

    static PortSettings load(Preferences prefs) {
        return new PortSettings(prefs.get("port", DEFAULT.port), prefs.getInt("baudRate", DEFAULT.baudRate),
                FlowControl.valueOf(prefs.get("flowControl", DEFAULT.flowControl.name())),
                prefs.getInt("dataBits", DEFAULT.dataBits),
                Parity.valueOf(prefs.get("parity", DEFAULT.parity.name())), prefs.getInt("stopBits", DEFAULT.stopBits));
    }
}
