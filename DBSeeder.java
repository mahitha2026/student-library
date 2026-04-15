package ui;

import scanner.WebcamScanner;
import util.DBConnection;
import util.BookFetcher;
import util.UITheme;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class ViewBooks extends JPanel {

    private JPanel panel;
    private DefaultTableModel model;
    private JTable table;

    public ViewBooks() {
        panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(30, 30, 30));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 10));
        topPanel.setBackground(new Color(30, 30, 30));

        JTextField txtSearch = new JTextField(20);
        txtSearch.setPreferredSize(new Dimension(200, 35));

        JButton btnAdd = new JButton("Add Book");
        btnAdd.setBackground(new Color(40, 150, 90));
        btnAdd.setForeground(Color.WHITE);
        btnAdd.addActionListener(e -> showAddBookDialog());

        JButton btnDelete = new JButton("Delete Selected");
        btnDelete.setBackground(new Color(200, 60, 60));
        btnDelete.setForeground(Color.WHITE);
        btnDelete.addActionListener(e -> deleteBook());

        JButton btnScanSearch = new JButton("Scan");
        btnScanSearch.setBackground(new Color(50, 150, 250));
        btnScanSearch.setForeground(Color.WHITE);
        btnScanSearch.addActionListener(e -> launchScanner(txtSearch));

        topPanel.add(new JLabel("Search:"));
        topPanel.add(txtSearch);
        topPanel.add(btnScanSearch);
        topPanel.add(btnAdd);
        topPanel.add(btnDelete);

        panel.add(topPanel, BorderLayout.NORTH);

        String[] cols = { "ID", "Title", "Author", "ISBN", "Total Qty", "Available Qty" };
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
        loadBooks();
    }

    public JPanel getPanel() {
        return panel;
    }

    private void loadBooks() {
        model.setRowCount(0);
        try (Connection conn = DBConnection.getConnection()) {
            ResultSet rs = conn.createStatement().executeQuery("SELECT * FROM books");
            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getInt("id"), rs.getString("title"),
                        rs.getString("author"), rs.getString("isbn"),
                        rs.getInt("quantity"), rs.getInt("available_qty")
                });
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void showAddBookDialog() {
        JTextField txtTitle = new JTextField();
        JTextField txtAuthor = new JTextField();
        Timer[] isbnLookupTimer = new Timer[1];

        JPanel pnlIsbn = new JPanel(new BorderLayout(5, 0));
        JTextField txtIsbn = new JTextField();
        JPanel isbnButtons = new JPanel(new GridLayout(1, 2, 5, 0));
        isbnButtons.setOpaque(false);

        JButton btnAutofill = new JButton("Autofill");
        btnAutofill.addActionListener(e -> autofillBookDetails(txtIsbn, txtTitle, txtAuthor));

        JButton btnScan = new JButton("Scan");
        btnScan.addActionListener(e -> {
            launchScanner(txtIsbn);
            autofillBookDetails(txtIsbn, txtTitle, txtAuthor);
        });

        isbnButtons.add(btnAutofill);
        isbnButtons.add(btnScan);
        pnlIsbn.add(txtIsbn, BorderLayout.CENTER);
        pnlIsbn.add(isbnButtons, BorderLayout.EAST);

        txtIsbn.addActionListener(e -> autofillBookDetails(txtIsbn, txtTitle, txtAuthor));
        txtIsbn.getDocument().addDocumentListener(new DocumentListener() {
            private void scheduleLookup() {
                if (isbnLookupTimer[0] != null) {
                    isbnLookupTimer[0].stop();
                }

                isbnLookupTimer[0] = new Timer(700, e -> autofillBookDetails(txtIsbn, txtTitle, txtAuthor));
                isbnLookupTimer[0].setRepeats(false);

                String isbn = txtIsbn.getText().trim();
                if (isPotentialIsbn(isbn)) {
                    isbnLookupTimer[0].start();
                }
            }

            @Override
            public void insertUpdate(DocumentEvent e) {
                scheduleLookup();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                scheduleLookup();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                scheduleLookup();
            }
        });

        JTextField txtQuantity = new JTextField("1");

        Object[] message = {
                "Title:", txtTitle,
                "Author:", txtAuthor,
                "ISBN:", pnlIsbn,
                "Quantity:", txtQuantity
        };

        int option = JOptionPane.showConfirmDialog(panel, message, "Add New Book", JOptionPane.OK_CANCEL_OPTION);
        if (option == JOptionPane.OK_OPTION) {
            try (Connection conn = DBConnection.getConnection()) {
                int qty = Integer.parseInt(txtQuantity.getText().trim());
                String isbn = txtIsbn.getText().trim();

                PreparedStatement checkStmt = conn.prepareStatement("SELECT * FROM books WHERE isbn = ?");
                checkStmt.setString(1, isbn);
                ResultSet rs = checkStmt.executeQuery();

                if (rs.next()) {
                    int newTotalQty = rs.getInt("quantity") + qty;
                    int newAvailableQty = rs.getInt("available_qty") + qty;
                    
                    PreparedStatement updateStmt = conn.prepareStatement("UPDATE books SET quantity = ?, available_qty = ? WHERE isbn = ?");
                    updateStmt.setInt(1, newTotalQty);
                    updateStmt.setInt(2, newAvailableQty);
                    updateStmt.setString(3, isbn);
                    updateStmt.executeUpdate();
                } else {
                    String sql = "INSERT INTO books (title, author, isbn, quantity, available_qty) VALUES (?, ?, ?, ?, ?)";
                    PreparedStatement pstmt = conn.prepareStatement(sql);
                    pstmt.setString(1, txtTitle.getText());
                    pstmt.setString(2, txtAuthor.getText());
                    pstmt.setString(3, isbn);
                    pstmt.setInt(4, qty);
                    pstmt.setInt(5, qty);
                    pstmt.executeUpdate();
                }
                loadBooks();
            } catch (Exception ex) {
                ex.printStackTrace();
                JOptionPane.showMessageDialog(panel, "Error adding book. ISBN might be duplicate.", "Error",
                        JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void deleteBook() {
        int selectedRow = table.getSelectedRow();
        if (selectedRow == -1) {
            JOptionPane.showMessageDialog(panel, "Please select a book to delete.", "Warning",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }

        int id = (int) table.getValueAt(selectedRow, 0);

        try (Connection conn = DBConnection.getConnection()) {
            PreparedStatement checkStmt = conn.prepareStatement("SELECT COUNT(*) FROM issued_books WHERE book_id = ? AND status = 'Issued'");
            checkStmt.setInt(1, id);
            ResultSet rs = checkStmt.executeQuery();
            if (rs.next() && rs.getInt(1) > 0) {
                JOptionPane.showMessageDialog(panel, "Cannot delete book. One or more copies are currently issued to students.", "Error",
                        JOptionPane.ERROR_MESSAGE);
                return;
            }
        } catch (Exception ex) {
            ex.printStackTrace();
            JOptionPane.showMessageDialog(panel, "Database error while checking book status.", "Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(panel, "Are you sure you want to delete this book?", "Confirm",
                JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            try (Connection conn = DBConnection.getConnection()) {
                PreparedStatement pstmt = conn.prepareStatement("DELETE FROM books WHERE id = ?");
                pstmt.setInt(1, id);
                pstmt.executeUpdate();
                loadBooks();
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(panel, "Cannot delete book. It might have historical records linked.", "Error",
                        JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void launchScanner(JTextField targetField) {
        Frame topFrame = (Frame) SwingUtilities.getWindowAncestor(panel);
        scanner.WebcamScanner webcamScanner = new scanner.WebcamScanner(topFrame, scanner.WebcamScanner.ScanMode.BOOK);
        webcamScanner.setVisible(true);

        String result = webcamScanner.getResult();
        if (result != null && !result.isEmpty()) {
            targetField.setText(normalizeIsbn(result));
            for (java.awt.event.KeyListener kl : targetField.getKeyListeners()) {
                kl.keyReleased(new java.awt.event.KeyEvent(targetField, 0, 0, 0, 0, ' '));
            }
        }
    }

    private void autofillBookDetails(JTextField txtIsbn, JTextField txtTitle, JTextField txtAuthor) {
        String isbn = normalizeIsbn(txtIsbn.getText());
        if (!isPotentialIsbn(isbn)) {
            return;
        }

        txtIsbn.setText(isbn);

        Object lastLookup = txtIsbn.getClientProperty("lastLookupIsbn");
        if (isbn.equals(lastLookup)) {
            return;
        }
        txtIsbn.putClientProperty("lastLookupIsbn", isbn);

        txtTitle.putClientProperty("autofillIsbn", isbn);
        txtAuthor.putClientProperty("autofillIsbn", isbn);

        SwingWorker<String[], Void> worker = new SwingWorker<>() {
            @Override
            protected String[] doInBackground() {
                return BookFetcher.fetchDetailsByISBN(isbn);
            }

            @Override
            protected void done() {
                try {
                    String currentIsbn = txtIsbn.getText().trim();
                    if (!isbn.equals(currentIsbn)) {
                        return;
                    }

                    String[] details = get();
                    if (details != null) {
                        txtTitle.setText(details[0]);
                        txtAuthor.setText(details[1]);
                    } else {
                        txtIsbn.putClientProperty("lastLookupIsbn", null);
                    }
                } catch (Exception ignored) {
                    txtIsbn.putClientProperty("lastLookupIsbn", null);
                }
            }
        };
        worker.execute();
    }

    private boolean isPotentialIsbn(String isbn) {
        if (isbn == null) {
            return false;
        }

        String normalized = normalizeIsbn(isbn);
        if (normalized == null) {
            return false;
        }

        return normalized.matches("\\d{10}|\\d{13}|\\d{9}X");
    }

    private String normalizeIsbn(String isbn) {
        if (isbn == null) {
            return "";
        }

        return isbn.replaceAll("[^0-9Xx]", "").toUpperCase();
    }
}
