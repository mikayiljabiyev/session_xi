import static org.junit.jupiter.api.Assertions.*;
import java.net.URI;
import java.net.http.*;
import org.junit.jupiter.api.Test;

class WebServerTest {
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
            var logout = HttpRequest.newBuilder(base.resolve("logout"))
                .header("Cookie",token).header("X-Session-XI","1").POST(HttpRequest.BodyPublishers.noBody()).build();
            assertEquals(204,client.send(logout,text).statusCode());
            assertEquals(401,client.send(library,text).statusCode());
        }
    }
}
