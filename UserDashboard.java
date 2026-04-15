package ui;

import analytics.AnalyticsPanel;
import util.DBConnection;
import util.Session;
import util.UITheme;

import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class AdminDashboard extends JFrame {

    private JPanel mainContent;

    public AdminDashboard() {
        setTitle("Admin Dashboard - Library System");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1000, 650);
        setLocationRelativeTo(null);
        getContentPane().setBackground(new Color(30, 30, 30));

        // Sidebar
        JPanel sidebar = new JPanel(new GridLayout(8, 1, 0, 10));
        sidebar.setBackground(new Color(40, 45, 50));
        sidebar.setPreferredSize(new Dimension(220, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(20, 10, 20, 10));

        JLabel lblLogo = new JLabel("LMS Admin", SwingConstants.CENTER);
        lblLogo.setFont(new Font("Inter", Font.BOLD, 22));
        lblLogo.setForeground(Color.WHITE);
        sidebar.add(lblLogo);

        addSidebarButton(sidebar, "Dashboard", e -> showDashboardHome());
        addSidebarButton(sidebar, "Manage Books", e -> switchPanel(new ViewBooks().getPanel()));
        addSidebarButton(sidebar, "Issue Book", e -> switchPanel(new IssueBookForm().getPanel()));
        addSidebarButton(sidebar, "Return Book", e -> switchPanel(new ReturnBookForm().getPanel()));
        addSidebarButton(sidebar, "View Issued", e -> switchPanel(new ViewIssuedBooks().getPanel()));
        addSidebarButton(sidebar, "Manage Users", e -> switchPanel(new ViewUsers().getPanel()));

        JButton btnLogout = new JButton("Logout");
        btnLogout.setBackground(new Color(200, 60, 60));
        btnLogout.setForeground(Color.WHITE);
        btnLogout.addActionListener(e -> {
            Session.logout();
            new Login().setVisible(true);
            dispose();
        });
        sidebar.add(btnLogout);

        // Main Content Area
        mainContent = new JPanel(new BorderLayout());
        mainContent.setBackground(new Color(30, 30, 30));

        add(sidebar, BorderLayout.WEST);
        add(mainContent, BorderLayout.CENTER);

        showDashboardHome();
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

    private void showDashboardHome() {
        JPanel home = new JPanel(new BorderLayout());
        home.setBackground(new Color(30, 30, 30));

        JPanel cardsPanel = new JPanel(new GridLayout(1, 4, 15, 0));
        cardsPanel.setBackground(new Color(30, 30, 30));
        cardsPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        int totalBooks = 0, issuedBooks = 0, usersCount = 0, availableBooks = 0;
        try (Connection conn = DBConnection.getConnection()) {
            ResultSet rs = conn.createStatement().executeQuery("SELECT SUM(quantity) FROM books");
            if (rs.next())
                totalBooks = rs.getInt(1);

            rs = conn.createStatement().executeQuery("SELECT COUNT(*) FROM issued_books WHERE status='Issued'");
            if (rs.next())
                issuedBooks = rs.getInt(1);

            rs = conn.createStatement().executeQuery("SELECT COUNT(*) FROM users WHERE role='User'");
            if (rs.next())
                usersCount = rs.getInt(1);

            rs = conn.createStatement().executeQuery("SELECT SUM(available_qty) FROM books");
            if (rs.next())
                availableBooks = rs.getInt(1);
        } catch (Exception ignored) {
        }

        cardsPanel.add(UITheme.createCard("Total Books", String.valueOf(totalBooks), new Color(100, 150, 250)));
        cardsPanel.add(UITheme.createCard("Issued Books", String.valueOf(issuedBooks), new Color(250, 180, 50)));
        cardsPanel.add(UITheme.createCard("Users", String.valueOf(usersCount), new Color(80, 200, 120)));
        cardsPanel.add(UITheme.createCard("Available", String.valueOf(availableBooks), new Color(200, 80, 200)));

        home.add(cardsPanel, BorderLayout.NORTH);

        JPanel chartContainer = new JPanel(new BorderLayout());
        chartContainer.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        chartContainer.setBackground(new Color(30, 30, 30));
        chartContainer.add(new AnalyticsPanel(), BorderLayout.CENTER);

        home.add(chartContainer, BorderLayout.CENTER);

        switchPanel(home);
    }
}
