package com.example.todoapp;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/weekly-reports")
public class WeeklyReportController {
    private final WeeklyReportService service;
    public WeeklyReportController(WeeklyReportService service) { this.service = service; }
    @GetMapping
    public String list(Model model) {
        model.addAttribute("reports", service.list());
        model.addAttribute("previousWeekStart", service.previousWeekStart());
        return "weekly-reports";
    }
    @GetMapping("/{id}")
    public String detail(@PathVariable long id, Model model) {
        var report = service.detail(id);
        if (report == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        model.addAttribute("report", report);
        return "weekly-report-detail";
    }
    @PostMapping
    public String generate(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
                           RedirectAttributes flash) {
        try {
            var report = service.generate(weekStart == null ? service.previousWeekStart() : weekStart);
            return "redirect:/weekly-reports/" + report.getId();
        } catch (IllegalArgumentException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/weekly-reports";
        }
    }
}
