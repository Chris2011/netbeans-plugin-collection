package io.github.chris2011.netbeans.plugins.android.devices;

import java.awt.event.ActionEvent;
import javax.swing.AbstractAction;
import javax.swing.Action;

/** An entry of a context menu. */
final class NodeAction extends AbstractAction {

    private final Runnable work;

    private NodeAction(String name, Runnable work) {
        super(name);
        this.work = work;
    }

    static Action of(String name, boolean enabled, Runnable work) {
        NodeAction action = new NodeAction(name, work);
        action.setEnabled(enabled);
        return action;
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        work.run();
    }
}
