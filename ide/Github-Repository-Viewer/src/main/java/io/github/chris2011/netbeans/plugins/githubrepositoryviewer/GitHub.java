package io.github.chris2011.netbeans.plugins.githubrepositoryviewer;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.openide.util.NbBundle.Messages;

/** Reads from the REST API of GitHub. Not for the event thread. */
@Messages({
    "# {0} - user",
    "ERR_NotFound=GitHub does not know {0}.",
    "ERR_Token=GitHub refused the token. Add the user again with a new one.",
    "ERR_Limit=GitHub allows no more requests for now. Add a token, or wait an hour.",
    "# {0} - status",
    "ERR_Status=GitHub answered with status {0}."
})
final class GitHub {

    record Repository(String owner, String name, boolean isPrivate, String page, String cloneUrl) {

        @Override
        public String toString() {
            return name;
        }
    }

    private static final int PAGE = 100; // the most that GitHub allows
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private final String api;
    private final String token;

    /** @param token empty for what everybody can see */
    GitHub(String api, String token) {
        this.api = api;
        this.token = token;
    }

    /** The repositories of a user or an organization; the private ones only for the user the token belongs to. */
    List<Repository> repositories(String user) throws IOException {
        boolean own = !token.isEmpty() && new JSONObject(get("/user", user)).optString("login").equalsIgnoreCase(user);
        String path = own ? "/user/repos?affiliation=owner&sort=full_name" : "/users/" + encode(user) + "/repos?sort=full_name";
        List<Repository> result = new ArrayList<>();
        for (JSONObject repo : pages(path, user)) {
            result.add(new Repository(repo.getJSONObject("owner").getString("login"), repo.getString("name"),
                    repo.optBoolean("private"), repo.getString("html_url"), repo.getString("clone_url")));
        }
        return result;
    }

    List<String> branches(Repository repo) throws IOException {
        String path = "/repos/" + encode(repo.owner()) + "/" + encode(repo.name()) + "/branches?";
        return pages(path, repo.name()).stream().map(b -> b.getString("name")).toList();
    }

    private List<JSONObject> pages(String path, String what) throws IOException {
        List<JSONObject> all = new ArrayList<>();
        JSONArray page;
        int number = 1;
        do {
            page = new JSONArray(get(path + "&per_page=" + PAGE + "&page=" + number++, what));
            page.forEach(o -> all.add((JSONObject) o));
        } while (page.length() == PAGE);
        return all;
    }

    private String get(String path, String what) throws IOException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(api + path)).timeout(Duration.ofSeconds(30))
                .header("Accept", "application/vnd.github+json");
        if (!token.isEmpty()) {
            request.header("Authorization", "Bearer " + token);
        }
        HttpResponse<String> response;
        try {
            response = CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException(ex);
        }
        return switch (response.statusCode()) {
            case 200 -> response.body();
            case 401 -> throw new IOException(Bundle.ERR_Token());
            case 403, 429 -> throw new IOException(Bundle.ERR_Limit());
            case 404 -> throw new IOException(Bundle.ERR_NotFound(what));
            default -> throw new IOException(Bundle.ERR_Status(Integer.toString(response.statusCode())));
        };
    }

    private static String encode(String part) {
        return URLEncoder.encode(part, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
