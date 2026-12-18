package com.kharchik;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;

/**
 * SQLite storage at ~/.kharchik/kharchik.db. Every entry and budget belongs to
 * a
 * profile.
 */
public class Database {
    private static final String TXN_SQL = "CREATE TABLE IF NOT EXISTS txn(" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, profile_id INTEGER NOT NULL DEFAULT 1, " +
            "date TEXT NOT NULL, type TEXT NOT NULL, category TEXT NOT NULL, amount REAL NOT NULL, " +
            "note TEXT, member TEXT NOT NULL DEFAULT '')";
    private static final String BUDGET_SQL = "CREATE TABLE IF NOT EXISTS budget(" +
            "profile_id INTEGER NOT NULL, category TEXT NOT NULL, amount REAL NOT NULL, " +
            "PRIMARY KEY(profile_id, category))";
    private static final String MEMBER_SQL = "CREATE TABLE IF NOT EXISTS family_member(" +
            "id INTEGER PRIMARY KEY AUTOINCREMENT, profile_id INTEGER NOT NULL, " +
            "name TEXT NOT NULL COLLATE NOCASE, UNIQUE(profile_id, name))";

    private final Connection c;
    private long profileId = 1;

    public Database() throws Exception {
        Path dir = Path.of(System.getProperty("user.home"), ".kharchik");
        Files.createDirectories(dir);
        Path oldDb = Path.of(System.getProperty("user.home"), ".spendly", "spendly.db");
        Path newDb = dir.resolve("kharchik.db");
        if (Files.exists(oldDb) && !Files.exists(newDb)) {
            try {
                Files.copy(oldDb, newDb);
            } catch (Exception ignored) {
            }
        }
        Path liveDb = dir.resolve("kharchik.db");
        if (Files.exists(liveDb)) {
            try {
                Path backups = Files.createDirectories(dir.resolve("backups"));
                Path today = backups.resolve("kharchik-" + java.time.LocalDate.now() + ".db");
                if (!Files.exists(today))
                    Files.copy(liveDb, today);
                try (var files = Files.list(backups)) {
                    files.filter(f -> f.getFileName().toString().matches("kharchik-\\d{4}-\\d{2}-\\d{2}\\.db"))
                            .sorted(Comparator.reverseOrder())
                            .skip(7)
                            .forEach(f -> {
                                try {
                                    Files.delete(f);
                                } catch (Exception ignored) {
                                }
                            });
                }
            } catch (Exception ignored) {
            }
        }
        c = DriverManager.getConnection("jdbc:sqlite:" + liveDb);
        try (Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS profile(" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE COLLATE NOCASE)");
            s.execute("INSERT INTO profile(name) SELECT 'Me' WHERE NOT EXISTS (SELECT 1 FROM profile)");
            s.execute(TXN_SQL);
            s.execute(BUDGET_SQL);
            s.execute(MEMBER_SQL);

            if (!hasColumn("profile", "simple")) {
                s.execute("ALTER TABLE profile ADD COLUMN simple INTEGER NOT NULL DEFAULT 0");
            }
            if (!hasColumn("profile", "is_family")) {
                s.execute("ALTER TABLE profile ADD COLUMN is_family INTEGER NOT NULL DEFAULT 0");
                s.execute("UPDATE profile SET is_family = 1, simple = 0 WHERE simple = 3");
            }
            if (!hasColumn("txn", "member")) {
                s.execute("ALTER TABLE txn ADD COLUMN member TEXT NOT NULL DEFAULT ''");
            }
            // Upgrade data saved by the single-person version: it all goes to the first
            // profile.
            if (!hasColumn("txn", "profile_id")) {
                s.execute("ALTER TABLE txn ADD COLUMN profile_id INTEGER NOT NULL DEFAULT 1");
            }
            if (!hasColumn("budget", "profile_id")) {
                s.execute("ALTER TABLE budget RENAME TO budget_old");
                s.execute(BUDGET_SQL);
                s.execute("INSERT INTO budget(profile_id, category, amount) " +
                        "SELECT 1, category, amount FROM budget_old");
                s.execute("DROP TABLE budget_old");
            }
        }
        profileId = profiles().get(0).id();
    }

    private boolean hasColumn(String table, String col) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (r.next())
                if (col.equalsIgnoreCase(r.getString("name")))
                    return true;
        }
        return false;
    }

    // ---------------------------------------------------------------- profiles

    public List<Profile> profiles() {
        List<Profile> out = new ArrayList<>();
        try (Statement s = c.createStatement();
                ResultSet r = s.executeQuery("SELECT id, name, simple, is_family FROM profile ORDER BY id")) {
            while (r.next())
                out.add(new Profile(r.getLong(1), r.getString(2), r.getInt(3), r.getInt(4) == 1));
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return out;
    }

    public int profileMode() {
        return profiles().stream()
                .filter(p -> p.id() == profileId)
                .mapToInt(Profile::mode)
                .findFirst().orElse(Profile.STANDARD);
    }

    public boolean isSimple() {
        return profileMode() == Profile.SIMPLE;
    }

    public boolean isDailySheet() {
        return profileMode() == Profile.DAILY_SHEET;
    }

    public boolean isFamily() {
        return profiles().stream()
                .filter(p -> p.id() == profileId)
                .map(Profile::family)
                .findFirst().orElse(false);
    }

    public List<String> members(long pid) {
        List<String> out = new ArrayList<>();
        try (PreparedStatement p = c.prepareStatement(
                "SELECT name FROM family_member WHERE profile_id=? ORDER BY name COLLATE NOCASE")) {
            p.setLong(1, pid);
            try (ResultSet r = p.executeQuery()) {
                while (r.next())
                    out.add(r.getString(1));
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return out;
    }

    public List<String> members() {
        return members(profileId);
    }

    public void addMember(long pid, String name) {
        run("INSERT INTO family_member(profile_id, name) VALUES(?,?)", pid, name);
    }

    public void removeMember(long pid, String name) {
        run("DELETE FROM family_member WHERE profile_id=? AND name=?", pid, name);
    }

    public void mergeIntoFamily(long sourceProfileId, long targetFamilyId, String memberName, boolean deleteSource) {
        try {
            c.setAutoCommit(false);
            try (PreparedStatement p = c.prepareStatement(
                    "INSERT OR IGNORE INTO family_member(profile_id, name) VALUES(?,?)")) {
                p.setLong(1, targetFamilyId);
                p.setString(2, memberName);
                p.executeUpdate();
            }
            try (PreparedStatement p = c.prepareStatement(
                    "INSERT INTO txn(profile_id, date, type, category, amount, note, member) " +
                            "SELECT ?, date, type, category, amount, note, ? FROM txn WHERE profile_id=?")) {
                p.setLong(1, targetFamilyId);
                p.setString(2, memberName);
                p.setLong(3, sourceProfileId);
                p.executeUpdate();
            }
            if (deleteSource) {
                for (String sql : List.of(
                        "DELETE FROM txn WHERE profile_id=?",
                        "DELETE FROM budget WHERE profile_id=?",
                        "DELETE FROM family_member WHERE profile_id=?",
                        "DELETE FROM profile WHERE id=?")) {
                    try (PreparedStatement p = c.prepareStatement(sql)) {
                        p.setLong(1, sourceProfileId);
                        p.executeUpdate();
                    }
                }
                if (sourceProfileId == profileId) {
                    profileId = targetFamilyId;
                }
            }
            c.commit();
        } catch (SQLException e) {
            try {
                c.rollback();
            } catch (SQLException ignored) {
            }
            throw new RuntimeException(e);
        } finally {
            try {
                c.setAutoCommit(true);
            } catch (SQLException ignored) {
            }
        }
    }

    public void setMode(long id, int mode) {
        run("UPDATE profile SET simple=? WHERE id=?", mode, id);
    }

    public long profileId() {
        return profileId;
    }

    /**
     * Switches the active profile; falls back to the first one if the id no longer
     * exists.
     */
    public void setProfile(long id) {
        List<Profile> all = profiles();
        profileId = all.stream().anyMatch(p -> p.id() == id) ? id : all.get(0).id();
    }

    public void addProfile(String name, int mode, boolean family) {
        run("INSERT INTO profile(name, simple, is_family) VALUES(?,?,?)", name, mode, family ? 1 : 0);
    }

    public void setFamily(long id, boolean family) {
        run("UPDATE profile SET is_family=? WHERE id=?", family ? 1 : 0, id);
    }

    public void renameProfile(long id, String name) {
        run("UPDATE profile SET name=? WHERE id=?", name, id);
    }

    public void deleteProfile(long id) {
        run("DELETE FROM txn WHERE profile_id=?", id);
        run("DELETE FROM budget WHERE profile_id=?", id);
        run("DELETE FROM family_member WHERE profile_id=?", id);
        run("DELETE FROM profile WHERE id=?", id);
        if (id == profileId)
            profileId = profiles().get(0).id();
    }

    // ------------------------------------------------------------ transactions

    public List<Txn> all() {
        List<Txn> out = new ArrayList<>();
        String sql = "SELECT id,date,type,category,amount,note,member FROM txn WHERE profile_id=? ORDER BY date DESC, id DESC";
        try (PreparedStatement p = c.prepareStatement(sql)) {
            p.setLong(1, profileId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    String note = r.getString(6);
                    String member = r.getString(7);
                    out.add(new Txn(r.getLong(1), LocalDate.parse(r.getString(2)), r.getString(3),
                            r.getString(4), r.getDouble(5), note == null ? "" : note,
                            member == null ? "" : member));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return out;
    }

    public void add(Txn t) {
        run("INSERT INTO txn(profile_id,date,type,category,amount,note,member) VALUES(?,?,?,?,?,?,?)",
                profileId, t.date().toString(), t.type(), t.category(), t.amount(), t.note(),
                t.member() == null ? "" : t.member());
    }

    public void update(Txn t) {
        run("UPDATE txn SET date=?, type=?, category=?, amount=?, note=?, member=? WHERE id=? AND profile_id=?",
                t.date().toString(), t.type(), t.category(), t.amount(), t.note(),
                t.member() == null ? "" : t.member(), t.id(), profileId);
    }

    /** Puts back a deleted entry with its original id (used by Undo). */
    public void restore(Txn t, long pid) {
        run("INSERT OR IGNORE INTO txn(id,profile_id,date,type,category,amount,note,member) VALUES(?,?,?,?,?,?,?,?)",
                t.id(), pid, t.date().toString(), t.type(), t.category(), t.amount(), t.note(),
                t.member() == null ? "" : t.member());
    }

    public void delete(long id) {
        run("DELETE FROM txn WHERE id=? AND profile_id=?", id, profileId);
    }

    // ----------------------------------------------------------------- budgets

    public Map<String, Double> budgets() {
        Map<String, Double> m = new HashMap<>();
        try (PreparedStatement p = c.prepareStatement("SELECT category, amount FROM budget WHERE profile_id=?")) {
            p.setLong(1, profileId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next())
                    m.put(r.getString(1), r.getDouble(2));
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return m;
    }

    public void setBudget(String category, double amount) {
        if (amount <= 0) {
            run("DELETE FROM budget WHERE profile_id=? AND category=?", profileId, category);
        } else {
            run("INSERT INTO budget(profile_id, category, amount) VALUES(?,?,?) " +
                    "ON CONFLICT(profile_id, category) DO UPDATE SET amount=excluded.amount",
                    profileId, category, amount);
        }
    }

    public void close() {
        try {
            c.close();
        } catch (SQLException ignored) {
        }
    }

    private void run(String sql, Object... args) {
        try (PreparedStatement p = c.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++)
                p.setObject(i + 1, args[i]);
            p.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
    }
}