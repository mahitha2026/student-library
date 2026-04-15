package ui;

import util.DBConnection;
import util.StudentIdentifierResolver;
import util.UITheme;

import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;

public class Register extends JFrame {

    private JTextField txtRollNo;
    private JTextField txtUsername;
    private JPasswordField txtPassword;

    public Register() {
        setTitle("Register - Library System");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(400, 450);
        setLocationRelativeTo(null);
        setResizable(false);

        JPanel panel = new JPanel(null);
        panel.setBackground(new Color(30, 30, 30));

        JLabel lblTitle = new JLabel("Create Account");
        lblTitle.setFont(new Font("Inter", Font.BOLD, 24));
        lblTitle.setHorizontalAlignment(SwingConstants.CENTER);
        lblTitle.setBounds(50, 30, 300, 30);
        panel.add(lblTitle);

        JLabel lblRoll = new JLabel("Student ID / Roll Number:");
        lblRoll.setBounds(50, 90, 300, 25);
        panel.add(lblRoll);

        txtRollNo = new JTextField();
        txtRollNo.setBounds(50, 120, 210, 35);
        panel.add(txtRollNo);

        JButton btnScan = new JButton("Scan");
        btnScan.setBounds(270, 120, 80, 35);
        btnScan.setBackground(new Color(50, 150, 250));
        btnScan.setForeground(Color.WHITE);
        btnScan.addActionListener(e -> launchScanner(txtRollNo));
        panel.add(btnScan);

        JLabel lblUser = new JLabel("Username:");
        lblUser.setBounds(50, 170, 300, 25);
        panel.add(lblUser);

        txtUsername = new JTextField();
        txtUsername.setBounds(50, 200, 300, 35);
        panel.add(txtUsername);

        JLabel lblPass = new JLabel("Password:");
        lblPass.setBounds(50, 250, 300, 25);
        panel.add(lblPass);

        txtPassword = new JPasswordField();
        txtPassword.setBounds(50, 280, 300, 35);
        panel.add(txtPassword);

        JButton btnRegister = new JButton("Register");
        btnRegister.setBounds(50, 340, 140, 40);
        btnRegister.setBackground(new Color(40, 150, 90));
        btnRegister.setForeground(Color.WHITE);
        btnRegister.addActionListener(e -> registerUser());
        panel.add(btnRegister);

        JButton btnBack = new JButton("Back");
        btnBack.setBounds(210, 340, 140, 40);
        btnBack.addActionListener(e -> {
            new Login().setVisible(true);
            dispose();
        });
        panel.add(btnBack);

        add(panel);
    }

    private void registerUser() {
        String studentIdentifier = txtRollNo.getText().trim();
        String user = txtUsername.getText().trim();
        String pass = new String(txtPassword.getPassword());

        if (studentIdentifier.isEmpty() || user.isEmpty() || pass.isEmpty()) {
            JOptionPane.showMessageDialog(this, "All fields are required!", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        try (Connection conn = DBConnection.getConnection()) {
            String roll = StudentIdentifierResolver.resolveRollNo(conn, studentIdentifier);
            if (roll == null) {
                roll = studentIdentifier;
            } else {
                txtRollNo.setText(roll);
            }

            String sql = "INSERT INTO users (roll_no, username, password, role) VALUES (?, ?, ?, 'User')";
            PreparedStatement pstmt = conn.prepareStatement(sql);
            pstmt.setString(1, roll);
            pstmt.setString(2, user);
            pstmt.setString(3, pass);

            int affected = pstmt.executeUpdate();
            if (affected > 0) {
                JOptionPane.showMessageDialog(this, "Registration Successful!");
                new Login().setVisible(true);
                dispose();
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(this, "Registration Failed! Roll No might already exist.", "Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void launchScanner(JTextField targetField) {
        scanner.WebcamScanner webcamScanner = new scanner.WebcamScanner(this,
                scanner.WebcamScanner.ScanMode.STUDENT);
        webcamScanner.setVisible(true);

        String result = webcamScanner.getResult();
        if (result != null && !result.isEmpty()) {
            try (Connection conn = DBConnection.getConnection()) {
                String rollNo = StudentIdentifierResolver.resolveRollNo(conn, result);
                targetField.setText(rollNo != null ? rollNo : result);
            } catch (Exception ex) {
                targetField.setText(result);
            }
        }
    }
}
