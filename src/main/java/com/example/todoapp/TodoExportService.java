package com.example.todoapp;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.itextpdf.io.font.PdfEncodings;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.UnitValue;

@Service
public class TodoExportService {
    private static final String[] HEADERS = {"やること", "ジャンル", "優先度", "期限", "状態"};

    public byte[] excel(List<Todo> todos) throws IOException {
        try (var workbook = new XSSFWorkbook(); var output = new ByteArrayOutputStream()) {
            var sheet = workbook.createSheet("タスク一覧");
            var font = workbook.createFont();
            font.setBold(true);
            font.setColor(IndexedColors.WHITE.getIndex());
            var headerStyle = workbook.createCellStyle();
            headerStyle.setFont(font);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            var bodyStyle = workbook.createCellStyle();
            bodyStyle.setWrapText(true);
            var header = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                var cell = header.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, (i == 0 ? 50 : 22) * 256);
            }
            for (Todo todo : todos) {
                var row = sheet.createRow(sheet.getLastRowNum() + 1);
                String[] values = values(todo);
                for (int i = 0; i < values.length; i++) {
                    var cell = row.createCell(i);
                    // Explicit string cells keep user input such as '=SUM(...)' as text.
                    cell.setCellValue(values[i]);
                    cell.setCellStyle(bodyStyle);
                }
            }
            sheet.createFreezePane(0, 1);
            sheet.setAutoFilter(new CellRangeAddress(0, sheet.getLastRowNum(), 0, HEADERS.length - 1));
            workbook.write(output);
            return output.toByteArray();
        }
    }

    public byte[] pdf(List<Todo> todos) throws IOException {
        byte[] fontBytes;
        try (var input = new ClassPathResource("fonts/NotoSansCJKjp-Regular.otf").getInputStream()) {
            fontBytes = input.readAllBytes();
        }
        try (var output = new ByteArrayOutputStream()) {
            try (var document = new Document(new PdfDocument(new PdfWriter(output)), PageSize.A4.rotate())) {
                document.setFont(PdfFontFactory.createFont(fontBytes, PdfEncodings.IDENTITY_H,
                        PdfFontFactory.EmbeddingStrategy.FORCE_EMBEDDED)).setFontSize(10);
                document.add(new Paragraph("タスク一覧").setFontSize(18));
                var table = new Table(UnitValue.createPercentArray(new float[]{4, 2, 1, 2, 2}))
                        .useAllAvailableWidth();
                for (String title : HEADERS) {
                    table.addHeaderCell(new Cell().add(new Paragraph(title))
                            .setBackgroundColor(ColorConstants.DARK_GRAY).setFontColor(ColorConstants.WHITE));
                }
                for (Todo todo : todos) {
                    for (String value : values(todo)) table.addCell(new Cell().add(new Paragraph(value)));
                }
                document.add(table);
                if (todos.isEmpty()) document.add(new Paragraph("該当するタスクはありません"));
            }
            return output.toByteArray();
        }
    }

    private static String[] values(Todo todo) {
        String priority = Integer.valueOf(1).equals(todo.getPriority()) ? "高"
                : Integer.valueOf(2).equals(todo.getPriority()) ? "中"
                : Integer.valueOf(3).equals(todo.getPriority()) ? "低" : "";
        return new String[]{todo.getTitle() == null ? "" : todo.getTitle(),
                todo.getCategory() == null ? "" : todo.getCategory(), priority,
                todo.getDueDate() == null ? "" : todo.getDueDate().toString(),
                Boolean.TRUE.equals(todo.getCompleted()) ? "完了" : "未完了"};
    }
}
