package io.github.chris2011.netbeans.plugins.nbpio.cli;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.openide.util.RequestProcessor;
import org.openide.windows.OnShowing;

/** All boards of PlatformIO. Loading takes seconds, so it starts together with the IDE. */
@OnShowing
public final class Boards implements Runnable {

    private static final RequestProcessor RP = new RequestProcessor(Boards.class);
    private static CompletableFuture<List<Board>> boards;

    /** Called by the platform when the main window opens. */
    @Override
    public void run() {
        load();
    }

    /** The boards, sorted by name. Tries again when the last time failed. */
    public static synchronized CompletableFuture<List<Board>> load() {
        if (boards == null || boards.isCompletedExceptionally()) {
            boards = CompletableFuture.supplyAsync(() -> {
                try {
                    return parse(PlatformIoCli.run("boards", "--json-output"));
                } catch (IOException ex) {
                    throw new CompletionException(ex);
                }
            }, RP);
        }
        return boards;
    }

    /** For another PlatformIO command. */
    public static synchronized void reload() {
        boards = null;
        load();
    }

    static List<Board> parse(String json) throws IOException {
        try {
            List<Board> result = new ArrayList<>();
            for (Object entry : new JSONArray(json)) {
                JSONObject board = (JSONObject) entry;
                List<String> frameworks = new ArrayList<>();
                JSONArray names = board.optJSONArray("frameworks");
                for (int i = 0; names != null && i < names.length(); i++) {
                    frameworks.add(names.getString(i));
                }
                result.add(new Board(board.getString("id"), board.getString("name"), board.getString("platform"),
                        List.copyOf(frameworks)));
            }
            result.sort(Comparator.comparing(Board::name, String.CASE_INSENSITIVE_ORDER));
            return List.copyOf(result);
        } catch (JSONException | ClassCastException ex) {
            throw new IOException(ex.getMessage(), ex);
        }
    }
}
