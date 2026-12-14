package edu.findback.db;

import edu.findback.model.Claim;
import edu.findback.model.Item;
import edu.findback.model.User;
import edu.findback.model.User.Admin;
import edu.findback.model.User.Student;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * ALL database code: connection, table creation and every SQL query.
 * Every query is a PreparedStatement (the ? marks are filled in safely).
 * The database file is kept in ONE fixed folder, so the data is the same however the app is started.
 */
public class Database {
    public static final Path DATA_DIR = Paths.get(System.getProperty("user.home"), "FindBackData");
    private static final String URL = "jdbc:sqlite:" + DATA_DIR.resolve("findback.db");

    /** Turns one row of a ResultSet into an object. */
    private interface RowMapper<T> { T map(ResultSet rs) throws SQLException; }

    public static Connection connect() throws SQLException {
        Connection con = DriverManager.getConnection(URL);
        try (Statement st = con.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");          // make SQLite enforce foreign keys
        }
        return con;
    }

    /** Creates the folder and the three tables if they do not exist yet. */
    public static void initialize() throws SQLException, IOException {
        Files.createDirectories(DATA_DIR);
        try (Connection con = connect(); Statement st = con.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS users (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, "
                    + "email TEXT NOT NULL UNIQUE, password_hash TEXT NOT NULL, role TEXT NOT NULL)");
            st.execute("CREATE TABLE IF NOT EXISTS items (id INTEGER PRIMARY KEY AUTOINCREMENT, type TEXT NOT NULL, "
                    + "name TEXT NOT NULL, category TEXT NOT NULL, colour TEXT NOT NULL, location TEXT NOT NULL, "
                    + "item_date TEXT NOT NULL, description TEXT, status TEXT NOT NULL DEFAULT 'OPEN', "
                    + "reported_by INTEGER NOT NULL REFERENCES users(id))");
            st.execute("CREATE TABLE IF NOT EXISTS claims (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                    + "item_id INTEGER NOT NULL REFERENCES items(id), claimant_id INTEGER NOT NULL REFERENCES users(id), "
                    + "proof TEXT NOT NULL, status TEXT NOT NULL DEFAULT 'PENDING', "
                    + "created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
        }
    }

    // ---- two helpers: every query below is just SQL + values -----------------------------

    /** Runs INSERT / UPDATE. The values replace the ? marks in order. */
    private static void update(String sql, Object... values) throws SQLException {
        try (Connection con = connect(); PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) ps.setObject(i + 1, values[i]);
            ps.executeUpdate();
        }
    }

    /** Runs SELECT and returns a list of objects built by the mapper. */
    private static <T> List<T> query(String sql, RowMapper<T> mapper, Object... values) throws SQLException {
        List<T> list = new ArrayList<>();
        try (Connection con = connect(); PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < values.length; i++) ps.setObject(i + 1, values[i]);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(mapper.map(rs));
            }
        }
        return list;
    }

    // ---- users ---------------------------------------------------------------------------

    public static void insertUser(String name, String email, String hash, String role) throws SQLException {
        update("INSERT INTO users (name, email, password_hash, role) VALUES (?, ?, ?, ?)", name, email, hash, role);
    }

    /** Returns the user, or null if the email is not registered. */
    public static User findUser(String email) throws SQLException {
        List<User> users = query("SELECT * FROM users WHERE email = ?", rs -> {
            int id = rs.getInt("id");
            String name = rs.getString("name"), hash = rs.getString("password_hash");
            // the role column decides which child class we create
            return rs.getString("role").equals("ADMIN") ? new Admin(id, name, email, hash) : new Student(id, name, email, hash);
        }, email);
        return users.isEmpty() ? null : users.get(0);
    }

    // ---- items ---------------------------------------------------------------------------

    public static void insertItem(Item i) throws SQLException {
        update("INSERT INTO items (type, name, category, colour, location, item_date, description, reported_by) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)", i.getType(), i.getName(), i.getCategory(), i.getColour(),
                i.getLocation(), i.getItemDate(), i.getDescription(), i.getReportedBy());
    }

    public static Item findItem(int id) throws SQLException {
        List<Item> items = query("SELECT * FROM items WHERE id = ?", Database::toItem, id);
        return items.isEmpty() ? null : items.get(0);
    }

    /** All OPEN items of one type ("LOST" or "FOUND"). Used by the matching algorithm. */
    public static List<Item> openItems(String type) throws SQLException {
        return query("SELECT * FROM items WHERE status = 'OPEN' AND type = ? ORDER BY id DESC", Database::toItem, type);
    }

    /** Search OPEN items. LIKE '%text%' finds partial matches; an empty category means "any". */
    public static List<Item> searchItems(String name, String category, String location) throws SQLException {
        return query("SELECT * FROM items WHERE status = 'OPEN' AND name LIKE ? AND location LIKE ? "
                        + "AND (? = '' OR category = ?) ORDER BY id DESC",
                Database::toItem, "%" + name.trim() + "%", "%" + location.trim() + "%", category, category);
    }

    private static Item toItem(ResultSet rs) throws SQLException {
        return new Item(rs.getInt("id"), rs.getString("type"), rs.getString("name"), rs.getString("category"),
                rs.getString("colour"), rs.getString("location"), rs.getString("item_date"),
                rs.getString("description"), rs.getString("status"), rs.getInt("reported_by"));
    }

    // ---- claims --------------------------------------------------------------------------

    // Joins items and users so screens can show names instead of ids
    private static final String CLAIM_SELECT =
            "SELECT c.*, i.name AS item_name, i.description AS item_desc, u.name AS claimant_name "
            + "FROM claims c JOIN items i ON c.item_id = i.id JOIN users u ON c.claimant_id = u.id ";

    public static void insertClaim(int itemId, int claimantId, String proof) throws SQLException {
        update("INSERT INTO claims (item_id, claimant_id, proof) VALUES (?, ?, ?)", itemId, claimantId, proof);
    }

    public static boolean claimExists(int itemId, int claimantId) throws SQLException {
        return !query("SELECT 1 FROM claims WHERE item_id = ? AND claimant_id = ?", rs -> 1, itemId, claimantId).isEmpty();
    }

    public static List<Claim> allClaims() throws SQLException {
        return query(CLAIM_SELECT + "ORDER BY c.id DESC", Database::toClaim);
    }

    public static List<Claim> claimsOf(int claimantId) throws SQLException {
        return query(CLAIM_SELECT + "WHERE c.claimant_id = ? ORDER BY c.id DESC", Database::toClaim, claimantId);
    }

    public static Claim findClaim(int claimId) throws SQLException {
        List<Claim> claims = query(CLAIM_SELECT + "WHERE c.id = ?", Database::toClaim, claimId);
        return claims.isEmpty() ? null : claims.get(0);
    }

    public static void rejectClaim(int claimId) throws SQLException {
        update("UPDATE claims SET status = 'REJECTED' WHERE id = ?", claimId);
    }

    /**
     * Approve = three updates that must succeed TOGETHER, so they run in one transaction:
     * claim -> APPROVED, item -> RETURNED, other pending claims for the item -> REJECTED.
     * If anything fails, rollback() cancels all three.
     */
    public static void approveClaim(int claimId, int itemId) throws SQLException {
        try (Connection con = connect()) {
            con.setAutoCommit(false);
            try (PreparedStatement approve = con.prepareStatement("UPDATE claims SET status = 'APPROVED' WHERE id = ?");
                 PreparedStatement returned = con.prepareStatement("UPDATE items SET status = 'RETURNED' WHERE id = ?");
                 PreparedStatement others = con.prepareStatement(
                         "UPDATE claims SET status = 'REJECTED' WHERE item_id = ? AND id <> ? AND status = 'PENDING'")) {
                approve.setInt(1, claimId);
                approve.executeUpdate();
                returned.setInt(1, itemId);
                returned.executeUpdate();
                others.setInt(1, itemId);
                others.setInt(2, claimId);
                others.executeUpdate();
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
    }

    private static Claim toClaim(ResultSet rs) throws SQLException {
        return new Claim(rs.getInt("id"), rs.getInt("item_id"), rs.getInt("claimant_id"), rs.getString("proof"),
                rs.getString("status"), rs.getString("created_at"), rs.getString("item_name"),
                rs.getString("item_desc"), rs.getString("claimant_name"));
    }
}
