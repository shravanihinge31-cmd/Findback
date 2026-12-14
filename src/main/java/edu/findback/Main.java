package edu.findback;

import edu.findback.db.Database;
import edu.findback.service.LostFoundService;
import edu.findback.ui.MainFrame;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/** Entry point: prepare the database, then open the window. */
public class Main {
    public static void main(String[] args) {
        try {
            Database.initialize();                           // creates the database file + tables on first run
            new LostFoundService().createDefaultAdmin();     // adds admin@findback.com on first run
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "Could not start the database:\n" + e.getMessage());
            return;
        }
        SwingUtilities.invokeLater(() -> new MainFrame().setVisible(true));   // Swing runs on its own thread
    }
}
