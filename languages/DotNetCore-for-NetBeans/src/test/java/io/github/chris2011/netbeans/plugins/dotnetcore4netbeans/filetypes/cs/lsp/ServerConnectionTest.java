package io.github.chris2011.netbeans.plugins.dotnetcore4netbeans.filetypes.cs.lsp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.json.JSONObject;
import org.junit.Test;

public class ServerConnectionTest {

    private static final String FILE = "file:///C:/App/Program.cs";

    private static String frame(String body) {
        return "Content-Length: " + body.getBytes(StandardCharsets.UTF_8).length + "\r\n\r\n" + body;
    }

    private static String item(int severity, String code) {
        return "{'severity':" + severity + ",'code':'" + code + "','message':'m','range':{'start':{'line':1,'character':2},"
                + "'end':{'line':1,'character':5}}}";
    }

    @Test
    public void answersForNetBeansAndKeepsTheErrors() throws IOException {
        String register = "{\"id\":7,\"method\":\"client/registerCapability\",\"params\":{}}";
        String other = "{\"method\":\"telemetry/\u00e4\"}";
        String found = "{\"id\":\"netbeans-workspace-diagnostics\",\"result\":" + ("{'items':[{'uri':'" + FILE + "','kind':'full','items':["
                + item(1, "CS0103") + "," + item(2, "CS8019") + "," + item(4, "IDE0001") + "]},"
                + "{'uri':'file:///C:/App/obj/Debug/A.cs','kind':'full','items':[" + item(2, "CS1") + "]}]}").replace('\'', '"') + "}";
        List<Set<String>> changes = new ArrayList<>();
        List<List<Diagnostic>> kept = new ArrayList<>();
        CSharpDiagnostics.getInstance().addListener(files -> {
            changes.add(files);
            kept.add(CSharpDiagnostics.getInstance().of(FILE));
        });
        ByteArrayOutputStream toServer = new ByteArrayOutputStream();
        ServerConnection connection = new ServerConnection(new ByteArrayInputStream(
                (frame(register) + frame(found) + frame(other)).getBytes(StandardCharsets.UTF_8)), toServer);

        assertEquals(frame(other), new String(connection.input().readAllBytes(), StandardCharsets.UTF_8));
        String answer = toServer.toString(StandardCharsets.UTF_8);
        assertTrue(answer, answer.contains("\"id\":7") && answer.contains("\"result\":null"));
        assertEquals("found, then gone with the server", List.of(Set.of(FILE), Set.of(FILE)), changes);
        assertEquals(List.of("CS0103", "CS8019"), kept.get(0).stream().map(Diagnostic::code).toList());
        assertEquals(List.of(true, false), kept.get(0).stream().map(Diagnostic::task).toList());
        assertEquals(List.of(), kept.get(1));
    }

    @Test
    public void neverTwoOpenQuestionsWithOneId() throws IOException {
        ByteArrayOutputStream toServer = new ByteArrayOutputStream();
        ServerConnection connection = new ServerConnection(new ByteArrayInputStream(
                frame("{\"id\":\"netbeans-diagnostics:a#1\",\"result\":null}").getBytes(StandardCharsets.UTF_8)), toServer);
        connection.ask("netbeans-diagnostics:a", "m", new JSONObject());
        connection.ask("netbeans-diagnostics:a", "m", new JSONObject());
        assertEquals(1, toServer.toString(StandardCharsets.UTF_8).split("Content-Length").length - 1);
        connection.input().readAllBytes(); // the answer
        connection.ask("netbeans-diagnostics:a", "m", new JSONObject());
        assertTrue(toServer.toString(StandardCharsets.UTF_8).contains("netbeans-diagnostics:a#2"));
    }

    private static List<String> unused(String source) {
        return UnusedMembers.find(source).stream().map(m -> source.substring(m[0], m[1])).toList();
    }

    @Test
    public void privateMembersNobodyCalls() {
        assertEquals(List.of("Never", "Lonely"), unused("class A { private static async Task<int> Never(int x) { }\n"
                + "private int Lonely { get; }\n private void Used() { } void B() { Used(); } // Never()\n string s = \"Lonely\"; }"));
        assertEquals("in the hole of a string", List.of(), unused("class A { private int F() => 1; string s = $\"{F()}\"; }"));
        assertEquals("the other part can call it", List.of(), unused("partial class A { private void Click() { } }"));
        assertEquals(List.of("field", "other"), unused("class A { private int field; private int other = 1; private int used; int B() => used; }"));
        assertEquals(List.of(), unused("class A { private A(int x) { } private protected void P() { } }"));
    }
}
