package ui;

import util.DBConnection;
import util.Session;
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

public class UserDashboard extends JFrame {

    private JPanel mainContent;

    public UserDashboard() {
        setTitle("User Dashboard - " + Session.username);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 650);
        setLocationRelativeTo(null);
        getContentPane().setBackground(new Color(30, 30, 30));

        // Sidebar
        JPanel sidebar = new JPanel(new GridLayout(4, 1, 0, 10));
        sidebar.setBackground(new Color(40, 45, 50));
        sidebar.setPreferredSize(new Dimension(200, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 10));

        JLabel lblLogo = new JLabel("LMS User", SwingConstants.CENTER);
        lblLogo.setFont(new Font("Inter", Font.BOLD, 22));
        lblLogo.setForeground(Color.WHITE);
        sidebar.add(lblLogo);

        addSidebarButton(sidebar, "My History", e -> switchPanel(createHistoryPanel()));
        addSidebarButton(sidebar, "Browse Books", e -> switchPanel(createBrowsePanel()));

        JButton btnLogout = new JButton("Logout");
        btnLogout.setBackground(new Color(200, 60, 60));
        btnLogout.setForeground(Color.WHITE);
        btnLogout.addActionListener(e -> {
            Session.logout();
            new Login().setVisible(true);
            dispose();
        });
        sidebar.add(btnLogout);

        mainContent = new JPanel(new BorderLayout());
        mainContent.setBackground(new Color(30, 30, 30));

        add(sidebar, BorderLayout.WEST);
        add(mainContent, BorderLayout.CENTER);

        switchPanel(createHistoryPanel());
    }

    private void addSidebarButton(JPanel panel, String text, java.awt.event.ActionListener action) {
        JButton btn = new JButton(text);
        btn.setBackground(new Color(50, 55, 60));
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.addActionListener(action);
        panel.add(btn);
    }

    private void switchPanel(JPanel panel) {
        mainContent.removeAll();
        mainContent.add(panel, BorderLayout.CENTER);
        mainContent.revalidate();
        mainContent.repaint();
    }

    private JPanel createHistoryPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(30, 30, 30));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JLabel lblTitle = new JLabel("Welcome " + Session.username + " (" + Session.rollNo + ")");
        lblTitle.setFont(new Font("Inter", Font.BOLD, 20));
        lblTitle.setForeground(Color.WHITE);
        lblTitle.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));
        panel.add(lblTitle, BorderLayout.NORTH);

        String[] cols = { "ID", "Book Title", "Issue Date", "Due Date", "Status" };
        DefaultTableModel model = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };

        JTable table = new JTable(model);
        UITheme.styleTable(table);

        try (Connection conn = DBConnection.getConnection()) {
            String sql = "SELECT ib.id, b.title, ib.issue_date, ib.due_date, ib.status " +
                    "FROM issued_books ib JOIN books b ON ib.book_id = b.id WHERE ib.roll_no = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, Session.rollNo);
            ResultSet rs = pstmt.executeQuery();
            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getInt("id"), rs.getString("title"),
                        rs.getDate("issue_date"), rs.getDate("due_date"),
                        rs.getString("status")
                });
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        JScrollPane scrollPane = new JScrollPane(table);
        panel.add(scrollPane, BorderLayout.CENTER);
        return panel;
    }

    private JPanel createBrowsePanel() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(30, 30, 30));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        topPanel.setBackground(new Color(30, 30, 30));

        JLabel lblSearch = new JLabel("Search Books:");
        lblSearch.setForeground(Color.WHITE);
        JTextField txtSearch = new JTextField(20);
        txtSearch.setPreferredSize(new Dimension(200, 30));

        JButton btnScan = new JButton("Scan");
        btnScan.setBackground(new Color(50, 150, 250));
        btnScan.setForeground(Color.WHITE);
        btnScan.addActionListener(e -> launchScanner(txtSearch));

        topPanel.add(lblSearch);
        topPanel.add(txtSearch);
        topPanel.add(btnScan);
        panel.add(topPanel, BorderLayout.NORTH);

        String[] cols = { "Title", "Author", "ISBN", "Available Copies" };
        DefaultTableModel model = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };

        JTable table = new JTable(model);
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

        try (Connection conn = DBConnection.getConnection()) {
            ResultSet rs = conn.createStatement().executeQuery("SELECT title, author, isbn, available_qty FROM books");
            while (rs.next()) {
                int qty = rs.getInt("available_qty");
                model.addRow(new Object[] {
                        rs.getString("title"), rs.getString("author"),
                        rs.getString("isbn"), qty > 0 ? (qty + " Copies") : "Out of Stock"
                });
            }
        } catch (Exception e) {
        }

        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        return panel;
    }

    private void launchScanner(JTextField targetField) {
        Frame topFrame = (Frame) SwingUtilities.getWindowAncestor(mainContent);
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
