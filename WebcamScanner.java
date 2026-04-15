package reports;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import javax.swing.*;
import java.io.FileOutputStream;

public class ExcelExporter {

    public static void exportTable(JTable table, String filePath) {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("Library Report");

            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < table.getColumnCount(); i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(table.getColumnName(i));
            }

            for (int r = 0; r < table.getRowCount(); r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < table.getColumnCount(); c++) {
                    Cell cell = row.createCell(c);
                    Object value = table.getValueAt(r, c);
                    if (value != null) {
                        cell.setCellValue(value.toString());
                    }
                }
            }

            try (FileOutputStream fos = new FileOutputStream(filePath)) {
                workbook.write(fos);
            }
            JOptionPane.showMessageDialog(null, "Excel Exported Successfully at:\n" + filePath);

        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "Failed to export Excel.", "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}
