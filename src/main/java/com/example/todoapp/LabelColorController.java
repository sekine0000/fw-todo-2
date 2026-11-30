package com.example.todoapp;

import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class LabelColorController {
    private final LabelColorService service;
    public LabelColorController(LabelColorService service) { this.service = service; }

    @GetMapping("/settings/label-colors")
    public String settings(Model model) {
        model.addAttribute("colors", service.colors());
        model.addAttribute("labelNames", LabelColorService.NAMES);
        return "label-colors";
    }
    public record ColorRequest(String color) {}
    @PutMapping({"/api/label-colors/{key}", "/ui-api/label-colors/{key}"}) @ResponseBody
    public Map<String, String> save(@PathVariable String key, @RequestBody ColorRequest body) {
        service.save(key, body.color());
        return service.colors();
    }
    @DeleteMapping({"/api/label-colors/{key}", "/ui-api/label-colors/{key}"}) @ResponseBody
    public Map<String, String> reset(@PathVariable String key) {
        service.reset(key);
        return service.colors();
    }
    @DeleteMapping({"/api/label-colors", "/ui-api/label-colors"}) @ResponseBody
    public Map<String, String> resetAll() {
        service.resetAll();
        return service.colors();
    }
}
