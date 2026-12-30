package io.github.chris2011.netbeans.plugins.android.sdk;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import org.netbeans.api.options.OptionsDisplayer;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionRegistration;
import org.openide.util.NbBundle.Messages;

/** Menu Android - Android SDK. */
@ActionID(category = "Tools", id = "io.github.chris2011.netbeans.plugins.android.sdk.SdkOptionsAction")
@ActionRegistration(displayName = "#CTL_SdkOptions")
@ActionReference(path = "Menu/Android", position = 900, separatorBefore = 850)
@Messages("CTL_SdkOptions=Android SDK...")
public final class SdkOptionsAction implements ActionListener {

    @Override
    public void actionPerformed(ActionEvent e) {
        OptionsDisplayer.getDefault().open("Advanced/Android");
    }
}
