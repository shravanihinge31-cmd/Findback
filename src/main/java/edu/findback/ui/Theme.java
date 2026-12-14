package edu.findback.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.DefaultTableModel;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridLayout;

/** Colours, fonts and tiny helpers so every screen looks the same. */
public class Theme {
    public static final Color PRIMARY = new Color(37, 99, 235);
    public static final Color BACKGROUND = new Color(243, 244, 246);
    public static final Color SUCCESS = new Color(22, 163, 74);
    public static final Color DANGER = new Color(220, 38, 38);
    public static final Font FONT = new Font("SansSerif", Font.PLAIN, 14);
    public static final Font BOLD = new Font("SansSerif", Font.BOLD, 14);

    public static JLabel label(String text) {
        JLabel label = new JLabel(text);
        label.setFont(FONT);
        return label;
    }

    public static JTextField field(int columns) {
        JTextField field = new JTextField(columns);
        field.setFont(FONT);
        return field;
    }

    public static JButton button(String text, Color colour) {
        JButton button = new JButton(text);
        button.setBackground(colour);
        button.setForeground(Color.WHITE);
        button.setFont(BOLD);
        button.setOpaque(true);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
        return button;
    }

    /** A two-column form built from: "Label", component, "Label", component ... */
    public static JPanel form(Object... labelsAndFields) {
        JPanel form = new JPanel(new GridLayout(0, 2, 10, 10));
        form.setBackground(Color.WHITE);
        for (int i = 0; i < labelsAndFields.length; i += 2) {
            form.add(label((String) labelsAndFields[i]));
            form.add((JComponent) labelsAndFields[i + 1]);
        }
        return form;
    }

    /** A table whose cells cannot be edited. Use model(table) to add rows. */
    public static JTable table(String... columns) {
        JTable table = new JTable(new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        });
        table.setFont(FONT);
        table.setRowHeight(26);
        table.getTableHeader().setBackground(PRIMARY);
        table.getTableHeader().setForeground(Color.WHITE);
        table.getTableHeader().setFont(BOLD);
        return table;
    }

    public static DefaultTableModel model(JTable table) {
        return (DefaultTableModel) table.getModel();
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "FindBack", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "FindBack", JOptionPane.ERROR_MESSAGE);
    }
}
