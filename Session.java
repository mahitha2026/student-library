package ui;

import reports.ExcelExporter;
import reports.PDFExporter;
import util.DBConnection;
import util.UITheme;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.io.File;
import java.sql.Connection;
import java.sql.ResultSet;

public class ViewIssuedBooks extends JPanel {

    private JPanel panel;
    private DefaultTableModel model;
    private JTable table;

    public ViewIssuedBooks() {
        panel = new JPanel(new BorderLayout());
        panel.setBackground(new Color(30, 30, 30));
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 10));
        topPanel.setBackground(new Color(30, 30, 30));

        JButton btnPDF = new JButton("Export to PDF");
        btnPDF.setBackground(new Color(200, 60, 60));
        btnPDF.setForeground(Color.WHITE);
        btnPDF.addActionListener(e -> exportTo("PDF"));

        JButton btnExcel = new JButton("Export to Excel");
        btnExcel.setBackground(new Color(40, 150, 90));
        btnExcel.setForeground(Color.WHITE);
        btnExcel.addActionListener(e -> exportTo("Excel"));

        topPanel.add(new JLabel("Issued Books History"));
        topPanel.add(btnPDF);
        topPanel.add(btnExcel);

        panel.add(topPanel, BorderLayout.NORTH);

        String[] cols = { "ID", "Book Title", "Roll No", "Issue Date", "Due Date", "Status" };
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

        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        loadIssuedBooks();
    }

    public JPanel getPanel() {
        return panel;
    }

    private void loadIssuedBooks() {
        model.setRowCount(0);
        try (Connection conn = DBConnection.getConnection()) {
            String q = "SELECT ib.id, b.title, ib.roll_no, ib.issue_date, ib.due_date, ib.status " +
                    "FROM issued_books ib JOIN books b ON ib.book_id = b.id ORDER BY ib.id DESC";
            ResultSet rs = conn.createStatement().executeQuery(q);
            while (rs.next()) {
                model.addRow(new Object[] {
                        rs.getInt("id"), rs.getString("title"),
                        rs.getString("roll_no"), rs.getDate("issue_date"),
                        rs.getDate("due_date"), rs.getString("status")
                });
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void exportTo(String format) {
        if (model.getRowCount() == 0) {
            JOptionPane.showMessageDialog(panel, "No data to export!", "Warning", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Save " + format);
        if (fileChooser.showSaveDialog(panel) == JFileChooser.APPROVE_OPTION) {
            File dest = fileChooser.getSelectedFile();
            String path = dest.getAbsolutePath();
            if ("PDF".equals(format)) {
                if (!path.toLowerCase().endsWith(".pdf"))
                    path += ".pdf";
                PDFExporter.exportTable(table, path);
            } else {
                if (!path.toLowerCase().endsWith(".xlsx"))
                    path += ".xlsx";
                ExcelExporter.exportTable(table, path);
            }
        }
    }
}
