package com.example.todoapp;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Controller
public class OperationHistoryController {
    private final OperationHistoryService history;
    public OperationHistoryController(OperationHistoryService history) { this.history = history; }
    @GetMapping("/operation-history")
    public String timeline(@RequestParam(defaultValue = "0") long page, Model model) {
        model.addAttribute("histories", history.list(page));
        model.addAttribute("page", Math.max(0, page));
        return "operation-history";
    }
    @PostMapping({"/api/undo/{historyId}", "/ui-api/undo/{historyId}"})
    @ResponseBody
    public ResponseEntity<Void> undo(@PathVariable Long historyId) {
        history.undo(historyId);
        return ResponseEntity.noContent().build();
    }
}
