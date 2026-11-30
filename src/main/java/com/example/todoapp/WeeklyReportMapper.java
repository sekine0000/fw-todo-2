package com.example.todoapp;
import java.time.*;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface WeeklyReportMapper {
    @Select("SELECT * FROM weekly_report ORDER BY week_start DESC")
    List<WeeklyReport> findAll();
    @Select("SELECT * FROM weekly_report WHERE id = #{id}")
    WeeklyReport findById(long id);
    @Select("SELECT * FROM weekly_report WHERE week_start = #{start}")
    WeeklyReport findByWeek(LocalDate start);
    @Select("SELECT * FROM weekly_report WHERE week_start = #{start} FOR UPDATE")
    WeeklyReport findByWeekForUpdate(LocalDate start);
    @Select("SELECT * FROM weekly_report_category WHERE report_id = #{id} ORDER BY category")
    List<WeeklyReport.Category> categories(long id);
    @Select("SELECT COALESCE(NULLIF(TRIM(category), ''), '未分類') AS category, "
        + "SUM(CASE WHEN created_at >= #{start} AND created_at < #{end} THEN 1 ELSE 0 END) AS created_count, "
        + "SUM(CASE WHEN completed = TRUE AND completed_at >= #{start} AND completed_at < #{end} THEN 1 ELSE 0 END) AS completed_count, "
        + "SUM(CASE WHEN created_at >= #{start} AND created_at < #{end} AND completed = TRUE AND completed_at < #{end} THEN 1 ELSE 0 END) AS cohort_completed_count "
        + "FROM todos WHERE parent_id IS NULL AND deleted_at IS NULL "
        + "AND ((created_at >= #{start} AND created_at < #{end}) OR (completed = TRUE AND completed_at >= #{start} AND completed_at < #{end})) "
        + "GROUP BY COALESCE(NULLIF(TRIM(category), ''), '未分類')")
    List<WeeklyReport.Category> aggregate(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
    @Insert("INSERT INTO weekly_report (week_start, created_count, completed_count, cohort_completed_count, generated_at) "
        + "VALUES (#{weekStart}, #{createdCount}, #{completedCount}, #{cohortCompletedCount}, #{generatedAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insert(WeeklyReport report);
    @Insert("INSERT INTO weekly_report_category (report_id, category, created_count, completed_count, cohort_completed_count) "
        + "VALUES (#{id}, #{row.category}, #{row.createdCount}, #{row.completedCount}, #{row.cohortCompletedCount})")
    void insertCategory(@Param("id") long id, @Param("row") WeeklyReport.Category row);
}
