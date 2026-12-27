package io.github.chris2011.netbeans.plugins.nbsshfs.options;

import io.github.chris2011.netbeans.plugins.nbsshfs.fileops.RemoteFileOpener;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

public final class RemoteOptionsPanel extends JPanel {

    private final JCheckBox showSaveNotificationBox =
            new JCheckBox("Show notification after saving a remote file");

    public RemoteOptionsPanel() {
        setLayout(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        GridBagConstraints gc = new GridBagConstraints();
        gc.anchor    = GridBagConstraints.NORTHWEST;
        gc.insets    = new Insets(0, 0, 4, 0);
        gc.weightx   = 1.0;
        gc.fill      = GridBagConstraints.HORIZONTAL;
        gc.gridwidth = GridBagConstraints.REMAINDER;

        add(new JLabel("<html><b>nb-sshfs Notifications</b></html>"), gc);
        add(showSaveNotificationBox, gc);

        gc.weighty = 1.0;
        gc.fill    = GridBagConstraints.BOTH;
        add(new JPanel(), gc);
    }

    public void load()              { showSaveNotificationBox.setSelected(RemoteFileOpener.isShowSaveNotification()); }
    public void store()             { RemoteFileOpener.prefs().putBoolean(RemoteFileOpener.PREF_SHOW_SAVE_NOTIFICATION, showSaveNotificationBox.isSelected()); }
    public boolean isValid()        { return true; }
    public boolean isChanged()      { return showSaveNotificationBox.isSelected() != RemoteFileOpener.isShowSaveNotification(); }
}
