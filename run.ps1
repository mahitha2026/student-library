package util;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;

public class UITheme {

    public static void setupTheme() {
        try {
            LookAndFeel flatLaf = (LookAndFeel) Class.forName("com.formdev.flatlaf.FlatDarkLaf")
                    .getDeclaredConstructor()
                    .newInstance();
            UIManager.setLookAndFeel(flatLaf);
            // Global overrides
            UIManager.put("Button.arc", 10);
            UIManager.put("Component.arc", 10);
            UIManager.put("TextComponent.arc", 10);
            UIManager.put("Table.rowHeight", 30);
            UIManager.put("Table.font", new Font("Inter", Font.PLAIN, 14));
            UIManager.put("Label.font", new Font("Inter", Font.PLAIN, 14));
            UIManager.put("Button.font", new Font("Inter", Font.BOLD, 14));
        } catch (Throwable ex) {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
            }
            System.err.println("Failed to initialize FlatLaf, using system look and feel instead.");
        }
    }

    public static void styleTable(JTable table) {
        table.setRowHeight(35);
        table.setFont(new Font("Inter", Font.PLAIN, 14));
        table.setSelectionBackground(new Color(60, 100, 200));
        table.setSelectionForeground(Color.WHITE);

        JTableHeader header = table.getTableHeader();
        header.setFont(new Font("Inter", Font.BOLD, 15));
        header.setBackground(new Color(40, 45, 50));
        header.setForeground(Color.WHITE);

        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(JLabel.CENTER);
        for (int i = 0; i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(centerRenderer);
        }
    }

    public static JPanel createCard(String title, String value, Color color) {
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(new Color(45, 50, 55));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(color, 2),
                BorderFactory.createEmptyBorder(20, 20, 20, 20)));

        JLabel titleLbl = new JLabel(title, SwingConstants.CENTER);
        titleLbl.setFont(new Font("Inter", Font.BOLD, 16));
        titleLbl.setForeground(Color.LIGHT_GRAY);

        JLabel valueLbl = new JLabel(value, SwingConstants.CENTER);
        valueLbl.setFont(new Font("Inter", Font.BOLD, 36));
        valueLbl.setForeground(color);

        card.add(titleLbl, BorderLayout.NORTH);
        card.add(valueLbl, BorderLayout.CENTER);
        return card;
    }
}
