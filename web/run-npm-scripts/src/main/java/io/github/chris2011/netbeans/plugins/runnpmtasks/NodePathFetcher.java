package io.github.chris2011.netbeans.plugins.runnpmtasks;

import java.util.prefs.Preferences;
import org.openide.util.NbPreferences;

public class NodePathFetcher {

    private static final String NODE_PREF_KEY = "node.path";  // Key for Node.js path
    private static final String NPM_PREF_KEY = "npm.path";    // Key for npm path
    private static final String NODEJS_PREF_PATH = "/org/netbeans/modules/javascript/nodejs/nodejs";

    public static String getNodePath() {
        Preferences prefs = NbPreferences.root().node(NODEJS_PREF_PATH);
        System.out.println("Test");
        return prefs.get(NODE_PREF_KEY, null);
    }

    public static String getNpmPath() {
        Preferences prefs = NbPreferences.root().node(NODEJS_PREF_PATH);
        return prefs.get(NPM_PREF_KEY, null);
    }
}
