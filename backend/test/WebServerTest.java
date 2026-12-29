import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.*;
import org.junit.jupiter.api.Test;

class WebServerTest {
    @Test void publicOriginMustBeExact() {
        assertTrue(WebServer.validOrigin("https://training.example.org:8443"));
        for (String invalid : new String[]{"http://localhost", "https://example.org/",
                "https://example.org/path", "https://a@example.org", "https://example.org?x"})
            assertFalse(WebServer.validOrigin(invalid));
    }

    @Test void apiLoginAndLogout() throws Exception {
        var store = new CoachStore(":memory:");
        var app = WebServer.create(store).start("127.0.0.1", 0);
        try (store; AutoCloseable stop = app::stop; var client = HttpClient.newHttpClient()) {
            var base = URI.create("http://127.0.0.1:" + app.port() + "/api/");
            var text = HttpResponse.BodyHandlers.ofString();
            var sessions = HttpRequest.newBuilder(base.resolve("sessions"));
            assertEquals(401,client.send(sessions.build(),text).statusCode());
            var registration = HttpRequest.newBuilder(base.resolve("register"))
                .header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"coach\",\"password\":\"local-test-password\"}"));
            assertEquals(403,client.send(registration.build(),text).statusCode());
            var registered = client.send(registration.header("X-Session-XI","1").build(),text);
            assertEquals(200,registered.statusCode());
            assertEquals("no-store",registered.headers().firstValue("Cache-Control").orElseThrow());
            assertEquals("nosniff",registered.headers().firstValue("X-Content-Type-Options").orElseThrow());
            var crossOrigin = HttpRequest.newBuilder(base.resolve("sessions"))
                .header("Origin","https://example.org").build();
            assertEquals(403,client.send(crossOrigin,text).statusCode());
            assertEquals(401,client.send(HttpRequest.newBuilder(base.resolve("vault")).build(),text).statusCode());
            String cookie = registered.headers().firstValue("Set-Cookie").orElseThrow();
            assertTrue(cookie.contains("HttpOnly"));
            String token = cookie.split(";")[0];
            var library = sessions.header("Cookie",token).build();
            assertEquals("[]",client.send(library,text).body());
            for (String route : new String[]{"bin", "drafts", "teams"}) {
                var request = HttpRequest.newBuilder(base.resolve(route));
                assertEquals(401,client.send(request.build(),text).statusCode());
                assertEquals("[]",client.send(request.header("Cookie",token).build(),text).body());
            }
            String id = java.util.UUID.randomUUID().toString();
            String version = java.util.UUID.randomUUID().toString();
            var draft = HttpRequest.newBuilder(base.resolve("drafts/" + id))
                .header("Cookie",token).header("X-Session-XI","1")
                .header("Content-Type","application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(
                    "{\"version\":\"" + version + "\",\"payload\":\"YWJj\"}")).build();
            assertEquals(204,client.send(draft,text).statusCode());
            assertEquals(409,client.send(draft,text).statusCode());
            var drafts = HttpRequest.newBuilder(base.resolve("drafts")).header("Cookie",token).build();
            assertTrue(client.send(drafts,text).body().contains(version));
            var discard = HttpRequest.newBuilder(base.resolve("drafts/" + id + "/" + version))
                .header("Cookie",token).header("X-Session-XI","1").header("Content-Type","application/json")
                .DELETE().build();
            assertEquals(204,client.send(discard,text).statusCode());
            assertEquals("[]",client.send(drafts,text).body());
            var staleTab = HttpRequest.newBuilder(base.resolve("teams"))
                .header("Cookie",token).header("X-XI-Coach","oldcoach").build();
            assertEquals(409,client.send(staleTab,text).statusCode());
            var logout = HttpRequest.newBuilder(base.resolve("logout"))
                .header("Cookie",token).header("X-Session-XI","1").POST(HttpRequest.BodyPublishers.noBody()).build();
            assertEquals(204,client.send(logout,text).statusCode());
            assertEquals(401,client.send(library,text).statusCode());
        }
    }
}
