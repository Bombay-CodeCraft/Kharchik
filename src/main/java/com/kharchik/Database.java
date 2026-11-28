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
            "date TEXT NOT NULL, type TEXT NOT NULL, category TEXT NOT NULL, amount REAL NOT NULL, note TEXT)";
    private static final String BUDGET_SQL = "CREATE TABLE IF NOT EXISTS budget(" +
            "profile_id INTEGER NOT NULL, category TEXT NOT NULL, amount REAL NOT NULL, " +
            "PRIMARY KEY(profile_id, category))";

    private final Connection c;
    private long profileId = 1;

    public Database() throws Exception {
        Path dir = Path.of(System.getProperty("user.home"), ".kharchik");
        Files.createDirectories(dir);
        c = DriverManager.getConnection("jdbc:sqlite:" + dir.resolve("kharchik.db"));
        try (Statement s = c.createStatement()) {
            s.execute("CREATE TABLE IF NOT EXISTS profile(" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL UNIQUE COLLATE NOCASE)");
            s.execute("INSERT INTO profile(name) SELECT 'Me' WHERE NOT EXISTS (SELECT 1 FROM profile)");
            s.execute(TXN_SQL);
            s.execute(BUDGET_SQL);

            if (!hasColumn("profile", "simple")) {
                s.execute("ALTER TABLE profile ADD COLUMN simple INTEGER NOT NULL DEFAULT 0");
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
                ResultSet r = s.executeQuery("SELECT id, name, simple FROM profile ORDER BY id")) {
            while (r.next())
                out.add(new Profile(r.getLong(1), r.getString(2), r.getInt(3)));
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

    public void addProfile(String name, int mode) {
        run("INSERT INTO profile(name, simple) VALUES(?,?)", name, mode);
    }

    public void renameProfile(long id, String name) {
        run("UPDATE profile SET name=? WHERE id=?", name, id);
    }

    public void deleteProfile(long id) {
        run("DELETE FROM txn WHERE profile_id=?", id);
        run("DELETE FROM budget WHERE profile_id=?", id);
        run("DELETE FROM profile WHERE id=?", id);
        if (id == profileId)
            profileId = profiles().get(0).id();
    }

    // ------------------------------------------------------------ transactions

    public List<Txn> all() {
        List<Txn> out = new ArrayList<>();
        String sql = "SELECT id,date,type,category,amount,note FROM txn WHERE profile_id=? ORDER BY date DESC, id DESC";
        try (PreparedStatement p = c.prepareStatement(sql)) {
            p.setLong(1, profileId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    String note = r.getString(6);
                    out.add(new Txn(r.getLong(1), LocalDate.parse(r.getString(2)), r.getString(3),
                            r.getString(4), r.getDouble(5), note == null ? "" : note));
                }
            }
        } catch (SQLException e) {
            throw new RuntimeException(e);
        }
        return out;
    }

    public void add(Txn t) {
        run("INSERT INTO txn(profile_id,date,type,category,amount,note) VALUES(?,?,?,?,?,?)",
                profileId, t.date().toString(), t.type(), t.category(), t.amount(), t.note());
    }

    public void update(Txn t) {
        run("UPDATE txn SET date=?, type=?, category=?, amount=?, note=? WHERE id=? AND profile_id=?",
                t.date().toString(), t.type(), t.category(), t.amount(), t.note(), t.id(), profileId);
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