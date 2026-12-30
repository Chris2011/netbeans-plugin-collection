package io.github.chris2011.netbeans.plugins.githubrepositoryviewer;

import com.sun.net.httpserver.HttpServer;
import io.github.chris2011.netbeans.plugins.githubrepositoryviewer.GitHub.Repository;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class GitHubTest {

    private final List<String> requests = new ArrayList<>();
    private HttpServer server;
    private String api;

    @Before
    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            String path = exchange.getRequestURI().toString();
            requests.add(path + " " + exchange.getRequestHeaders().getFirst("Authorization"));
            String answer = path.equals("/user") ? "{\"login\":\"Me\"}"
                    : path.contains("/branches") ? "[{\"name\":\"main\"},{\"name\":\"feature/x\"}]"
                    : path.endsWith("&page=1") ? repositories(100) : repositories(1);
            byte[] body = answer.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(path.contains("nobody") ? 404 : 200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        api = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @After
    public void stop() {
        server.stop(0);
    }

    private static String repositories(int count) {
        return IntStream.range(0, count).mapToObj(i -> "{\"name\":\"r" + i + "\",\"private\":" + (i == 0)
                + ",\"owner\":{\"login\":\"me\"},\"html_url\":\"https://x/r\",\"clone_url\":\"https://x/r.git\"}")
                .collect(Collectors.joining(",", "[", "]"));
    }

    @Test
    public void readsAllPagesOfAUserWithoutAToken() throws IOException {
        List<Repository> repositories = new GitHub(api, "").repositories("some one");

        assertEquals(101, repositories.size());
        assertTrue(repositories.get(0).isPrivate());
        assertEquals("/users/some%20one/repos?sort=full_name&per_page=100&page=1 null", requests.get(0));
        assertEquals(2, requests.size());
    }

    @Test
    public void asksForPrivateRepositoriesOnlyForTheUserOfTheToken() throws IOException {
        new GitHub(api, "secret").repositories("me");
        new GitHub(api, "secret").repositories("other");

        assertTrue(requests.toString(), requests.get(1).startsWith("/user/repos?affiliation=owner"));
        assertTrue(requests.toString(), requests.get(1).endsWith("Bearer secret"));
        assertTrue(requests.toString(), requests.get(4).startsWith("/users/other/repos"));
    }

    @Test
    public void readsBranches() throws IOException {
        assertEquals(List.of("main", "feature/x"),
                new GitHub(api, "").branches(new Repository("me", "r1", false, "", "")));
    }

    @Test
    public void saysThatAUserIsUnknown() {
        IOException ex = assertThrows(IOException.class, () -> new GitHub(api, "").repositories("nobody"));
        assertTrue(ex.getMessage(), ex.getMessage().contains("nobody"));
    }

    @Test
    public void splitsNames() {
        assertEquals(List.of("a", "b", "c"), Users.names(" a, b,,c a "));
    }
}
