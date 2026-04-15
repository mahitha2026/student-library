package ui;

import util.DBConnection;
import util.UITheme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class ViewUsers extends JPanel {

    private JPanel panel;
    private DefaultTableModel model;
    private JTable table;

    public ViewUsers() {
        panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(30, 30, 30));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 10));
        topPanel.setBackground(new Color(30, 30, 30));

        JTextField txtSearch = new JTextField(20);
        txtSearch.setPreferredSize(new Dimension(200, 35));

        JButton btnDelete = new JButton("Delete User");
        btnDelete.setBackground(new Color(200, 60, 60));
        btnDelete.setForeground(Color.WHITE);
        btnDelete.addActionListener(e -> deleteUser());

        JButton btnScanSearch = new JButton("Scan");
        btnScanSearch.setBackground(new Color(50, 150, 250));
        btnScanSearch.setForeground(Color.WHITE);
        btnScanSearch.addActionListener(e -> launchScanner(txtSearch));

        topPanel.add(new JLabel("Search Users:"));
        topPanel.add(txtSearch);
        topPanel.add(btnScanSearch);
        topPanel.add(btnDelete);

        panel.add(topPanel, BorderLayout.NORTH);

        String[] cols = { "ID", "Roll No", "Username", "Role" };
        model = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        table = new JTable(model);
        UITheme.styleTable(table);

        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<>(model);
        table.setRowSorter(sorter);

        txtSearch.addKeyListener(new KeyAdapter() {
            @Override
            public void keyReleased(KeyEvent e) {
                String text = txtSearch.getText();
                if (text.trim().length() == 0)
                    sorter.setRowFilter(null);
                else
                    sorter.setRowFilter(RowFilter.regexFilter("(?i)" + text));
            }
        });

        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        loadUsers();
    }

    public JPanel getPanel() {
        return panel;
    }

    private void loadUsers() {
        model.setRowCount(0);
        try (Connection conn = DBConnection.getConnection()) {
            ResultSet rs = conn.createStatement().executeQuery("SELECT id, roll_no, username, role FROM users");
            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getInt("id"), rs.getString("roll_no"),
                        rs.getString("username"), rs.getString("role")
                });
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void deleteUser() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(panel, "Please select a user to delete.", "Warning",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        int id = (int) table.getValueAt(selectedRow, 0);
        String role = (String) table.getValueAt(selectedRow, 3);

        if ("Admin".equalsIgnoreCase(role)) {
            JOptionPane.showMessageDialog(panel, "Cannot delete Admin account!", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(panel, "Are you sure you want to delete this user?", "Confirm",
                JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            try (Connection conn = DBConnection.getConnection()) {
                PreparedStatement pstmt = conn.prepareStatement("DELETE FROM users WHERE id = ?");
                pstmt.setInt(1, id);
                pstmt.executeUpdate();
                loadUsers();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(panel, "Cannot delete user.", "Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void launchScanner(JTextField targetField) {
        Frame topFrame = (Frame) SwingUtilities.getWindowAncestor(panel);
        scanner.WebcamScanner scanner = new scanner.WebcamScanner(topFrame);
        scanner.setVisible(true);

        String result = scanner.getResult();
        if (result != null && !result.isEmpty()) {
            targetField.setText(result);
            for (java.awt.event.KeyListener kl : targetField.getKeyListeners()) {
                kl.keyReleased(new java.awt.event.KeyEvent(targetField, 0, 0, 0, 0, ' '));
            }
        }
    }
}
