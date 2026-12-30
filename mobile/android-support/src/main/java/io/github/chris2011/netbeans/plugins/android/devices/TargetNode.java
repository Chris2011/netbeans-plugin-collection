package io.github.chris2011.netbeans.plugins.android.devices;

import io.github.chris2011.netbeans.plugins.android.devices.Target.Status;
import io.github.chris2011.netbeans.plugins.android.sdk.Adb;
import io.github.chris2011.netbeans.plugins.android.sdk.AndroidSdk;
import java.io.IOException;
import java.util.List;
import javax.swing.Action;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.ChildFactory;
import org.openide.nodes.Children;
import org.openide.nodes.Node;
import org.openide.util.NbBundle.Messages;

/** A device or an emulator; below it are its storage, the files of its apps and all of its files. */
@Messages({
    "STATUS_OFF=off", "STATUS_STARTING=starting...", "STATUS_READY=running",
    "STATUS_UNAUTHORIZED=allow debugging on the device", "STATUS_OFFLINE=offline",
    "# {0} - device", "# {1} - status", "LBL_Target={0} ({1})",
    "CTL_Start=Start", "CTL_ColdBoot=Cold Boot", "CTL_Wipe=Wipe Data and Start...", "CTL_Stop=Stop",
    "# {0} - emulator", "MSG_Starting=Starting {0}",
    "# {0} - emulator", "MSG_Stopping=Stopping {0}",
    "# {0} - emulator", "MSG_Wipe=All apps and files of {0} will be deleted. This cannot be undone. Continue?",
    "LBL_Storage=Storage", "LBL_Apps=Files of Debuggable Apps", "LBL_AllFiles=All Files", "LBL_NoApps=No debuggable app is installed"
})
final class TargetNode extends AbstractNode {

    private final Target target;
    private final Targets targets;

    TargetNode(Target target, Targets targets) {
        super(target.status() == Status.READY ? Children.create(new Places(target.serial()), true) : Children.LEAF);
        this.target = target;
        this.targets = targets;
        setName(target.name());
        setDisplayName(Bundle.LBL_Target(target.name(), switch (target.status()) {
            case OFF -> Bundle.STATUS_OFF();
            case STARTING -> Bundle.STATUS_STARTING();
            case READY -> Bundle.STATUS_READY();
            case UNAUTHORIZED -> Bundle.STATUS_UNAUTHORIZED();
            case OFFLINE -> Bundle.STATUS_OFFLINE();
        }));
        setIconBaseWithExtension("io/github/chris2011/netbeans/plugins/android/devices/" + (target.emulator() ? "emulator" : "phone") + ".svg");
    }

    boolean canStart() {
        return target.emulator() && target.status() == Status.OFF;
    }

    boolean canStop() {
        return target.emulator() && target.serial() != null;
    }

    void start(String... options) {
        AndroidSdk sdk = AndroidSdk.find();
        if (sdk != null) {
            targets.start(sdk, target, List.of(options));
        }
    }

    void stop() {
        AndroidSdk sdk = AndroidSdk.find();
        if (sdk != null) {
            DeviceTasks.run(Bundle.MSG_Stopping(target.name()), () -> new Adb(sdk.adb()).stopEmulator(target.serial()), targets::lookNow);
        }
    }

    private void wipe() {
        NotifyDescriptor question = new NotifyDescriptor.Confirmation(Bundle.MSG_Wipe(target.name()), NotifyDescriptor.YES_NO_OPTION);
        if (DialogDisplayer.getDefault().notify(question) == NotifyDescriptor.YES_OPTION) {
            start("-wipe-data");
        }
    }

    @Override
    public Action[] getActions(boolean context) {
        return target.emulator() ? new Action[]{
            NodeAction.of(Bundle.CTL_Start(), canStart(), this::start),
            NodeAction.of(Bundle.CTL_ColdBoot(), canStart(), () -> start("-no-snapshot-load")),
            NodeAction.of(Bundle.CTL_Wipe(), canStart(), this::wipe),
            null,
            NodeAction.of(Bundle.CTL_Stop(), canStop(), this::stop)
        } : new Action[0];
    }

    @Override
    public Action getPreferredAction() {
        return canStart() ? NodeAction.of(Bundle.CTL_Start(), true, this::start) : null;
    }

    private enum Place {
        STORAGE, APPS, ALL
    }

    private static final class Places extends ChildFactory<Place> {

        private final String serial;

        Places(String serial) {
            this.serial = serial;
        }

        @Override
        protected boolean createKeys(List<Place> toPopulate) {
            toPopulate.addAll(List.of(Place.values()));
            return true;
        }

        @Override
        protected Node createNodeForKey(Place place) {
            Adb adb = new Adb(AndroidSdk.find().adb());
            return switch (place) {
                case STORAGE -> FileNode.folder(new DeviceFiles(adb, serial, null), "/sdcard", Bundle.LBL_Storage());
                case APPS -> new AppsNode(adb, serial);
                case ALL -> FileNode.folder(new DeviceFiles(adb, serial, null), "", Bundle.LBL_AllFiles());
            };
        }
    }

    private static final class AppsNode extends AbstractNode {

        AppsNode(Adb adb, String serial) {
            super(Children.create(new ChildFactory<String>() {
                @Override
                protected boolean createKeys(List<String> toPopulate) {
                    try {
                        toPopulate.addAll(DeviceFiles.debuggableApps(adb, serial));
                        if (toPopulate.isEmpty()) {
                            toPopulate.add("");
                        }
                    } catch (IOException ex) {
                        toPopulate.add("");
                    }
                    return true;
                }

                @Override
                protected Node createNodeForKey(String app) {
                    if (app.isEmpty()) {
                        AbstractNode none = new AbstractNode(Children.LEAF);
                        none.setDisplayName(Bundle.LBL_NoApps());
                        return none;
                    }
                    return FileNode.folder(new DeviceFiles(adb, serial, app), "/data/data/" + app, app);
                }
            }, true));
            setDisplayName(Bundle.LBL_Apps());
            setIconBaseWithExtension("io/github/chris2011/netbeans/plugins/android/devices/app.svg");
        }
    }
}
