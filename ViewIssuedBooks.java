package ui;

import util.DBConnection;
import util.Session;
import util.UITheme;

import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class Login extends JFrame {

    private JTextField txtRollNo;
    private JPasswordField txtPassword;

    public Login() {
        setTitle("Library Management System - Login");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(400, 400);
        setLocationRelativeTo(null);
        setResizable(false);

        JPanel panel = new JPanel(null);
        panel.setBackground(new Color(30, 30, 30));

        JLabel lblTitle = new JLabel("Library Login");
        lblTitle.setFont(new Font("Inter", Font.BOLD, 26));
        lblTitle.setHorizontalAlignment(SwingConstants.CENTER);
        lblTitle.setBounds(50, 40, 300, 40);
        panel.add(lblTitle);

        JLabel lblRoll = new JLabel("Roll Number (or 'admin'):");
        lblRoll.setBounds(50, 100, 300, 25);
        panel.add(lblRoll);

        txtRollNo = new JTextField();
        txtRollNo.setBounds(50, 130, 300, 35);
        panel.add(txtRollNo);

        JLabel lblPass = new JLabel("Password:");
        lblPass.setBounds(50, 180, 300, 25);
        panel.add(lblPass);

        txtPassword = new JPasswordField();
        txtPassword.setBounds(50, 210, 300, 35);
        panel.add(txtPassword);

        JButton btnLogin = new JButton("Login");
        btnLogin.setBounds(50, 270, 140, 40);
        btnLogin.setBackground(new Color(50, 120, 200));
        btnLogin.setForeground(Color.WHITE);
        btnLogin.addActionListener(e -> performLogin());
        panel.add(btnLogin);

        JButton btnRegister = new JButton("Register");
        btnRegister.setBounds(210, 270, 140, 40);
        btnRegister.addActionListener(e -> {
            new Register().setVisible(true);
            dispose();
        });
        panel.add(btnRegister);

        add(panel);
    }

    private void performLogin() {
        String roll = txtRollNo.getText().trim();
        String pass = new String(txtPassword.getPassword());

        if (roll.isEmpty() || pass.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please enter Roll No and Password", "Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        try (Connection conn = DBConnection.getConnection()) {
            String sql = "SELECT username, role, roll_no FROM users WHERE (roll_no = ? OR username = ?) AND password = ?";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, roll);
            pstmt.setString(2, roll); // Handle default 'admin'
            pstmt.setString(3, pass);

            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                String role = rs.getString("role");
                String name = rs.getString("username");
                String dbRoll = rs.getString("roll_no");

                Session.login(dbRoll, name, role);

                if ("Admin".equalsIgnoreCase(role)) {
                    new AdminDashboard().setVisible(true);
                } else {
                    new UserDashboard().setVisible(true);
                }
                dispose();
            } else {
                JOptionPane.showMessageDialog(this, "Invalid credentials!", "Error", JOptionPane.ERROR_MESSAGE);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            String message = ex.getMessage() == null ? "Unknown database error." : ex.getMessage();
            JOptionPane.showMessageDialog(this, message, "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
