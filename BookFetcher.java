package ui;

import scanner.WebcamScanner;
import util.DBConnection;
import util.StudentIdentifierResolver;

import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class ReturnBookForm extends JPanel {

    private JPanel panel;
    private JTextField txtRollNo;
    private JTextField txtIsbn;
    private JLabel lblBookDetails;

    public ReturnBookForm() {
        panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(30, 30, 30));

        JPanel formPanel = new JPanel(new GridLayout(4, 2, 10, 20));
        formPanel.setBackground(new Color(40, 45, 50));
        formPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(100, 100, 100), 1),
                BorderFactory.createEmptyBorder(30, 30, 30, 30)));

        JLabel lblTitle = new JLabel("Return Book");
        lblTitle.setFont(new Font("Inter", Font.BOLD, 22));
        lblTitle.setForeground(Color.WHITE);
        formPanel.add(lblTitle);
        formPanel.add(new JLabel(""));

        formPanel.add(createLabel("Student ID / Roll No:"));
        JPanel pnlRollNo = new JPanel(new BorderLayout(5, 0));
        pnlRollNo.setBackground(new Color(40, 45, 50));
        txtRollNo = new JTextField();
        JButton btnScanRoll = new JButton("Scan");
        btnScanRoll.setBackground(new Color(50, 150, 250));
        btnScanRoll.setForeground(Color.WHITE);
        btnScanRoll.addActionListener(e -> launchStudentScanner());
        pnlRollNo.add(txtRollNo, BorderLayout.CENTER);
        pnlRollNo.add(btnScanRoll, BorderLayout.EAST);
        formPanel.add(pnlRollNo);

        formPanel.add(createLabel("Book ISBN:"));
        JPanel pnlIsbn = new JPanel(new BorderLayout(5, 0));
        pnlIsbn.setBackground(new Color(40, 45, 50));
        txtIsbn = new JTextField();
        JButton btnScan = new JButton("Scan");
        btnScan.setBackground(new Color(50, 150, 250));
        btnScan.setForeground(Color.WHITE);
        btnScan.addActionListener(e -> launchScanner(txtIsbn, true));
        pnlIsbn.add(txtIsbn, BorderLayout.CENTER);
        pnlIsbn.add(btnScan, BorderLayout.EAST);
        formPanel.add(pnlIsbn);

        JButton btnReturn = new JButton("Return Book");
        btnReturn.setBackground(new Color(200, 150, 40));
        btnReturn.setForeground(Color.WHITE);
        btnReturn.addActionListener(e -> returnBook());

        lblBookDetails = new JLabel("");
        lblBookDetails.setForeground(new Color(150, 200, 250));
        formPanel.add(lblBookDetails);
        formPanel.add(btnReturn);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        panel.add(formPanel, gbc);
    }

    private JLabel createLabel(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(Color.LIGHT_GRAY);
        label.setFont(new Font("Inter", Font.PLAIN, 14));
        return label;
    }

    private void launchScanner(JTextField targetField, boolean isBook) {
        Frame topFrame = (Frame) SwingUtilities.getWindowAncestor(panel);
        WebcamScanner scanner = new WebcamScanner(topFrame,
                isBook ? WebcamScanner.ScanMode.BOOK : WebcamScanner.ScanMode.GENERIC);
        scanner.setVisible(true);

        String result = scanner.getResult();
        if (result != null && !result.isEmpty()) {
            targetField.setText(result);
            if (isBook) {
                fetchBookTitle(result);
            }
        }
    }

    private void launchStudentScanner() {
        Frame topFrame = (Frame) SwingUtilities.getWindowAncestor(panel);
        WebcamScanner scanner = new WebcamScanner(topFrame, WebcamScanner.ScanMode.STUDENT);
        scanner.setVisible(true);

        String result = scanner.getResult();
        if (result == null || result.isEmpty()) {
            return;
        }

        try (Connection conn = DBConnection.getConnection()) {
            String rollNo = StudentIdentifierResolver.resolveRollNo(conn, result);
            if (rollNo != null) {
                txtRollNo.setText(rollNo);
            } else {
                txtRollNo.setText(result);
                JOptionPane.showMessageDialog(panel,
                        "Scanned value did not match any student ID. Keeping the scanned text so you can review it.",
                        "Student Not Found", JOptionPane.WARNING_MESSAGE);
            }
        } catch (Exception ex) {
            txtRollNo.setText(result);
            JOptionPane.showMessageDialog(panel, "Failed to validate scanned student ID.", "Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }

    private void fetchBookTitle(String isbn) {
        try (Connection conn = DBConnection.getConnection()) {
            PreparedStatement ps = conn.prepareStatement("SELECT title FROM books WHERE isbn = ?");
            ps.setString(1, isbn);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                lblBookDetails.setText("Book: " + rs.getString("title"));
            } else {
                lblBookDetails.setText("Book: Not Found in DB");
            }
        } catch (Exception e) {
        }
    }

    private void returnBook() {
        String studentIdentifier = txtRollNo.getText().trim();
        String isbn = txtIsbn.getText().trim();

        if (studentIdentifier.isEmpty() || isbn.isEmpty()) {
            JOptionPane.showMessageDialog(panel, "Please provide Student ID / Roll No and ISBN.", "Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        try (Connection conn = DBConnection.getConnection()) {
            String roll = StudentIdentifierResolver.resolveRollNo(conn, studentIdentifier);
            if (roll == null) {
                JOptionPane.showMessageDialog(panel, "Student ID / Roll No not found!", "Error",
                        JOptionPane.ERROR_MESSAGE);
                return;
            }

            txtRollNo.setText(roll);

            // Find issued book entry
            String q = "SELECT ib.id, ib.book_id FROM issued_books ib " +
                    "JOIN books b ON ib.book_id = b.id " +
                    "WHERE ib.roll_no = ? AND b.isbn = ? AND ib.status = 'Issued'";
            PreparedStatement ps = conn.prepareStatement(q);
            ps.setString(1, roll);
            ps.setString(2, isbn);
            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                int issueId = rs.getInt("id");
                int bookId = rs.getInt("book_id");

                // Update issue status
                PreparedStatement up1 = conn
                        .prepareStatement("UPDATE issued_books SET status = 'Returned' WHERE id = ?");
                up1.setInt(1, issueId);
                up1.executeUpdate();

                // Update book available quantity
                PreparedStatement up2 = conn
                        .prepareStatement("UPDATE books SET available_qty = available_qty + 1 WHERE id = ?");
                up2.setInt(1, bookId);
                up2.executeUpdate();

                JOptionPane.showMessageDialog(panel, "Book Returned Successfully!");
                txtRollNo.setText("");
                txtIsbn.setText("");
            } else {
                JOptionPane.showMessageDialog(panel, "No matching issued book found!", "Error",
                        JOptionPane.ERROR_MESSAGE);
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(panel, "Error returning book.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public JPanel getPanel() {
        return panel;
    }
}
