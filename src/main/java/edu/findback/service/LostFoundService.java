package edu.findback.service;

import edu.findback.db.Database;
import edu.findback.exception.FindBackException;
import edu.findback.exception.FindBackException.DuplicateEmailException;
import edu.findback.exception.FindBackException.InvalidClaimException;
import edu.findback.exception.FindBackException.InvalidLoginException;
import edu.findback.model.Claim;
import edu.findback.model.Item;
import edu.findback.model.User;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.function.Consumer;

/**
 * All the rules of the application, in five sections:
 * 1. Activity log (file handling)   2. Accounts   3. Items   4. Matching (thread)   5. Claims
 */
public class LostFoundService {
    public static final String[] CATEGORIES = {
            "Electronics", "Books & Stationery", "Clothing", "Accessories", "ID Cards & Documents", "Bags", "Keys", "Other"};
    private static final String ADMIN_EMAIL = "admin@findback.com";
    private static final String ADMIN_PASSWORD = "admin123";
    private static final int MIN_SCORE = 50;           // a lost report is a "possible match" from this score up

    // ================================ 1. ACTIVITY LOG ================================

    /** "synchronized": the UI thread and the matching thread must never write at the same moment. */
    public static synchronized void log(String message) {
        try (PrintWriter out = new PrintWriter(new FileWriter(Database.DATA_DIR.resolve("findback_activity.log").toString(), true))) {
            out.println("[" + LocalDateTime.now().withNano(0) + "] " + message);       // true = append to the file
        } catch (IOException e) {
            System.err.println("Could not write log: " + e.getMessage());
        }
    }

    /** Overloaded version: who did what. */
    public static void log(String userEmail, String action) {
        log(userEmail + " - " + action);
    }

    // ================================ 2. ACCOUNTS ================================

    public void createDefaultAdmin() throws SQLException {
        if (Database.findUser(ADMIN_EMAIL) == null) {
            Database.insertUser("Administrator", ADMIN_EMAIL, hash(ADMIN_PASSWORD), "ADMIN");
        }
    }

    public void register(String name, String email, String password) throws FindBackException, SQLException {
        name = name.trim();
        email = email.trim().toLowerCase();
        if (name.isEmpty()) throw new IllegalArgumentException("Please enter your name.");
        if (!email.matches("^[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+$")) throw new IllegalArgumentException("Please enter a valid email address.");
        if (password.length() < 6) throw new IllegalArgumentException("Password must have at least 6 characters.");
        if (Database.findUser(email) != null) throw new DuplicateEmailException("An account with this email already exists.");

        Database.insertUser(name, email, hash(password), "STUDENT");
        log(email, "registered a new student account");
    }

    public User login(String email, String password) throws FindBackException, SQLException {
        email = email.trim().toLowerCase();
        User user = Database.findUser(email);
        // same message for "unknown email" and "wrong password" - reveals nothing to attackers
        if (user == null || !verify(password, user.getPasswordHash())) {
            log(email, "failed login attempt");
            throw new InvalidLoginException("Invalid email or password.");
        }
        log(email, "logged in as " + user.getRole());
        return user;
    }

    /** Passwords are never stored as plain text: we store  salt:SHA-256(salt + password). */
    private static String hash(String password) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);                // random salt => same password gives a different hash
        return Base64.getEncoder().encodeToString(salt) + ":" + sha256(salt, password);
    }

    private static boolean verify(String password, String stored) {
        String[] parts = stored.split(":");
        return sha256(Base64.getDecoder().decode(parts[0]), password).equals(parts[1]);
    }

    private static String sha256(byte[] salt, String password) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            sha.update(salt);
            return Base64.getEncoder().encodeToString(sha.digest(password.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // ================================ 3. ITEMS ================================

    public void reportItem(Item item) throws SQLException {
        if (item.getName().isEmpty() || item.getColour().isEmpty() || item.getLocation().isEmpty()) {
            throw new IllegalArgumentException("Item name, colour and location are required.");
        }
        try {
            if (LocalDate.parse(item.getItemDate()).isAfter(LocalDate.now())) {
                throw new IllegalArgumentException("The date cannot be in the future.");
            }
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Please enter the date as yyyy-MM-dd (for example 2026-09-15).");
        }
        Database.insertItem(item);
        log("User #" + item.getReportedBy() + " reported " + item.getType() + " item '" + item.getName() + "'");
    }

    /** Overloaded: search by name only. */
    public List<Item> search(String name) throws SQLException {
        return search(name, "", "");
    }

    /** Overloaded: search by name, category and location (empty text = do not filter). */
    public List<Item> search(String name, String category, String location) throws SQLException {
        return Database.searchItems(name, category, location);
    }

    // ================================ 4. MATCHING ================================
    // Score (max 100) = category 30 + item name 40 + colour 15 + location 15

    /** A lost item together with its score. */
    public static class Match {
        private final Item lostItem;
        private final int score;

        public Match(Item lostItem, int score) { this.lostItem = lostItem; this.score = score; }
        public Item getLostItem() { return lostItem; }
        public int getScore() { return score; }
    }

    public int calculateScore(Item lost, Item found) {
        int score = 0;
        if (lost.getCategory().equalsIgnoreCase(found.getCategory())) score += 30;
        if (lost.getColour().trim().equalsIgnoreCase(found.getColour().trim())) score += 15;
        if (isSimilar(lost.getLocation(), found.getLocation())) score += 15;

        // name: same = 40, one inside the other = 30, one shared word = 20
        String a = lost.getName().toLowerCase().trim(), b = found.getName().toLowerCase().trim();
        if (a.equals(b)) score += 40;
        else if (isSimilar(a, b)) score += 30;
        else for (String word : a.split("\\s+")) {
            if (word.length() > 2 && b.contains(word)) { score += 20; break; }
        }
        return score;
    }

    /** True when one text contains the other (ignoring case). */
    private boolean isSimilar(String a, String b) {
        a = a.toLowerCase().trim();
        b = b.toLowerCase().trim();
        return a.contains(b) || b.contains(a);
    }

    /** Compares one found item with all open lost items; best match first. */
    public List<Match> findMatches(Item found) throws SQLException {
        List<Match> matches = new ArrayList<>();
        for (Item lost : Database.openItems("LOST")) {
            int score = calculateScore(lost, found);
            if (score >= MIN_SCORE) matches.add(new Match(lost, score));
        }
        matches.sort((m1, m2) -> Integer.compare(m2.getScore(), m1.getScore()));
        return matches;
    }

    /** Multithreading: the matching runs in its own thread so the window never freezes. */
    public void findMatchesInBackground(Item found, Consumer<List<Match>> onFinished) {
        new Thread(new MatchTask(found, onFinished), "matching-thread").start();
    }

    /** The job that the background thread executes. */
    private class MatchTask implements Runnable {
        private final Item found;
        private final Consumer<List<Match>> onFinished;

        MatchTask(Item found, Consumer<List<Match>> onFinished) { this.found = found; this.onFinished = onFinished; }

        @Override
        public void run() {
            List<Match> matches = new ArrayList<>();
            try {
                matches = findMatches(found);
                log("Matching for found item '" + found.getName() + "': " + matches.size() + " possible match(es)");
            } catch (SQLException e) {
                log("Matching failed: " + e.getMessage());
            }
            onFinished.accept(matches);            // hand the result back to the UI
        }
    }

    // ================================ 5. CLAIMS ================================

    public void submitClaim(User student, int itemId, String proof) throws InvalidClaimException, SQLException {
        Item item = Database.findItem(itemId);
        if (proof == null || proof.trim().length() < 10) throw new InvalidClaimException("Please give at least 10 characters of identifying details.");
        if (item == null || !item.getType().equals("FOUND")) throw new InvalidClaimException("Only FOUND items can be claimed.");
        if (!item.getStatus().equals("OPEN")) throw new InvalidClaimException("This item has already been returned.");
        if (item.getReportedBy() == student.getId()) throw new InvalidClaimException("You cannot claim an item that you reported yourself.");
        if (Database.claimExists(itemId, student.getId())) throw new InvalidClaimException("You have already claimed this item.");

        Database.insertClaim(itemId, student.getId(), proof.trim());
        log(student.getEmail(), "submitted a claim for item #" + itemId);
    }

    public List<Claim> getMyClaims(User student) throws SQLException {
        return Database.claimsOf(student.getId());
    }

    public List<Claim> getAllClaims() throws SQLException {
        return Database.allClaims();
    }

    public void approveClaim(User admin, int claimId) throws InvalidClaimException, SQLException {
        Claim claim = pendingClaim(claimId);
        if (!Database.findItem(claim.getItemId()).getStatus().equals("OPEN")) {
            throw new InvalidClaimException("This item has already been returned.");
        }
        Database.approveClaim(claimId, claim.getItemId());
        log(admin.getEmail(), "APPROVED claim #" + claimId + " - item #" + claim.getItemId() + " returned");
    }

    public void rejectClaim(User admin, int claimId) throws InvalidClaimException, SQLException {
        pendingClaim(claimId);
        Database.rejectClaim(claimId);
        log(admin.getEmail(), "REJECTED claim #" + claimId);
    }

    /** Only PENDING claims can be decided. */
    private Claim pendingClaim(int claimId) throws InvalidClaimException, SQLException {
        Claim claim = Database.findClaim(claimId);
        if (claim == null) throw new InvalidClaimException("Claim not found.");
        if (!claim.getStatus().equals("PENDING")) throw new InvalidClaimException("This claim was already " + claim.getStatus().toLowerCase() + ".");
        return claim;
    }
}
