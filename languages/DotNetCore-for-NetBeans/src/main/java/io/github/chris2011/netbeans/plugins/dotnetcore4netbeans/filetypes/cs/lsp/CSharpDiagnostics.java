package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.lsp;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.function.Consumer;

/** What the running language servers found, by the address of the file. */
final class CSharpDiagnostics {

    private static final CSharpDiagnostics INSTANCE = new CSharpDiagnostics();

    private final Map<Object, Map<String, List<Diagnostic>>> servers = new HashMap<>();
    private final Set<Consumer<Set<String>>> listeners = new CopyOnWriteArraySet<>();

    static CSharpDiagnostics getInstance() {
        return INSTANCE;
    }

    /** @param listener gets the addresses of the files that changed, on any thread */
    void addListener(Consumer<Set<String>> listener) {
        listeners.add(listener);
    }

    void removeListener(Consumer<Set<String>> listener) {
        listeners.remove(listener);
    }

    synchronized List<Diagnostic> of(String uri) {
        return servers.values().stream().map(files -> files.getOrDefault(uri, List.of()))
                .flatMap(List::stream).distinct().toList(); // two projects of one solution each have a server
    }

    synchronized Set<String> files() {
        Set<String> files = new TreeSet<>();
        servers.values().forEach(f -> files.addAll(f.keySet()));
        return files;
    }

    void updateFile(Object server, String uri, List<Diagnostic> found) {
        synchronized (this) {
            servers.computeIfAbsent(server, s -> new HashMap<>()).put(uri, found);
        }
        changed(Set.of(uri));
    }

    /** @param found everything the server knows, without an entry for files that are fine */
    void updateAll(Object server, Map<String, List<Diagnostic>> found) {
        Set<String> files = new TreeSet<>(found.keySet());
        synchronized (this) {
            Map<String, List<Diagnostic>> old = found.isEmpty() ? servers.remove(server) : servers.put(server, new HashMap<>(found));
            if (old != null) {
                files.addAll(old.keySet());
            }
        }
        changed(files);
    }

    private void changed(Set<String> files) {
        listeners.forEach(l -> l.accept(files));
    }
}
