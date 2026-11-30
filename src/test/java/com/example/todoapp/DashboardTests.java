package com.example.todoapp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.SqlSessionFactoryBean;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

class DashboardTests {
    JdbcTemplate jdbc;
    DashboardService service;
    LocalDate today = LocalDate.of(2026, 1, 3);

    @BeforeEach
    void setup() throws Exception {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:dashboard" + System.nanoTime()
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(ds);
        jdbc.execute("CREATE TABLE todos (id BIGINT PRIMARY KEY, parent_id BIGINT, category VARCHAR(255), "
                + "priority INT DEFAULT 2, completed BOOLEAN DEFAULT FALSE, due_date DATE, completed_at TIMESTAMP, "
                + "deleted_at TIMESTAMP, archived BOOLEAN DEFAULT FALSE)");
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(ds);
        var sf = factory.getObject();
        sf.getConfiguration().setMapUnderscoreToCamelCase(true);
        sf.getConfiguration().addMapper(DashboardMapper.class);
        service = new DashboardService(new SqlSessionTemplate(sf).getMapper(DashboardMapper.class));
    }

    @Test
    void aggregatesRespectScopeDateBoundariesAndMissingDays() {
        jdbc.execute("INSERT INTO todos (id, category, completed, due_date, completed_at) VALUES "
                + "(1, '仕事', TRUE, '2025-12-01', '2025-12-28 00:00:00'),"
                + "(2, '仕事', TRUE, NULL, '2026-01-03 23:59:59'),"
                + "(3, '仕事', TRUE, NULL, '2025-12-27 23:59:59'),"
                + "(4, '個人', FALSE, '2026-01-02', NULL),"
                + "(5, '個人', FALSE, '2026-01-03', NULL),"
                + "(6, NULL, FALSE, NULL, NULL),"
                + "(7, '仕事', TRUE, NULL, '2026-01-04 00:00:00')");
        jdbc.execute("INSERT INTO todos (id, parent_id, deleted_at, archived, completed, completed_at) VALUES "
                + "(8, 1, NULL, FALSE, TRUE, '2026-01-03 12:00:00'),"
                + "(9, NULL, CURRENT_TIMESTAMP, FALSE, TRUE, '2026-01-03 12:00:00'),"
                + "(10, NULL, NULL, TRUE, TRUE, '2026-01-03 12:00:00')");
        var data = service.load(today);
        assertThat(data.summary().getTotal()).isEqualTo(7);
        assertThat(data.summary().getCompleted()).isEqualTo(4);
        assertThat(data.summary().getIncomplete()).isEqualTo(3);
        assertThat(data.summary().getOverdue()).isEqualTo(1);
        assertThat(data.daily().keySet()).containsExactly("2025-12-28", "2025-12-29", "2025-12-30",
                "2025-12-31", "2026-01-01", "2026-01-02", "2026-01-03");
        assertThat(data.daily().values()).containsExactly(1L, 0L, 0L, 0L, 0L, 0L, 1L);
        assertThat(data.categories()).extracting(DashboardMapper.CategoryCount::getTaskCount)
                .containsExactly(4L, 2L, 1L);
        assertThat(data.categories().getLast().getCategory()).isEqualTo("未分類");
    }

    @Test
    void distributionApisAggregateAndExcludeHiddenTasks() throws Exception {
        jdbc.execute("INSERT INTO todos (id, category, priority, archived, parent_id, deleted_at) VALUES "
                + "(1, 'Work', 1, FALSE, NULL, NULL), (2, 'Work', 2, FALSE, NULL, NULL),"
                + "(3, NULL, 1, FALSE, NULL, NULL), (4, '', 3, TRUE, NULL, NULL),"
                + "(5, 'Work', 3, FALSE, 1, NULL), (6, 'Work', 3, FALSE, NULL, CURRENT_TIMESTAMP)");
        var mvc = MockMvcBuilders.standaloneSetup(new DashboardController(service)).build();
        mvc.perform(get("/api/dashboard/categories")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("Work"))
                .andExpect(jsonPath("$[0].taskCount").value(2))
                .andExpect(jsonPath("$[1].taskCount").value(1));
        mvc.perform(get("/api/dashboard/priorities")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].priority").value("HIGH"))
                .andExpect(jsonPath("$[0].taskCount").value(2))
                .andExpect(jsonPath("$[1].priority").value("MEDIUM"))
                .andExpect(jsonPath("$[1].taskCount").value(1))
                .andExpect(jsonPath("$[2].priority").value("LOW"))
                .andExpect(jsonPath("$[2].taskCount").value(0));
        jdbc.execute("DELETE FROM todos");
        mvc.perform(get("/api/dashboard/categories")).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/api/dashboard/priorities"))
                .andExpect(jsonPath("$[0].taskCount").value(0))
                .andExpect(jsonPath("$[1].taskCount").value(0))
                .andExpect(jsonPath("$[2].taskCount").value(0));
    }

    @Test
    void yearlyHeatmapIncludesExactly365DaysAndRespectsBoundariesAndScope() {
        LocalDate end = LocalDate.of(2024, 3, 1);
        LocalDate start = end.minusDays(364);
        jdbc.update("INSERT INTO todos (id, completed, completed_at) VALUES (1, TRUE, ?), (2, TRUE, ?), (3, TRUE, ?), (4, TRUE, ?), (5, FALSE, ?)",
                start.atStartOfDay(), end.atTime(23, 59, 59), start.atStartOfDay().minusSeconds(1),
                end.plusDays(1).atStartOfDay(), end.atStartOfDay());
        jdbc.update("INSERT INTO todos (id, completed, completed_at, archived, deleted_at, parent_id) VALUES "
                + "(6, TRUE, ?, TRUE, NULL, NULL), (7, TRUE, ?, FALSE, CURRENT_TIMESTAMP, NULL), (8, TRUE, ?, FALSE, NULL, 1)",
                end.atStartOfDay(), end.atStartOfDay(), end.atStartOfDay());
        var heatmap = service.heatmap(end);
        assertThat(heatmap.daily()).hasSize(365).containsEntry(start.toString(), 1L)
                .containsEntry(end.toString(), 1L).containsEntry("2024-02-29", 0L);
        assertThat(heatmap.daily().keySet().iterator().next()).isEqualTo(start.toString());
        assertThat(heatmap.total()).isEqualTo(2);
        assertThat(heatmap.activeDays()).isEqualTo(2);
        assertThat(heatmap.maxDaily()).isEqualTo(1);
    }

    @Test
    void emptyYearHasZeroStatistics() {
        var heatmap = service.heatmap(today);
        assertThat(heatmap.daily().values()).hasSize(365).containsOnly(0L);
        assertThat(heatmap.total()).isZero();
        assertThat(heatmap.activeDays()).isZero();
        assertThat(heatmap.maxDaily()).isZero();
    }

    @Test
    void emptyDashboardRendersRealTemplateAndInlineData() throws Exception {
        var data = service.load(today);
        assertThat(data.summary().getTotal()).isZero();
        assertThat(data.summary().getOverdue()).isZero();
        assertThat(data.daily().values()).containsOnly(0L).hasSize(7);
        assertThat(data.categories()).isEmpty();
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        var views = new ThymeleafViewResolver();
        views.setTemplateEngine(engine);
        views.setCharacterEncoding("UTF-8");
        var mvc = MockMvcBuilders.standaloneSetup(new DashboardController(service)).setViewResolvers(views).build();
        var result = mvc.perform(get("/dashboard")).andExpect(status().isOk())
                .andExpect(view().name("dashboard")).andReturn();
        String html = result.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(html).contains("id=\"completion-heatmap\"", "completion-heatmap.js", "年間完了数: 0件", "Less", "More");
        assertThat(html).contains("ダッシュボード", "タスクがありません", "const completed = 0;",
                "const categories = [];", "chart.js@4.4.8", "id=\"category-chart\"",
                "id=\"priority-chart\"", "task-distributions.js", "\\/ui-api\\/dashboard\\/categories", "\\/ui-api\\/dashboard\\/priorities");
        jdbc.update("INSERT INTO todos (id, category) VALUES (1, ?)", "</script><script>alert(1)</script>");
        String populated = mvc.perform(get("/dashboard")).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertThat(populated).doesNotContain("</script><script>alert(1)</script>")
                .contains("const incomplete = 1;");
    }
}
