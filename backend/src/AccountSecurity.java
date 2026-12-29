import io.javalin.http.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.logging.Logger;

/** Opaque credentials never double as identifiers in persistent storage. */
final class AccountSecurity {
    private static final Logger log = Logger.getLogger("sessionxi.security");
    private static final SecureRandom random = new SecureRandom();
    private final Map<String, Attempts> failures = new LinkedHashMap<>();
    private record Attempts(int count, long until) {}

    static String secret() {
        return HexFormat.of().formatHex(random.generateSeed(32));
    }

    static String digest(String secret) {
        if (secret == null) return null;
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(secret.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    static void audit(String event, String coach) {
        log.info(() -> event + " coach=" + coach);
    }

    // Called under the store lock. Bound the number of remembered unknown usernames.
    void check(String key) {
        long now = System.currentTimeMillis();
        failures.entrySet().removeIf(e -> e.getValue().until <= now);
        var attempts = failures.get(key);
        if (attempts != null && attempts.count >= 8)
            throw new TooManyRequestsResponse("Too many attempts. Try again in 15 minutes.");
    }

    void failed(String key) {
        if (failures.size() >= 4096) failures.remove(failures.keySet().iterator().next());
        failures.compute(key, (k, a) -> a == null ? new Attempts(1,System.currentTimeMillis()+900000)
            : new Attempts(a.count+1,a.until));
        audit("authentication_failed", key);
    }

    void clear(String key) { failures.remove(key); }
}
