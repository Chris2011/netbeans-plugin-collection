package io.github.chris2011.netbeans.plugins.android.sdk;

import java.beans.PropertyChangeListener;
import javax.swing.JComponent;
import org.netbeans.spi.options.OptionsPanelController;
import org.openide.util.HelpCtx;
import org.openide.util.Lookup;
import org.openide.util.NbBundle.Messages;

/** Options - Miscellaneous - Android. */
@OptionsPanelController.SubRegistration(id = "Android", displayName = "#CTL_Android", keywords = "#KW_Android", keywordsCategory = "Advanced/Android")
@Messages({"CTL_Android=Android", "KW_Android=android, sdk, emulator, adb"})
public final class AndroidOptionsController extends OptionsPanelController {

    private final AndroidOptionsPanel panel = new AndroidOptionsPanel();

    @Override
    public void update() {
        panel.setSdk(AndroidSdk.chosen());
    }

    @Override
    public void applyChanges() {
        AndroidSdk.choose(panel.sdk());
    }

    @Override
    public void cancel() {
        // nothing is saved before applyChanges
    }

    @Override
    public boolean isValid() {
        return panel.isComplete();
    }

    @Override
    public boolean isChanged() {
        return !panel.sdk().equals(AndroidSdk.chosen());
    }

    @Override
    public HelpCtx getHelpCtx() {
        return null;
    }

    @Override
    public JComponent getComponent(Lookup masterLookup) {
        return panel;
    }

    @Override
    public void addPropertyChangeListener(PropertyChangeListener listener) {
        panel.addPropertyChangeListener(PROP_VALID, listener);
    }

    @Override
    public void removePropertyChangeListener(PropertyChangeListener listener) {
        panel.removePropertyChangeListener(PROP_VALID, listener);
    }
}
