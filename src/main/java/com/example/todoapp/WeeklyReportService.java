package com.example.todoapp;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DuplicateKeyException;

@Service
public class WeeklyReportService {
    private final WeeklyReportMapper mapper;
    private final Clock clock;
    @org.springframework.beans.factory.annotation.Autowired
    public WeeklyReportService(WeeklyReportMapper mapper) { this(mapper, Clock.system(ZoneId.of("Asia/Tokyo"))); }
    WeeklyReportService(WeeklyReportMapper mapper, Clock clock) { this.mapper = mapper; this.clock = clock; }
    public LocalDate previousWeekStart() {
        return LocalDate.now(clock).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1);
    }
    public List<WeeklyReport> list() { return mapper.findAll(); }
    public WeeklyReport detail(long id) {
        var report = mapper.findById(id);
        if (report != null) report.setCategories(mapper.categories(id));
        return report;
    }
    @Transactional
    public WeeklyReport generate(LocalDate date) {
        LocalDate start = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        if (start.isAfter(previousWeekStart())) throw new IllegalArgumentException("終了した週を指定してください。");
        var existing = mapper.findByWeek(start);
        if (existing != null) return existing;
        var rows = mapper.aggregate(start.atStartOfDay(), start.plusWeeks(1).atStartOfDay());
        var report = new WeeklyReport();
        report.setWeekStart(start);
        report.setGeneratedAt(LocalDateTime.now(clock));
        report.setCreatedCount(rows.stream().mapToLong(WeeklyReport.Category::getCreatedCount).sum());
        report.setCompletedCount(rows.stream().mapToLong(WeeklyReport.Category::getCompletedCount).sum());
        report.setCohortCompletedCount(rows.stream().mapToLong(WeeklyReport.Category::getCohortCompletedCount).sum());
        try {
            mapper.insert(report);
        } catch (DuplicateKeyException e) {
            // A locking read sees the concurrent transaction's committed snapshot in MySQL.
            return mapper.findByWeekForUpdate(start);
        }
        for (var row : rows) mapper.insertCategory(report.getId(), row);
        return report;
    }
}
