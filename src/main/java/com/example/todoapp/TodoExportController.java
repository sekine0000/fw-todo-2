package com.example.todoapp;

import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashSet;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TodoExportController {
    private final TodoService todos;
    private final TodoExportService exports;
    private final FavoriteMapper favorites;

    public TodoExportController(TodoService todos, TodoExportService exports, FavoriteMapper favorites) {
        this.todos = todos;
        this.exports = exports;
        this.favorites = favorites;
    }

    @GetMapping({"/export/{format:excel|pdf}"})
    public ResponseEntity<byte[]> export(@PathVariable("format") String format,
            @RequestParam(name = "keyword", defaultValue = "") String keyword,
            @RequestParam(name = "category", defaultValue = "") String category,
            @RequestParam(name = "order", defaultValue = "asc") String order,
            @RequestParam(name = "showCompleted", defaultValue = "true") boolean showCompleted,
            @RequestParam(name = "trash", defaultValue = "") String trash,
            @RequestParam(name = "favoriteOnly", defaultValue = "false") boolean favoriteOnly) throws IOException {
        String sort = "manual".equals(order) ? "manual" : "desc".equals(order) ? "desc" : "asc";
        var tasks = todos.searchCsv(keyword, category, sort, showCompleted, "1".equals(trash));
        if (favoriteOnly && !"1".equals(trash)) {
            var ids = new HashSet<>(favorites.ids());
            tasks = tasks.stream().filter(todo -> ids.contains(todo.getId())).toList();
        }
        boolean excel = "excel".equals(format);
        byte[] body = excel ? exports.excel(tasks) : exports.pdf(tasks);
        String filename = "todos_" + LocalDate.now(ZoneId.of("Asia/Tokyo")) + (excel ? ".xlsx" : ".pdf");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(excel
                        ? "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" : "application/pdf"))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(body);
    }
}
