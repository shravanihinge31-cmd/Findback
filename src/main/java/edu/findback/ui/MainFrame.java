package edu.findback.ui;

import edu.findback.exception.FindBackException;
import edu.findback.model.Claim;
import edu.findback.model.Item;
import edu.findback.model.User;
import edu.findback.service.LostFoundService;
import edu.findback.service.LostFoundService.Match;

import javax.swing.*;
import java.awt.*;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The one and only window. It shows the login page first, then the dashboard.
 * The three screens inside the dashboard (ReportPanel, BrowsePanel, ClaimsPanel) are inner classes below.
 */
public class MainFrame extends JFrame {
    private final LostFoundService service = new LostFoundService();

    /** Panels that reload their data every time their tab is opened. */
    private interface Refreshable { void refresh(); }

    public MainFrame() {
        super("FindBack - Campus Lost & Found");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 650);
        setLocationRelativeTo(null);
        showLogin();
    }

    /** Replaces everything in the window with a new page. */
    private void display(JPanel page) {
        getRootPane().setDefaultButton(null);
        setContentPane(page);
        revalidate();
        repaint();
    }

    // ============================== LOGIN + REGISTER ==============================

    private void showLogin() {
        JTextField email = Theme.field(20);
        JPasswordField password = new JPasswordField(20);
        JButton login = Theme.button("Login", Theme.PRIMARY);
        JButton register = Theme.button("Create a student account", Color.GRAY);
        login.addActionListener(e -> {
            try {
                showDashboard(service.login(email.getText(), new String(password.getPassword())));
            } catch (FindBackException ex) {
                Theme.error(this, ex.getMessage());
            } catch (SQLException | RuntimeException ex) {      // the login page stays open if anything fails
                Theme.error(this, "Something went wrong: " + ex.getMessage());
            }
        });
        register.addActionListener(e -> register());

        JLabel title = new JLabel("FindBack", SwingConstants.CENTER);
        title.setFont(new Font("SansSerif", Font.BOLD, 32));
        title.setForeground(Theme.PRIMARY);
        JPanel box = new JPanel(new GridLayout(0, 1, 8, 8));
        box.setBackground(Color.WHITE);
        box.setBorder(BorderFactory.createEmptyBorder(24, 32, 24, 32));
        box.setPreferredSize(new Dimension(380, 420));
        for (Component c : new Component[]{title, Theme.label("Email"), email, Theme.label("Password"), password, login, register}) {
            box.add(c);
        }
        JPanel page = new JPanel(new GridBagLayout());          // centres the box
        page.setBackground(Theme.BACKGROUND);
        page.add(box);
        display(page);
        getRootPane().setDefaultButton(login);                  // Enter key = Login
    }

    private void register() {
        JTextField name = Theme.field(18), email = Theme.field(18);
        JPasswordField password = new JPasswordField(18), confirm = new JPasswordField(18);
        JPanel form = Theme.form("Full name", name, "Email", email, "Password", password, "Confirm password", confirm);
        // ask again (keeping what was typed) until it works or the user cancels
        while (JOptionPane.showConfirmDialog(this, form, "Student registration", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                String pw = new String(password.getPassword());
                if (!pw.equals(new String(confirm.getPassword()))) throw new IllegalArgumentException("The two passwords do not match.");
                service.register(name.getText(), email.getText(), pw);
                Theme.info(this, "Account created! You can log in now.");
                return;
            } catch (FindBackException | IllegalArgumentException ex) {
                Theme.error(this, ex.getMessage());
            } catch (SQLException ex) {
                Theme.error(this, "Database error: " + ex.getMessage());
            }
        }
    }

    // ============================== DASHBOARD ==============================

    private void showDashboard(User user) {
        JLabel title = new JLabel(user.getDashboardTitle());     // polymorphism: Student / Admin text
        title.setFont(new Font("SansSerif", Font.BOLD, 22));
        title.setForeground(Color.WHITE);
        JButton logout = Theme.button("Logout", new Color(30, 64, 175));
        logout.addActionListener(e -> showLogin());
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.PRIMARY);
        header.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));
        header.add(title, BorderLayout.WEST);
        header.add(logout, BorderLayout.EAST);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.BOLD);
        if (user.isAdmin()) {
            tabs.addTab("Claim Approval", new ClaimsPanel(user));
            tabs.addTab("All Open Items", new BrowsePanel(user, false));
        } else {
            tabs.addTab("Report Lost Item", new ReportPanel(user, "LOST"));
            tabs.addTab("Report Found Item", new ReportPanel(user, "FOUND"));
            tabs.addTab("Search & Browse", new BrowsePanel(user, true));
            tabs.addTab("My Claims", new ClaimsPanel(user));
        }
        tabs.addChangeListener(e -> {
            if (tabs.getSelectedComponent() instanceof Refreshable r) r.refresh();
        });

        JPanel page = new JPanel(new BorderLayout());
        page.add(header, BorderLayout.NORTH);
        page.add(tabs, BorderLayout.CENTER);
        display(page);              // built completely first, so a failure above never leaves a blank window
    }

    // ============================== SCREEN 1: report a lost / found item ==============================

    /** One form used for BOTH "Report Lost Item" and "Report Found Item"; only the labels differ. */
    private class ReportPanel extends JPanel {
        ReportPanel(User user, String type) {
            boolean lost = type.equals("LOST");
            JTextField name = Theme.field(20), colour = Theme.field(20), location = Theme.field(20), date = Theme.field(20);
            JComboBox<String> category = new JComboBox<>(LostFoundService.CATEGORIES);
            JTextArea description = new JTextArea(2, 20);
            date.setText(LocalDate.now().toString());

            JPanel form = Theme.form("Item name", name, "Category", category, "Colour", colour,
                    lost ? "Last seen location" : "Found location", location, "Date (yyyy-MM-dd)", date,
                    "Description", new JScrollPane(description));
            JButton submit = Theme.button(lost ? "Submit lost report" : "Submit found report", Theme.PRIMARY);
            submit.addActionListener(e -> {
                Item item = new Item(0, type, name.getText().trim(), (String) category.getSelectedItem(), colour.getText().trim(),
                        location.getText().trim(), date.getText().trim(), description.getText().trim(), "OPEN", user.getId());
                try {
                    service.reportItem(item);
                    Theme.info(this, "Your report was submitted.");
                    name.setText("");
                    colour.setText("");
                    location.setText("");
                    description.setText("");
                    if (!lost) service.findMatchesInBackground(item, this::showMatches);   // starts the background thread
                } catch (IllegalArgumentException ex) {
                    Theme.error(this, ex.getMessage());
                } catch (SQLException ex) {
                    Theme.error(this, "Database error: " + ex.getMessage());
                }
            });

            JPanel card = new JPanel(new BorderLayout(0, 14));
            card.setBackground(Color.WHITE);
            card.setBorder(BorderFactory.createEmptyBorder(20, 28, 20, 28));
            card.setPreferredSize(new Dimension(520, 400));
            JLabel heading = new JLabel(lost ? "Report a lost item" : "Report a found item");
            heading.setFont(new Font("SansSerif", Font.BOLD, 20));
            card.add(heading, BorderLayout.NORTH);
            card.add(form, BorderLayout.CENTER);
            card.add(submit, BorderLayout.SOUTH);
            setBackground(Theme.BACKGROUND);
            setLayout(new GridBagLayout());          // centres the card
            add(card);
        }

        /** Called by the background thread, so we hop back to the Swing thread before touching the UI. */
        private void showMatches(List<Match> matches) {
            SwingUtilities.invokeLater(() -> {
                if (matches.isEmpty()) {
                    Theme.info(this, "No matching lost reports were found yet.");
                    return;
                }
                JTable table = Theme.table("Lost ID", "Item", "Category", "Colour", "Last seen", "Match");
                for (Match m : matches) {
                    Item lost = m.getLostItem();
                    Theme.model(table).addRow(new Object[]{lost.getId(), lost.getName(), lost.getCategory(),
                            lost.getColour(), lost.getLocation(), m.getScore() + "%"});
                }
                JScrollPane scroll = new JScrollPane(table);
                scroll.setPreferredSize(new Dimension(620, 180));
                JOptionPane.showMessageDialog(this, scroll, "Possible matches with lost reports", JOptionPane.PLAIN_MESSAGE);
            });
        }
    }

    // ============================== SCREEN 2: search / browse (students can also claim) ==============================

    private class BrowsePanel extends JPanel implements Refreshable {
        private final JTextField nameField = Theme.field(10), locationField = Theme.field(10);
        private final JComboBox<String> categoryBox = new JComboBox<>();
        private final JTable table = Theme.table("ID", "Type", "Item", "Category", "Colour", "Location", "Date", "Description");
        private List<Item> shown = new ArrayList<>();            // same order as the table rows

        BrowsePanel(User user, boolean canClaim) {
            super(new BorderLayout(0, 8));
            setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            categoryBox.addItem("All");
            for (String category : LostFoundService.CATEGORIES) categoryBox.addItem(category);

            JButton search = Theme.button("Search", Theme.PRIMARY);
            search.addActionListener(e -> refresh());
            JButton reset = Theme.button("Reset", Color.GRAY);
            reset.addActionListener(e -> {
                nameField.setText("");
                locationField.setText("");
                categoryBox.setSelectedIndex(0);
                refresh();
            });
            JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT));
            for (Component c : new Component[]{Theme.label("Item"), nameField, Theme.label("Category"), categoryBox,
                    Theme.label("Location"), locationField, search, reset}) bar.add(c);
            add(bar, BorderLayout.NORTH);
            add(new JScrollPane(table), BorderLayout.CENTER);

            if (canClaim) {
                JButton claim = Theme.button("Claim selected FOUND item", Theme.SUCCESS);
                claim.addActionListener(e -> claimSelected(user));
                JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
                bottom.add(claim);
                add(bottom, BorderLayout.SOUTH);
            }
            refresh();
        }

        @Override
        public void refresh() {
            try {
                String category = categoryBox.getSelectedItem().equals("All") ? "" : (String) categoryBox.getSelectedItem();
                // the simple overloaded search is enough when only a name is typed
                shown = category.isEmpty() && locationField.getText().trim().isEmpty()
                        ? service.search(nameField.getText())
                        : service.search(nameField.getText(), category, locationField.getText());
                Theme.model(table).setRowCount(0);
                for (Item i : shown) {
                    Theme.model(table).addRow(new Object[]{i.getId(), i.getType(), i.getName(), i.getCategory(),
                            i.getColour(), i.getLocation(), i.getItemDate(), i.getDescription()});
                }
            } catch (SQLException ex) {
                Theme.error(this, "Database error: " + ex.getMessage());
            }
        }

        private void claimSelected(User user) {
            int row = table.getSelectedRow();
            if (row < 0) {
                Theme.error(this, "Please select a FOUND item in the table first.");
                return;
            }
            JTextArea proof = new JTextArea(5, 30);
            proof.setLineWrap(true);
            Object[] message = {"Describe something only the owner would know (marks, contents, serial number...):", new JScrollPane(proof)};
            if (JOptionPane.showConfirmDialog(this, message, "Claim: " + shown.get(row).getName(),
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return;
            try {
                service.submitClaim(user, shown.get(row).getId(), proof.getText());
                Theme.info(this, "Claim submitted. Its status is PENDING until the administrator decides.");
            } catch (FindBackException ex) {
                Theme.error(this, ex.getMessage());
            } catch (SQLException ex) {
                Theme.error(this, "Database error: " + ex.getMessage());
            }
        }
    }

    // ============================== SCREEN 3: claims (student: "My Claims", admin: approve / reject) ==============================

    private class ClaimsPanel extends JPanel implements Refreshable {
        private final User user;
        private final boolean admin;
        private final JTable table;
        private final JTextArea details = new JTextArea(5, 40);
        private List<Claim> shown = new ArrayList<>();           // same order as the table rows

        ClaimsPanel(User user) {
            super(new BorderLayout(0, 8));
            this.user = user;
            this.admin = user.isAdmin();
            setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            table = Theme.table("Claim ID", "Item", admin ? "Claimed by" : "Details you gave", "Status", "Submitted on");
            add(new JScrollPane(table), BorderLayout.CENTER);

            if (admin) {
                details.setEditable(false);
                details.setLineWrap(true);
                table.getSelectionModel().addListSelectionListener(e -> showDetails());
                JButton approve = Theme.button("Approve claim", Theme.SUCCESS);
                approve.addActionListener(e -> decide(true));
                JButton reject = Theme.button("Reject claim", Theme.DANGER);
                reject.addActionListener(e -> decide(false));
                JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
                buttons.add(reject);
                buttons.add(approve);
                JPanel bottom = new JPanel(new BorderLayout(0, 8));
                bottom.add(new JScrollPane(details), BorderLayout.CENTER);
                bottom.add(buttons, BorderLayout.SOUTH);
                add(bottom, BorderLayout.SOUTH);
            }
            refresh();
        }

        @Override
        public void refresh() {
            try {
                shown = new ArrayList<>();
                Theme.model(table).setRowCount(0);
                for (Claim c : admin ? service.getAllClaims() : service.getMyClaims(user)) {
                    shown.add(c);
                    Theme.model(table).addRow(new Object[]{c.getId(), c.getItemName(),
                            admin ? c.getClaimantName() : c.getProof(), c.getStatus(), c.getCreatedAt()});
                }
            } catch (SQLException ex) {
                Theme.error(this, "Database error: " + ex.getMessage());
            }
        }

        private Claim selectedClaim() {
            int row = table.getSelectedRow();
            return row < 0 || row >= shown.size() ? null : shown.get(row);
        }

        /** Admin: show the finder's description next to the claimant's proof so they can be compared. */
        private void showDetails() {
            Claim c = selectedClaim();
            details.setText(c == null ? "" : "Item description (from the finder):\n" + c.getItemDescription()
                    + "\n\nDetails given by " + c.getClaimantName() + ":\n" + c.getProof());
        }

        private void decide(boolean approve) {
            Claim claim = selectedClaim();
            if (claim == null) {
                Theme.error(this, "Please select a claim first.");
                return;
            }
            String action = approve ? "approve" : "reject";
            if (JOptionPane.showConfirmDialog(this, "Do you want to " + action + " claim #" + claim.getId() + "?",
                    "Confirm", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            try {
                if (approve) service.approveClaim(user, claim.getId());
                else service.rejectClaim(user, claim.getId());
                Theme.info(this, approve ? "Claim approved. The item is now marked as RETURNED." : "Claim rejected.");
            } catch (FindBackException ex) {
                Theme.error(this, ex.getMessage());
            } catch (SQLException ex) {
                Theme.error(this, "Database error: " + ex.getMessage());
            }
            refresh();
        }
    }
}
