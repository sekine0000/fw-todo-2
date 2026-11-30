package com.example.todoapp;

import java.time.*;
import org.junit.jupiter.api.*;
import org.mybatis.spring.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;
import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class WeeklyReportTests {
    JdbcTemplate jdbc;
    WeeklyReportMapper mapper;
    WeeklyReportService service;
    final LocalDate start = LocalDate.of(2026, 11, 23);

    @BeforeEach
    void setup() throws Exception {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:weekly" + System.nanoTime() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(ds);
        new ResourceDatabasePopulator(new ClassPathResource("db/07_create_weekly_report.sql")).execute(ds);
        jdbc.execute("CREATE TABLE todos (id BIGINT PRIMARY KEY, parent_id BIGINT, category VARCHAR(255), "
            + "created_at TIMESTAMP, completed BOOLEAN DEFAULT FALSE, completed_at TIMESTAMP, deleted_at TIMESTAMP)");
        var factory = new SqlSessionFactoryBean();
        factory.setDataSource(ds);
        var sf = factory.getObject();
        sf.getConfiguration().setMapUnderscoreToCamelCase(true);
        sf.getConfiguration().addMapper(WeeklyReportMapper.class);
        mapper = new SqlSessionTemplate(sf).getMapper(WeeklyReportMapper.class);
        service = new WeeklyReportService(mapper, Clock.fixed(Instant.parse("2026-11-30T00:00:00Z"), ZoneId.of("Asia/Tokyo")));
    }

    @Test
    void boundariesCountsSnapshotAndUniqueness() {
        jdbc.execute("INSERT INTO todos (id,category,created_at,completed,completed_at) VALUES "
            + "(1,'A','2026-11-23 00:00:00',TRUE,'2026-11-29 23:59:59'),"
            + "(2,'A','2026-11-22 23:59:59',TRUE,'2026-11-23 00:00:00'),"
            + "(3,'B','2026-11-29 23:59:59',TRUE,'2026-11-30 00:00:00'),"
            + "(4,'B','2026-11-30 00:00:00',FALSE,NULL)");
        jdbc.execute("INSERT INTO todos (id,parent_id,created_at) VALUES (5,1,'2026-11-24 12:00:00')");
        jdbc.execute("INSERT INTO todos (id,created_at,deleted_at) VALUES (6,'2026-11-24 12:00:00',CURRENT_TIMESTAMP)");
        assertThat(service.previousWeekStart()).isEqualTo(start);
        var report = service.generate(start.plusDays(3));
        assertThat(report.getCreatedCount()).isEqualTo(2);
        assertThat(report.getCompletedCount()).isEqualTo(2);
        assertThat(report.getCompletionRate()).isEqualByComparingTo("50.0");
        assertThat(service.detail(report.getId()).getCategories()).hasSize(2);
        jdbc.execute("DELETE FROM todos");
        assertThat(service.generate(start).getId()).isEqualTo(report.getId());
        assertThat(service.detail(report.getId()).getCreatedCount()).isEqualTo(2);
        assertThatThrownBy(() -> mapper.insert(report)).isInstanceOf(org.springframework.dao.DuplicateKeyException.class);
    }

    @Test
    void emptyWeekFutureRejectionAndController() throws Exception {
        var report = service.generate(start);
        assertThat(report.getCompletionRate()).isEqualByComparingTo("0.0");
        assertThat(service.detail(report.getId()).getCategories()).isEmpty();
        assertThatThrownBy(() -> service.generate(start.plusWeeks(1))).isInstanceOf(IllegalArgumentException.class);
        var mvc = MockMvcBuilders.standaloneSetup(new WeeklyReportController(service)).build();
        mvc.perform(get("/weekly-reports/999")).andExpect(status().isNotFound());
        mvc.perform(post("/weekly-reports")).andExpect(redirectedUrl("/weekly-reports/" + report.getId()));
        mvc.perform(post("/weekly-reports").param("weekStart", "2026-11-30"))
            .andExpect(redirectedUrl("/weekly-reports")).andExpect(flash().attributeExists("error"));
    }

    @Test
    void rendersBothThymeleafScreensAndSchedulerUsesPreviousWeek() throws Exception {
        var resolver = new org.thymeleaf.templateresolver.ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        resolver.setTemplateMode("HTML");
        var engine = new org.thymeleaf.spring6.SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        var views = new org.thymeleaf.spring6.view.ThymeleafViewResolver();
        views.setTemplateEngine(engine);
        views.setCharacterEncoding("UTF-8");
        var mvc = MockMvcBuilders.standaloneSetup(new WeeklyReportController(service)).setViewResolvers(views).build();
        new WeeklyReportScheduler(service).generatePreviousWeek();
        var report = service.list().getFirst();
        assertThat(report.getWeekStart()).isEqualTo(start);
        mvc.perform(get("/weekly-reports")).andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("レポートを手動生成")));
        mvc.perform(get("/weekly-reports/" + report.getId())).andExpect(status().isOk())
            .andExpect(content().string(org.hamcrest.Matchers.containsString("0.0%")));
        var scheduled = WeeklyReportScheduler.class.getMethod("generatePreviousWeek")
            .getAnnotation(org.springframework.scheduling.annotation.Scheduled.class);
        assertThat(scheduled.cron()).isEqualTo("0 0 9 * * MON");
        assertThat(scheduled.zone()).isEqualTo("Asia/Tokyo");
    }
}
