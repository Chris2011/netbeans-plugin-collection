package io.github.chris2011.netbeans.plugins.nbsshfs.ui;

import org.openide.modules.OnStart;

/** Runs once when the module is loaded. Installs global handlers. */
@OnStart
public final class NbSshfsStartup implements Runnable {

    @Override
    public void run() {
        ReconnectHandler.install();
    }
}
