package com.example.todoapp;

import java.time.LocalDate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {
    private final DashboardService service;

    public DashboardController(DashboardService service) { this.service = service; }

    @GetMapping({"/api/dashboard/categories", "/ui-api/dashboard/categories"})
    @org.springframework.web.bind.annotation.ResponseBody
    public java.util.List<DashboardMapper.CategoryCount> categories() {
        return service.categoryCounts();
    }

    @GetMapping({"/api/dashboard/priorities", "/ui-api/dashboard/priorities"})
    @org.springframework.web.bind.annotation.ResponseBody
    public java.util.List<DashboardService.PriorityCount> priorities() {
        return service.priorityCounts();
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        LocalDate today = LocalDate.now();
        var data = service.load(today);
        model.addAttribute("today", today);
        model.addAttribute("summary", data.summary());
        model.addAttribute("dailyLabels", java.util.List.copyOf(data.daily().keySet()));
        model.addAttribute("dailyCounts", java.util.List.copyOf(data.daily().values()));
        model.addAttribute("categories", data.categories());
        model.addAttribute("heatmap", service.heatmap(today));
        return "dashboard";
    }
}
