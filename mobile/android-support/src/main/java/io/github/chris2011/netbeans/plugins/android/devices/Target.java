package io.github.chris2011.netbeans.plugins.android.devices;

import io.github.chris2011.netbeans.plugins.android.sdk.Adb.Device;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A row of the window: a connected device, or an emulator that runs or could run. */
record Target(String name, boolean emulator, String serial, Status status) {

    enum Status {
        OFF, STARTING, READY, UNAUTHORIZED, OFFLINE
    }

    /**
     * @param avds names of all virtual devices
     * @param running serial number and virtual device of each emulator that runs
     * @param starting virtual devices that were started and do not answer yet
     * @param booted serial numbers of devices that have finished starting
     */
    static List<Target> of(List<String> avds, List<Device> devices, Map<String, String> running, Set<String> starting, Set<String> booted) {
        List<Target> targets = new ArrayList<>();
        Set<String> connected = new HashSet<>();
        for (Device device : devices) {
            String name = running.getOrDefault(device.serial(), device.model());
            connected.add(name);
            targets.add(new Target(name, device.isEmulator(), device.serial(), status(device, booted.contains(device.serial()))));
        }
        for (String avd : avds) {
            if (!connected.contains(avd)) {
                targets.add(new Target(avd, true, null, starting.contains(avd) ? Status.STARTING : Status.OFF));
            }
        }
        return targets;
    }

    private static Status status(Device device, boolean booted) {
        if (device.isReady()) {
            return booted ? Status.READY : Status.STARTING;
        }
        if (device.state().equals("unauthorized")) {
            return Status.UNAUTHORIZED;
        }
        return device.isEmulator() ? Status.STARTING : Status.OFFLINE;
    }
}
