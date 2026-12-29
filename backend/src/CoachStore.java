import com.google.gson.Gson;
import io.javalin.http.*;
import java.security.*;
import java.sql.*;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

final class CoachStore implements AutoCloseable {
    private final Connection db;
    private final Gson gson = new Gson();
    private final SecureRandom random = new SecureRandom();

    private final AccountSecurity security = new AccountSecurity();

    CoachStore(String path) throws SQLException {
        db = DriverManager.getConnection("jdbc:sqlite:" + path);
        try (Statement s = db.createStatement()) {
            s.execute("PRAGMA foreign_keys=ON");
            s.execute("CREATE TABLE IF NOT EXISTS coaches(name TEXT PRIMARY KEY, salt BLOB, hash BLOB)");
            // The prototype stored bearer credentials. Expire them on upgrade.
            s.execute("PRAGMA secure_delete=ON");
            s.execute("DROP TABLE IF EXISTS logins");
            s.execute("CREATE TABLE IF NOT EXISTS devices(digest TEXT PRIMARY KEY, coach TEXT REFERENCES coaches(name), expires INTEGER, lastSeen INTEGER)");
            s.execute("CREATE TABLE IF NOT EXISTS settings(coach TEXT PRIMARY KEY REFERENCES coaches(name), vault TEXT NOT NULL, recovery TEXT)");
            s.execute("CREATE TABLE IF NOT EXISTS library(id TEXT PRIMARY KEY, owner TEXT REFERENCES coaches(name), data TEXT NOT NULL)");
            s.execute("""
                CREATE TABLE IF NOT EXISTS plans(
                    id TEXT PRIMARY KEY, owner TEXT REFERENCES coaches(name), published INTEGER DEFAULT 0,
                    revision INTEGER NOT NULL, updated INTEGER NOT NULL, document TEXT NOT NULL)
                """);
            s.execute("CREATE INDEX IF NOT EXISTS by_coach ON plans(owner,updated)");
        }
    }

    @Override public void close() throws SQLException { db.close(); }

    private PreparedStatement query(String sql, Object... values) throws SQLException {
        PreparedStatement s = db.prepareStatement(sql);
        for (int i = 0; i < values.length; i++) s.setObject(i + 1, values[i]);
        return s;
    }

    private int execute(String sql, Object... values) throws SQLException {
        try (var s = query(sql, values)) { return s.executeUpdate(); }
    }

    record Credentials(String name, String password) {}

    private byte[] hash(String password, byte[] salt) throws GeneralSecurityException {
        var spec = new PBEKeySpec(password.toCharArray(), salt, 600_000, 256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        finally { spec.clearPassword(); }
    }

    synchronized String authenticate(Credentials input, boolean register) throws Exception {
        if (input == null || input.name == null || !input.name.matches("[a-zA-Z0-9_-]{3,32}")
                || input.password == null || input.password.length() < 12 || input.password.length() > 256)
            throw new BadRequestResponse("Use a 3–32 character username and a 12–256 character password.");
        String name = input.name.toLowerCase(Locale.ROOT);
        if (register) {
            byte[] salt = random.generateSeed(16);
            if (execute("INSERT OR IGNORE INTO coaches VALUES(?,?,?)", name, salt, hash(input.password, salt)) == 0)
                throw new ConflictResponse("That username is taken.");
        } else verify(name, input.password);
        String token = AccountSecurity.secret();
        execute("DELETE FROM devices WHERE expires <= unixepoch() OR lastSeen < unixepoch()-86400");
        execute("INSERT INTO devices VALUES(?,?,unixepoch()+604800,unixepoch())", AccountSecurity.digest(token), name);
        AccountSecurity.audit(register ? "registered" : "signed_in",name);
        return token;
    }

    private void verify(String name, String password) throws Exception {
        security.check(name);
        try (var s = query("SELECT salt,hash FROM coaches WHERE name=?", name); var r = s.executeQuery()) {
            boolean found = r.next();
            byte[] candidate = hash(password, found ? r.getBytes(1) : random.generateSeed(16));
            if (!found || !MessageDigest.isEqual(candidate, r.getBytes(2))) {
                security.failed(name);
                throw new UnauthorizedResponse("Incorrect username or password.");
            }
        }
        security.clear(name);
    }

    synchronized String coach(String token) throws SQLException {
        if (token == null) return null;
        String digest = AccountSecurity.digest(token);
        try (var s = query("SELECT coach,lastSeen FROM devices WHERE digest=? AND expires>unixepoch() AND lastSeen>=unixepoch()-86400", digest);
                var r = s.executeQuery()) {
            if (!r.next()) return null;
            String coach = r.getString(1);
            if (r.getLong(2) < System.currentTimeMillis()/1000 - 60)
                execute("UPDATE devices SET lastSeen=unixepoch() WHERE digest=?",digest);
            return coach;
        }
    }

    synchronized void logout(String token) throws SQLException {
        execute("DELETE FROM devices WHERE digest=?", AccountSecurity.digest(token));
    }

    synchronized int revokeOthers(String coach, String token) throws SQLException {
        int removed = execute("DELETE FROM devices WHERE coach=? AND digest<>?",coach,AccountSecurity.digest(token));
        AccountSecurity.audit("revoked_other_devices",coach);
        return removed;
    }

    synchronized String vault(String coach) throws SQLException {
        execute("INSERT OR IGNORE INTO settings(coach,vault) VALUES(?,?)",coach,AccountSecurity.secret());
        try (var s=query("SELECT vault FROM settings WHERE coach=?",coach); var r=s.executeQuery()) {
            r.next(); return r.getString(1);
        }
    }

    synchronized String recoveryCode(String coach, String password) throws Exception {
        if (password == null || password.length()>256) throw new BadRequestResponse();
        verify(coach,password);
        vault(coach);
        String code = AccountSecurity.secret();
        execute("UPDATE settings SET recovery=? WHERE coach=?",AccountSecurity.digest(code),coach);
        AccountSecurity.audit("recovery_code_issued",coach);
        return code;
    }

    record Reset(String name, String code, String password) {}
    synchronized void reset(Reset input) throws Exception {
        if (input == null || input.name == null || !input.name.matches("[a-zA-Z0-9_-]{3,32}")
            || input.password == null || input.password.length()<12 || input.password.length()>256 || input.code == null)
            throw new BadRequestResponse("Check your username, code and new password.");
        String name = input.name.toLowerCase(Locale.ROOT);
        String key = "recovery-"+name;
        security.check(key);
        db.setAutoCommit(false);
        try {
            if (execute("UPDATE settings SET recovery=NULL WHERE coach=? AND recovery=?",name,AccountSecurity.digest(input.code)) != 1) {
                security.failed(key);
                throw new UnauthorizedResponse("Invalid recovery details.");
            }
            byte[] salt = random.generateSeed(16);
            execute("UPDATE coaches SET salt=?,hash=? WHERE name=?",salt,hash(input.password,salt),name);
            execute("DELETE FROM devices WHERE coach=?",name);
            db.commit();
            security.clear(key);
            security.clear(name);
            AccountSecurity.audit("password_reset",name);
        } catch (Exception e) {
            db.rollback();
            throw e;
        } finally { db.setAutoCommit(true); }
    }

    private void quota(String coach, boolean library) throws SQLException {
        String sql = library ? "SELECT count(*) FROM library WHERE owner=?" : "SELECT count(*) FROM plans WHERE owner=?";
        try (var s=query(sql,coach); var r=s.executeQuery()) {
            r.next();
            if (r.getInt(1)>=500) throw new BadRequestResponse("Limit of 500 items reached. Remove an item first.");
        }
    }

    record Credit(String coach, UUID drillId) {}
    record Document(TrainingPlanData plan, Map<UUID,Credit> credits) {}
    record Session(String id, String owner, boolean published, int revision, long updated, Document document) {}
    record Save(TrainingPlanData plan, int revision, Map<UUID,String> sources) {}
    record Summary(String id, String owner, boolean published, long updated, String title,
                   String objective, int count, long minutes) {}

    private Session read(ResultSet r) throws SQLException {
        return new Session(r.getString("id"), r.getString("owner"), r.getBoolean("published"),
            r.getInt("revision"), r.getLong("updated"), gson.fromJson(r.getString("document"), Document.class));
    }

    synchronized List<Summary> list(String coach, boolean discover) throws SQLException {
        var result = new ArrayList<Summary>();
        try (var s = query("SELECT * FROM plans WHERE " + (discover ? "published=1" : "owner=?")
                + " ORDER BY updated DESC", discover ? new Object[0] : new Object[]{coach});
             var r = s.executeQuery()) {
            while (r.next()) {
                Session item = read(r);
                var p = item.document.plan;
                result.add(new Summary(item.id, item.owner, item.published, item.updated, p.title(),
                    p.objective(), p.drills().size(), p.drills().stream().mapToLong(PlannedDrillData::durationMinutes).sum()));
            }
        }
        return result;
    }

    synchronized Session get(String id, String coach) throws SQLException {
        try (var s = query("SELECT * FROM plans WHERE id=? AND (owner=? OR published=1)", id, coach);
             var r = s.executeQuery()) {
            if (!r.next()) throw new NotFoundResponse("Session unavailable.");
            return read(r);
        }
    }

    private Session owned(String id, String coach, int revision) throws SQLException {
        Session item = get(id, coach);
        if (!item.owner.equals(coach)) throw new ForbiddenResponse("Only the author can change this session.");
        if (item.revision != revision) throw new ConflictResponse("Session changed elsewhere. Reopen it before saving.");
        return item;
    }

    record Bookmark(String id, PlannedDrillData entry, Credit credit) {}

    synchronized Bookmark bookmark(String coach,String session,String drill) throws SQLException {
        quota(coach,true);
        var origin = get(session,coach);
        var entry = origin.document.plan.drills().stream().filter(e -> e.drill().id().toString().equals(drill))
            .findFirst().orElseThrow(() -> new NotFoundResponse("Drill unavailable."));
        UUID id = entry.drill().id();
        var copy = new Bookmark(UUID.randomUUID().toString(),entry,
            origin.document.credits.getOrDefault(id,new Credit(origin.owner,id)));
        execute("INSERT INTO library VALUES(?,?,?)",copy.id,coach,gson.toJson(copy));
        return copy;
    }

    synchronized List<Bookmark> library(String coach) throws SQLException {
        var result = new ArrayList<Bookmark>();
        try (var s=query("SELECT data FROM library WHERE owner=? ORDER BY rowid DESC",coach); var r=s.executeQuery()) {
            while (r.next()) result.add(gson.fromJson(r.getString(1),Bookmark.class));
        }
        return result;
    }

    synchronized void forget(String coach,String id) throws SQLException {
        if (execute("DELETE FROM library WHERE owner=? AND id=?",coach,id)==0)
            throw new NotFoundResponse("Drill unavailable.");
    }

    // Credits are derived from visible stored drills, never supplied as author names by clients.
    private Credit credit(DrillData drill, Save input, Session previous, String coach) throws SQLException {
        if (previous != null && previous.document.credits.containsKey(drill.id()))
            return previous.document.credits.get(drill.id());
        String source = input.sources == null ? null : input.sources.get(drill.id());
        if (source == null && drill.sourceDrillId() == null) return null;
        if (source == null || drill.sourceDrillId() == null) throw new BadRequestResponse("Missing drill source.");
        if (source.startsWith("library:")) {
            try (var s=query("SELECT data FROM library WHERE owner=? AND id=?",coach,source.substring(8)); var r=s.executeQuery()) {
                if (r.next()) {
                    Bookmark item = gson.fromJson(r.getString(1),Bookmark.class);
                    if (item.entry.drill().id().equals(drill.sourceDrillId())) return item.credit;
                }
                throw new NotFoundResponse("Saved drill unavailable.");
            }
        }
        Session origin = get(source, coach);
        UUID id = drill.sourceDrillId();
        if (origin.document.plan.drills().stream().noneMatch(d -> d.drill().id().equals(id)))
            throw new BadRequestResponse("Source drill unavailable.");
        return origin.document.credits.getOrDefault(id, new Credit(origin.owner, id));
    }

    synchronized Session save(String id, String coach, Save input) throws SQLException {
        if (input == null) throw new BadRequestResponse();
        Session previous = id == null ? null : owned(id, coach, input.revision);
        TrainingPlanData p = input.plan;
        PlanValidation.check(p);
        if (previous != null && previous.published && p.drills().isEmpty())
            throw new BadRequestResponse("Unpublish before removing the last drill.");
        Map<UUID,Credit> credits = new HashMap<>();
        var entries = new ArrayList<PlannedDrillData>();
        for (var entry : p.drills()) {
            var d = entry.drill();
            Credit origin = credit(d, input, previous, coach);
            if (origin != null) credits.put(d.id(), origin);
            var normalized = new DrillData(d.id(), origin == null ? null : origin.drillId, d.name(),
                d.instructions(), d.focusTags(), d.suitablePhases(), d.minOutfieldPlayers(), d.maxOutfieldPlayers(),
                d.minGoalkeepers(), d.requiredMiniGoals(), d.defaultDurationMinutes(), d.maxGoalkeepers(),
                d.hasPlayerRequirements(), d.diagram());
            entries.add(new PlannedDrillData(entry.phase(), normalized, entry.durationMinutes()));
        }
        var plan = new TrainingPlanData(p.requirements(), entries, p.title().trim(), p.objective());
        String data = gson.toJson(new Document(plan, credits));
        long now = System.currentTimeMillis();
        if (data.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>900000)
            throw new BadRequestResponse("Session exceeds the 900 KB storage limit.");
        if (previous == null) {
            quota(coach,false);
            id = UUID.randomUUID().toString();
            execute("INSERT INTO plans(id,owner,revision,updated,document) VALUES(?,?,1,?,?)", id, coach, now, data);
        } else {
            execute("UPDATE plans SET document=?, updated=?, revision=revision+1 WHERE id=?", data, now, id);
        }
        return get(id, coach);
    }

    synchronized Session publish(String id, String coach, int revision, boolean visible) throws SQLException {
        Session item = owned(id, coach, revision);
        if (visible && item.document.plan.drills().isEmpty())
            throw new BadRequestResponse("Add a drill before publishing.");
        execute("UPDATE plans SET published=?, revision=revision+1, updated=? WHERE id=?", visible, System.currentTimeMillis(), id);
        AccountSecurity.audit(visible ? "published" : "unpublished",coach);
        return get(id, coach);
    }

    synchronized void delete(String id, String coach) throws SQLException {
        if (execute("DELETE FROM plans WHERE id=? AND owner=?", id, coach) == 0)
            throw new NotFoundResponse("Session unavailable.");
        AccountSecurity.audit("deleted_session",coach);
    }
}
