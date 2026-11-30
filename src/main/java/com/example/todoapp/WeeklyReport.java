package com.example.todoapp;
import java.time.*;
import java.math.*;
import java.util.List;
import lombok.Data;

@Data
public class WeeklyReport {
    private Long id;
    private LocalDate weekStart;
    private long createdCount, completedCount, cohortCompletedCount;
    private LocalDateTime generatedAt;
    private List<Category> categories;
    public LocalDate getWeekEnd() { return weekStart.plusDays(6); }
    public BigDecimal getCompletionRate() { return rate(createdCount, cohortCompletedCount); }
    static BigDecimal rate(long created, long completed) {
        return created == 0 ? BigDecimal.ZERO.setScale(1) : BigDecimal.valueOf(completed)
            .multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(created), 1, RoundingMode.HALF_UP);
    }
    @Data
    public static class Category {
        private String category;
        private long createdCount, completedCount, cohortCompletedCount;
        public BigDecimal getCompletionRate() { return rate(createdCount, cohortCompletedCount); }
    }
}
