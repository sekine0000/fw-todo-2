package com.example.todoapp;
import org.springframework.stereotype.Component;
import org.springframework.scheduling.annotation.Scheduled;
@Component
public class WeeklyReportScheduler {
    private final WeeklyReportService service;
    public WeeklyReportScheduler(WeeklyReportService service) { this.service = service; }
    @Scheduled(cron = "0 0 9 * * MON", zone = "Asia/Tokyo")
    public void generatePreviousWeek() { service.generate(service.previousWeekStart()); }
}
