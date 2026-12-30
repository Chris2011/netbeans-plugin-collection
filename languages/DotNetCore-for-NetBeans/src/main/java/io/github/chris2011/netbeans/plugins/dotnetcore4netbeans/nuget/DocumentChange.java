package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.nuget;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Any change of the text. */
record DocumentChange(Runnable action) implements DocumentListener {

    @Override
    public void insertUpdate(DocumentEvent e) {
        action.run();
    }

    @Override
    public void removeUpdate(DocumentEvent e) {
        action.run();
    }

    @Override
    public void changedUpdate(DocumentEvent e) {
    }
}
