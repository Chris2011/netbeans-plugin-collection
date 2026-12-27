package io.github.chris2011.netbeans.plugins.nbsshfs.tree;

import io.github.chris2011.netbeans.plugins.nbsshfs.connection.RemoteConnectionManager;
import io.github.chris2011.netbeans.plugins.nbsshfs.connection.RemoteConnectionManager.ConnectListener;
import io.github.chris2011.netbeans.plugins.nbsshfs.connection.RemoteConnectionManager.DisconnectListener;
import io.github.chris2011.netbeans.plugins.nbsshfs.fileops.RemoteFileObject;
import io.github.chris2011.netbeans.plugins.nbsshfs.fileops.RemoteFileOpener;
import io.github.chris2011.netbeans.plugins.nbsshfs.icons.RemoteIcons;
import io.github.chris2011.netbeans.plugins.nbsshfs.internal.PathUtils;
import java.awt.Image;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import org.openide.loaders.DataLoaderPool;
import org.openide.nodes.AbstractNode;
import org.openide.nodes.ChildFactory;
import org.openide.nodes.Children;
import org.openide.nodes.Node;
import org.openide.util.Utilities;

public class LazyFolderLoadingChildren extends ChildFactory.Detachable<RemoteFileObject> {

    private final String path;
    private final ChangeListener loaderPoolListener = (ChangeEvent e) -> refresh(false);
    private volatile boolean awaitingReconnect = false;

    public LazyFolderLoadingChildren(String path) {
        this.path = path;
    }

    @Override
    protected void addNotify() {
        super.addNotify();
        DataLoaderPool.getDefault().addChangeListener(loaderPoolListener);
        RemoteConnectionManager mgr = RemoteConnectionManager.getInstance();
        mgr.addDisconnectListener(onDisconnect);
        mgr.addConnectListener(onReconnect);
    }

    @Override
    protected void removeNotify() {
        RemoteConnectionManager mgr = RemoteConnectionManager.getInstance();
        mgr.removeConnectListener(onReconnect);
        mgr.removeDisconnectListener(onDisconnect);
        DataLoaderPool.getDefault().removeChangeListener(loaderPoolListener);
        super.removeNotify();
    }

    private final DisconnectListener onDisconnect = (u, h, p) -> awaitingReconnect = true;
    private final ConnectListener    onReconnect  = (u, h)    -> { if (awaitingReconnect) refresh(false); };

    @Override
    protected boolean createKeys(List<RemoteFileObject> toPopulate) {
        RemoteConnectionManager mgr = RemoteConnectionManager.getInstance();

        // First attempt — only if connected
        if (mgr.isConnected()) {
            List<RemoteFileObject> result = mgr.listFiles(path);
            // Check connection again after the call: if still up, the result is valid
            // (even an empty list means the folder is genuinely empty)
            if (mgr.isConnected()) {
                awaitingReconnect = false;
                toPopulate.addAll(result);
                return true;
            }
            // Connection dropped during listFiles — fall through to reconnect
        }

        // Not connected — register the latch BEFORE triggering the dialog to avoid
        // a race where reconnect completes before we start waiting.
        awaitingReconnect = true;

        CountDownLatch latch = new CountDownLatch(1);
        AtomicBoolean reconnected = new AtomicBoolean(false);

        ConnectListener waitForReconnect = (u, h) -> {
            reconnected.set(true);
            latch.countDown();
        };
        mgr.addConnectListener(waitForReconnect);

        // If already reconnected between the isConnected() check and here, don't block.
        if (!mgr.isConnected()) {
            mgr.notifyDisconnected(); // triggers ReconnectHandler → password dialog on EDT
            try {
                latch.await(5, TimeUnit.MINUTES);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        } else {
            // Reconnected in the meantime — no need to wait
            reconnected.set(true);
        }

        mgr.removeConnectListener(waitForReconnect);

        if (reconnected.get() && mgr.isConnected()) {
            awaitingReconnect = false;
            toPopulate.addAll(mgr.listFiles(path));
        }
        return true;
    }

    @Override
    protected Node createNodeForKey(RemoteFileObject key) {
        Children children = key.isDirectory()
                ? Children.create(new LazyFolderLoadingChildren(PathUtils.join(path, key.getName())), true)
                : Children.LEAF;

        return new AbstractNode(children) {
            @Override public String getDisplayName() { return key.getName(); }
            @Override public String getName()        { return key.getName(); }

            @Override
            public Image getIcon(int type) {
                return key.isDirectory()
                        ? RemoteIcons.getFolderImage(false)
                        : RemoteIcons.getFileIconByName(key.getName());
            }

            @Override
            public Image getOpenedIcon(int type) {
                return key.isDirectory()
                        ? RemoteIcons.getFolderImage(true)
                        : RemoteIcons.getFileIconByName(key.getName());
            }

            @Override
            public Action getPreferredAction() {
                return key.isDirectory() ? null : openAction();
            }

            @Override
            public Action[] getActions(boolean context) {
                List<Action> actions = new ArrayList<>();
                if (!key.isDirectory()) {
                    actions.add(openAction());
                    actions.add(null);
                }
                actions.addAll(Utilities.actionsForPath("Loaders/folder/any/Actions"));
                actions.addAll(Utilities.actionsForPath("Loaders/any/any/Actions"));
                Action[] superActions = super.getActions(context);
                if (superActions.length > 0) {
                    actions.add(null);
                    for (Action a : superActions) actions.add(a);
                }
                return actions.toArray(new Action[0]);
            }

            private Action openAction() {
                return new AbstractAction("Open") {
                    @Override public void actionPerformed(ActionEvent e) {
                        RemoteFileOpener.openFile(key);
                    }
                };
            }
        };
    }
}
