package io.github.chris2011.netbeans.plugins.githubrepositoryviewer;

import java.util.List;
import java.util.stream.Stream;
import org.netbeans.api.keyring.Keyring;
import org.openide.util.NbBundle.Messages;
import org.openide.util.NbPreferences;

/** The users in the window. Their tokens are in the keyring of the IDE, never in a file of ours. */
@Messages({
    "# {0} - user",
    "MSG_Keyring=GitHub token for the repositories of {0}"
})
final class Users {

    private static final String KEY = "users";
    private static final String TOKEN = "github-repository-viewer.";

    private Users() {
    }

    static List<String> all() {
        return names(NbPreferences.forModule(Users.class).get(KEY, ""));
    }

    /** What the user typed, with commas between the names. */
    static List<String> names(String text) {
        return Stream.of(text.split("[,\\s]+")).filter(s -> !s.isEmpty()).distinct().toList();
    }

    static void add(String user, char[] token) {
        if (token.length > 0) {
            Keyring.save(TOKEN + user, token, Bundle.MSG_Keyring(user));
        }
        store(Stream.concat(all().stream(), Stream.of(user)).distinct().toList());
    }

    static void remove(String user) {
        Keyring.delete(TOKEN + user);
        store(all().stream().filter(u -> !u.equals(user)).toList());
    }

    /** Not for the event thread: the keyring may ask for its password. */
    static String token(String user) {
        char[] token = Keyring.read(TOKEN + user);
        return token == null ? "" : new String(token);
    }

    private static void store(List<String> users) {
        NbPreferences.forModule(Users.class).put(KEY, String.join(",", users));
    }
}
