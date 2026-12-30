package io.github.chris2011.netbeans.plugins.android.devices;

import io.github.chris2011.netbeans.plugins.android.sdk.Adb;
import io.github.chris2011.netbeans.plugins.android.sdk.Adb.Device;
import io.github.chris2011.netbeans.plugins.android.sdk.AndroidSdk;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.openide.nodes.ChildFactory;
import org.openide.nodes.Node;
import org.openide.util.RequestProcessor;

/** Devices and emulators, looked up again and again while the window is visible. */
final class Targets extends ChildFactory<Target> {

    private static final Logger LOG = Logger.getLogger(Targets.class.getName());
    // shortcut: asks every 3 s, "adb track-devices" would report changes at once
    private static final int INTERVAL_SECONDS = 3;
    private static final RequestProcessor RP = new RequestProcessor("Android device list", 1);

    private final Set<String> starting = ConcurrentHashMap.newKeySet();
    private final Map<String, String> running = new HashMap<>();
    private final Set<String> booted = new HashSet<>();
    private volatile List<Target> targets = List.of();
    private ScheduledFuture<?> polling;

    void watch() {
        if (polling == null) {
            polling = RP.scheduleWithFixedDelay(this::look, 0, INTERVAL_SECONDS, TimeUnit.SECONDS);
        }
    }

    void rest() {
        if (polling != null) {
            polling.cancel(false);
            polling = null;
        }
    }

    void lookNow() {
        RP.post(this::look);
    }

    void start(AndroidSdk sdk, Target target, List<String> options) {
        starting.add(target.name());
        lookNow();
        DeviceTasks.run(Bundle.MSG_Starting(target.name()), () -> {
            try {
                Emulators.start(sdk, target.name(), options);
            } catch (IOException ex) {
                starting.remove(target.name());
                throw ex;
            }
        }, this::lookNow);
    }

    private void look() {
        AndroidSdk sdk = AndroidSdk.find();
        List<Target> now = List.of();
        if (sdk != null) {
            now = Target.of(Emulators.names(), sdk.adb().isFile() ? devices(new Adb(sdk.adb())) : List.of(), running, starting, booted);
        }
        if (!now.equals(targets)) {
            targets = now;
            refresh(false);
        }
    }

    private List<Device> devices(Adb adb) {
        List<Device> devices;
        try {
            devices = adb.devices();
        } catch (IOException ex) {
            LOG.log(Level.INFO, "adb does not answer", ex);
            return List.of();
        }
        Set<String> serials = new HashSet<>();
        for (Device device : devices) {
            serials.add(device.serial());
            try {
                if (device.isEmulator() && !running.containsKey(device.serial())) {
                    running.put(device.serial(), adb.avdName(device.serial()));
                    starting.remove(running.get(device.serial()));
                }
                if (device.isReady() && !booted.contains(device.serial())
                        && adb.shell(device.serial(), "getprop sys.boot_completed").strip().equals("1")) {
                    booted.add(device.serial());
                }
            } catch (IOException ex) {
                LOG.log(Level.FINE, "Still starting: " + device.serial(), ex);
            }
        }
        running.keySet().retainAll(serials);
        booted.retainAll(serials);
        return devices;
    }

    @Override
    protected boolean createKeys(List<Target> toPopulate) {
        toPopulate.addAll(targets);
        return true;
    }

    @Override
    protected Node createNodeForKey(Target target) {
        return new TargetNode(target, this);
    }
}
