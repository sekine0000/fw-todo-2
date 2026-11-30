package com.example.todoapp;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.List;

import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfName;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.canvas.parser.PdfTextExtractor;

class TodoExportTests {
    private final TodoExportService exports = new TodoExportService();

    private Todo task() {
        var todo = new Todo();
        todo.setId(1L);
        todo.setTitle("日本語のタスク");
        todo.setCategory("プログラミング");
        todo.setPriority(1);
        todo.setDueDate(LocalDate.of(2025, 1, 15));
        todo.setCompleted(false);
        return todo;
    }

    @Test
    void excelContainsStyledHeadersAndLiteralUserText() throws Exception {
        var todo = task();
        todo.setTitle("=SUM(1,2)");
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(exports.excel(List.of(todo))))) {
            var sheet = book.getSheetAt(0);
            assertEquals("やること", sheet.getRow(0).getCell(0).getStringCellValue());
            assertTrue(book.getFontAt(sheet.getRow(0).getCell(0).getCellStyle().getFontIndex()).getBold());
            assertEquals(1, sheet.getPaneInformation().getHorizontalSplitPosition());
            assertEquals(CellType.STRING, sheet.getRow(1).getCell(0).getCellType());
            assertEquals("=SUM(1,2)", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals("2025-01-15", sheet.getRow(1).getCell(3).getStringCellValue());
            assertEquals("未完了", sheet.getRow(1).getCell(4).getStringCellValue());
        }
    }

    @Test
    void pdfContainsJapaneseAndEmbeddedFontAcrossPages() throws Exception {
        try (var pdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(
                exports.pdf(java.util.Collections.nCopies(100, task())))))) {
            assertTrue(pdf.getNumberOfPages() > 1);
            // Noto CJK shares glyphs with compatibility radicals; normalize extracted code points.
            String text = java.text.Normalizer.normalize(PdfTextExtractor.getTextFromPage(pdf.getPage(1)),
                    java.text.Normalizer.Form.NFKC);
            assertTrue(text.replaceAll("\\s+", "").contains("日本語のタスク"), text);
            assertTrue(PdfTextExtractor.getTextFromPage(pdf.getLastPage()).replaceAll("\\s+", "").contains("やること"));
            var fonts = pdf.getPage(1).getResources().getResource(PdfName.Font);
            var font = fonts.getAsDictionary(fonts.keySet().iterator().next());
            var descriptor = font.getAsArray(PdfName.DescendantFonts).getAsDictionary(0)
                    .getAsDictionary(PdfName.FontDescriptor);
            assertNotNull(descriptor.get(PdfName.FontFile3));
        }
    }

    @Test
    void emptyExportsRemainValid() throws Exception {
        try (var book = new XSSFWorkbook(new ByteArrayInputStream(exports.excel(List.of())))) {
            assertEquals(0, book.getSheetAt(0).getLastRowNum());
        }
        try (var pdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(exports.pdf(List.of()))))) {
            assertTrue(PdfTextExtractor.getTextFromPage(pdf.getPage(1)).contains("該当するタスクはありません"));
        }
    }

    @Test
    void endpointsReturnAttachmentsAndPreserveFilters() throws Exception {
        var todos = mock(TodoService.class);
        var favorites = mock(FavoriteMapper.class);
        when(todos.searchCsv("日本", "資格", "desc", false, false)).thenReturn(List.of(task()));
        when(favorites.ids()).thenReturn(List.of(1L));
        var mvc = MockMvcBuilders.standaloneSetup(new TodoExportController(todos, exports, favorites)).build();
        for (String format : List.of("excel", "pdf")) {
            mvc.perform(get("/export/" + format).param("keyword", "日本").param("category", "資格")
                    .param("order", "desc").param("showCompleted", "false").param("favoriteOnly", "true"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.matchesPattern(
                            "attachment; filename=\"todos_\\d{4}-\\d{2}-\\d{2}\\." + (format.equals("excel") ? "xlsx" : "pdf") + "\"")))
                    .andExpect(content().contentType(format.equals("excel")
                            ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" : "application/pdf"));
        }
        verify(todos, times(2)).searchCsv("日本", "資格", "desc", false, false);
    }
}
