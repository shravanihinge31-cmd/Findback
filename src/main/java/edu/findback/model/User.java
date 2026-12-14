package edu.findback.model;

/** Parent class of everyone who can log in. Fields are private (encapsulation). */
public class User {
    private int id;
    private String name;
    private String email;
    private String passwordHash;
    private String role;                   // "STUDENT" or "ADMIN"

    public User(int id, String name, String email, String passwordHash, String role) {
        this.id = id; this.name = name; this.email = email; this.passwordHash = passwordHash; this.role = role;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public boolean isAdmin() { return "ADMIN".equals(role); }

    /** Children override this (polymorphism). */
    public String getDashboardTitle() { return "FindBack Dashboard"; }

    /** A student inherits everything from User and only changes what differs. */
    public static class Student extends User {
        public Student(int id, String name, String email, String hash) { super(id, name, email, hash, "STUDENT"); }

        @Override   // method overriding
        public String getDashboardTitle() { return "Student Dashboard - " + getName(); }
    }

    /** The administrator decides on claims. */
    public static class Admin extends User {
        public Admin(int id, String name, String email, String hash) { super(id, name, email, hash, "ADMIN"); }

        @Override   // method overriding
        public String getDashboardTitle() { return "Administrator Dashboard - " + getName(); }
    }
}
