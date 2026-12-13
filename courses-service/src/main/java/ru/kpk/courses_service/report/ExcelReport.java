package ru.kpk.courses_service.report;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.http.*;

public class ExcelReport {
    private final String filename;
    private final List<List<?>> rows = new ArrayList<>();

    public ExcelReport(String filename, String... columns) {
        this.filename = filename;
        rows.add(Arrays.asList(columns));
    }

    public void add(Object... cells) { rows.add(Arrays.asList(cells)); }

    public ResponseEntity<byte[]> response() throws IOException {
        try (var workbook = new SXSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("Отчёт");
            sheet.createFreezePane(0, 1);
            var heading = workbook.createCellStyle();
            var font = workbook.createFont();
            font.setBold(true);
            heading.setFont(font);
            for (int row = 0; row < rows.size(); row++) {
                var excelRow = sheet.createRow(row);
                for (int column = 0; column < rows.get(row).size(); column++) {
                    var cell = excelRow.createCell(column);
                    var value = rows.get(row).get(column);
                    if (value instanceof Number number) cell.setCellValue(number.doubleValue());
                    else if (value != null) cell.setCellValue(value.toString());
                    if (row == 0) {
                        cell.setCellStyle(heading);
                        sheet.setColumnWidth(column, 29 * 256);
                    }
                }
            }
            workbook.write(output);
            return ResponseEntity.ok().contentType(MediaType.parseMediaType(
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename + ".xlsx")
                    .body(output.toByteArray());
        }
    }
}
