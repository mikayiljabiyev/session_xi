import com.google.gson.*;
import io.javalin.Javalin;
import io.javalin.http.*;
import java.sql.SQLException;
import java.net.URI;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import io.javalin.plugin.bundled.RateLimitPlugin;
import java.util.concurrent.TimeUnit;

public class WebServer {
    private static final Gson JSON = new Gson();
    private static final String COOKIE = "xi_login";
    private static final String ORIGIN = System.getenv("XI_ORIGIN");
    record Restore(int version,int revision) {}
    record Visibility(int revision, boolean published) {}

    static boolean validOrigin(String value) {
        URI uri = URI.create(value);
        return "https".equals(uri.getScheme()) && uri.getHost() != null
            && uri.getRawUserInfo() == null && uri.getPort() != 0 && uri.getPort() <= 65535
            && value.equals("https://" + uri.getHost() + (uri.getPort() < 0 ? "" : ":" + uri.getPort()));
    }

    public static void main(String[] args) throws Exception {
        String host = System.getenv().getOrDefault("XI_HOST", "127.0.0.1");
        if (ORIGIN == null && !java.net.InetAddress.getByName(host).isLoopbackAddress())
            throw new IllegalStateException("Set XI_ORIGIN to the HTTPS public origin behind your TLS proxy.");
        if (ORIGIN != null && !validOrigin(ORIGIN))
            throw new IllegalStateException("XI_ORIGIN must be an HTTPS origin without a path or trailing slash.");
        Path file = Path.of(System.getenv().getOrDefault("XI_DB", "sessions.sqlite"));
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            var permissions = PosixFilePermissions.fromString("rw-------");
            if (!Files.exists(file)) Files.createFile(file, PosixFilePermissions.asFileAttribute(permissions));
            Files.setPosixFilePermissions(file,permissions);
        }
        var store = new CoachStore(file.toString());
        create(store).start(host, Integer.parseInt(System.getenv().getOrDefault("PORT", "7070")));
    }

    private static String user(Context ctx) {
        String coach = ctx.attribute("coach");
        if (coach == null) throw new UnauthorizedResponse("Please sign in.");
        return coach;
    }

    private static void send(Context ctx, Object value) {
        ctx.contentType("application/json").result(JSON.toJson(value));
    }

    private static void cookie(Context ctx, String token, int seconds) {
        String secure = ORIGIN != null || ctx.scheme().equals("https") || "true".equals(System.getenv("XI_SECURE")) ? "; Secure" : "";
        ctx.header("Set-Cookie", COOKIE + "=" + token + "; Path=/api; HttpOnly; SameSite=Lax; Max-Age=" + seconds + secure);
    }

    static Javalin create(CoachStore store) {
        return Javalin.create(config -> {
            config.http.maxRequestSize = 1500000;
            config.registerPlugin(new RateLimitPlugin());
            var routes = config.routes;
            routes.before(ctx -> {
                ctx.header("X-Content-Type-Options","nosniff");
                ctx.header("Content-Security-Policy","default-src 'none'; frame-ancestors 'none'");
                ctx.header("Referrer-Policy","no-referrer");
                ctx.header("Cache-Control", "no-store");
                String origin = ctx.header("Origin");
                if (ORIGIN != null) {
                    if (!ctx.scheme().equals("https") && !"https".equals(ctx.header("X-Forwarded-Proto")))
                        throw new ForbiddenResponse("HTTPS required.");
                    ctx.header("Strict-Transport-Security","max-age=31536000");
                    if (origin != null && !ORIGIN.equals(origin)) throw new ForbiddenResponse();
                } else if (origin != null && !origin.matches("https?://(localhost|127[.]0[.]0[.]1|\\[::1\\])(:[0-9]+)?")) {
                    throw new ForbiddenResponse();
                }
                if (ctx.method() != HandlerType.GET && !"1".equals(ctx.header("X-Session-XI")))
                    throw new ForbiddenResponse("Missing application header.");
                String coach = store.coach(ctx.cookie(COOKIE));
                String expected = ctx.header("X-XI-Coach");
                if (expected != null && !expected.equals(coach))
                    throw new ConflictResponse("Account changed or expired. Reload and sign in again.");
                ctx.attribute("coach", coach);
            });
            routes.exception(JsonParseException.class, (e, ctx) -> ctx.status(400).result("Invalid request data."));
            routes.exception(SQLException.class, (e, ctx) -> {
                e.printStackTrace();
                ctx.status(500).result("Could not access saved sessions.");
            });
            routes.get("/api/health", ctx -> ctx.result("Session XI backend is running."));
            routes.get("/api/me", ctx -> send(ctx, ctx.attribute("coach")));
            for (String action : new String[]{"register", "login"}) {
                routes.post("/api/" + action, ctx -> {
                    ctx.with(RateLimitPlugin.class).requestPerTimeUnit(15, TimeUnit.MINUTES);
                    var input = JSON.fromJson(ctx.body(), CoachStore.Credentials.class);
                    String token = store.authenticate(input, action.equals("register"));
                    store.logout(ctx.cookie(COOKIE));
                    cookie(ctx, token, 604800);
                    send(ctx, store.coach(token));
                });
            }
            routes.get("/api/vault",ctx -> send(ctx,store.vault(user(ctx))));
            routes.post("/api/revoke",ctx -> send(ctx,store.revokeOthers(user(ctx),ctx.cookie(COOKIE))));
            routes.post("/api/recovery",ctx -> {
                ctx.with(RateLimitPlugin.class).requestPerTimeUnit(10, TimeUnit.MINUTES);
                String coach = user(ctx);
                var input = JSON.fromJson(ctx.body(),CoachStore.Credentials.class);
                if (input == null) throw new BadRequestResponse();
                send(ctx,store.recoveryCode(coach,input.password()));
            });
            routes.post("/api/reset",ctx -> {
                ctx.with(RateLimitPlugin.class).requestPerTimeUnit(10, TimeUnit.MINUTES);
                store.reset(JSON.fromJson(ctx.body(),CoachStore.Reset.class));
                ctx.status(204);
            });
            routes.post("/api/logout", ctx -> {
                store.logout(ctx.cookie(COOKIE));
                cookie(ctx, "", 0);
                ctx.status(204);
            });
            routes.get("/api/library", ctx -> send(ctx,store.library(user(ctx))));
            routes.post("/api/library/{session}/{drill}", ctx -> send(ctx,store.bookmark(user(ctx),
                ctx.pathParam("session"),ctx.pathParam("drill"))));
            routes.delete("/api/library/{id}",ctx -> {
                store.forget(user(ctx),ctx.pathParam("id"));
                ctx.status(204);
            });
            routes.get("/api/drafts",ctx->send(ctx,store.drafts(user(ctx))));
            routes.put("/api/drafts/{id}",ctx->{
                store.writeDraft(user(ctx),ctx.pathParam("id"),JSON.fromJson(ctx.body(),CoachStore.WriteDraft.class));
                ctx.status(204);
            });
            routes.delete("/api/drafts/{id}/{version}",ctx->{
                store.discard(user(ctx),ctx.pathParam("id"),ctx.pathParam("version"));
                ctx.status(204);
            });
            routes.get("/api/bin",ctx->send(ctx,store.bin(user(ctx))));
            routes.post("/api/bin/{id}",ctx->send(ctx,store.recover(ctx.pathParam("id"),user(ctx))));
            routes.delete("/api/bin/{id}",ctx->{
                store.purge(ctx.pathParam("id"),user(ctx));
                ctx.status(204);
            });
            routes.get("/api/sessions/{id}/history",ctx->send(ctx,store.history(ctx.pathParam("id"),user(ctx))));
            routes.post("/api/sessions/{id}/history",ctx->{
                String coach=user(ctx);
                Restore data=JSON.fromJson(ctx.body(),Restore.class);
                if(data==null)throw new BadRequestResponse();
                send(ctx,store.restoreVersion(ctx.pathParam("id"),coach,data.version(),data.revision()));
            });
            routes.get("/api/teams",ctx->send(ctx,store.teams(user(ctx))));
            routes.post("/api/teams",ctx->send(ctx,store.saveTeam(user(ctx),JSON.fromJson(ctx.body(),CoachStore.Team.class))));
            routes.delete("/api/teams/{id}",ctx->{
                store.deleteTeam(user(ctx),ctx.pathParam("id"));
                ctx.status(204);
            });
            routes.get("/api/discover", ctx -> send(ctx, store.list(null, true)));
            routes.get("/api/sessions", ctx -> send(ctx, store.list(user(ctx), false)));
            routes.get("/api/sessions/{id}", ctx -> send(ctx, store.get(ctx.pathParam("id"), ctx.attribute("coach"))));
            routes.post("/api/sessions", ctx -> send(ctx, store.save(null, user(ctx),
                JSON.fromJson(ctx.body(), CoachStore.Save.class))));
            routes.put("/api/sessions/{id}", ctx -> send(ctx, store.save(ctx.pathParam("id"), user(ctx),
                JSON.fromJson(ctx.body(), CoachStore.Save.class))));
            routes.put("/api/sessions/{id}/visibility", ctx -> {
                var v = JSON.fromJson(ctx.body(), Visibility.class);
                if (v == null) throw new BadRequestResponse();
                send(ctx, store.publish(ctx.pathParam("id"), user(ctx), v.revision(), v.published()));
            });
            routes.delete("/api/sessions/{id}", ctx -> {
                store.delete(ctx.pathParam("id"), user(ctx));
                ctx.status(204);
            });
        });
    }
}
