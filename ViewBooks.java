package ui;

import scanner.WebcamScanner;
import util.DBConnection;
import util.StudentIdentifierResolver;

import javax.swing.*;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class IssueBookForm extends JPanel {

    private JPanel panel;
    private JTextField txtIsbn;
    private JTextField txtRollNo;
    private JTextField txtIssueDate;
    private JTextField txtDueDate;
    private JLabel lblBookDetails;

    public IssueBookForm() {
        panel = new JPanel(new GridBagLayout());
        panel.setBackground(new Color(30, 30, 30));

        JPanel formPanel = new JPanel(new GridLayout(6, 2, 10, 20));
        formPanel.setBackground(new Color(40, 45, 50));
        formPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(100, 100, 100), 1),
                BorderFactory.createEmptyBorder(30, 30, 30, 30)));

        JLabel lblTitle = new JLabel("Issue Book to Student");
        lblTitle.setFont(new Font("Inter", Font.BOLD, 22));
        lblTitle.setForeground(Color.WHITE);
        formPanel.add(lblTitle);
        formPanel.add(new JLabel(""));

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

        formPanel.add(createLabel("Issue Date (YYYY-MM-DD):"));
        txtIssueDate = new JTextField(java.time.LocalDate.now().toString());
        txtIssueDate.setEditable(false);
        formPanel.add(txtIssueDate);

        formPanel.add(createLabel("Due Date (YYYY-MM-DD):"));
        txtDueDate = new JTextField(java.time.LocalDate.now().plusDays(14).toString());
        formPanel.add(txtDueDate);

        JButton btnIssue = new JButton("Issue Book");
        btnIssue.setBackground(new Color(40, 150, 90));
        btnIssue.setForeground(Color.WHITE);
        btnIssue.addActionListener(e -> issueBook());

        lblBookDetails = new JLabel("");
        lblBookDetails.setForeground(new Color(150, 200, 250));
        formPanel.add(lblBookDetails);
        formPanel.add(btnIssue);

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

    private void issueBook() {
        String isbn = txtIsbn.getText().trim();
        String studentIdentifier = txtRollNo.getText().trim();
        String issueDate = txtIssueDate.getText().trim();
        String dueDate = txtDueDate.getText().trim();

        if (isbn.isEmpty() || studentIdentifier.isEmpty()) {
            JOptionPane.showMessageDialog(panel, "Fields cannot be empty!", "Error", JOptionPane.ERROR_MESSAGE);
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

            // Check Book
            PreparedStatement bookPs = conn
                    .prepareStatement("SELECT id FROM books WHERE isbn = ? AND available_qty > 0");
            bookPs.setString(1, isbn);
            ResultSet bookRs = bookPs.executeQuery();
            if (!bookRs.next()) {
                JOptionPane.showMessageDialog(panel, "Book with ISBN not found or already issued!", "Error",
                        JOptionPane.ERROR_MESSAGE);
                return;
            }
            int bookId = bookRs.getInt("id");

            // Issue Book
            PreparedStatement issuePs = conn.prepareStatement(
                    "INSERT INTO issued_books (book_id, roll_no, issue_date, due_date, status) VALUES (?, ?, ?, ?, 'Issued')");
            issuePs.setInt(1, bookId);
            issuePs.setString(2, roll);
            issuePs.setString(3, issueDate);
            issuePs.setString(4, dueDate);
            issuePs.executeUpdate();

            // Update book available quantity
            PreparedStatement updatePs = conn
                    .prepareStatement("UPDATE books SET available_qty = available_qty - 1 WHERE id = ?");
            updatePs.setInt(1, bookId);
            updatePs.executeUpdate();

            JOptionPane.showMessageDialog(panel, "Book Issued Successfully!");
            txtIsbn.setText("");
            txtRollNo.setText("");

        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(panel, "Failed to issue book.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public JPanel getPanel() {
        return panel;
    }
}
