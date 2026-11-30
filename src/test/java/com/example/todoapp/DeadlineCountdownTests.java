package com.example.todoapp;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.ui.ExtendedModelMap;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DeadlineCountdownTests {
    private Todo task(long id, LocalDate dueDate) {
        Todo todo = new Todo();
        todo.setId(id);
        todo.setTitle("期限テスト <script>");
        todo.setDueDate(dueDate);
        todo.setCompleted(false);
        return todo;
    }

    @Test
    void dateExpiresAtFollowingMidnightAndThresholdsAreInclusive() {
        var now = ZonedDateTime.parse("2026-11-26T00:00:00+09:00[Asia/Tokyo]");
        var today = task(1, now.toLocalDate());
        var urgent = DeadlineCountdown.from(today, now);
        assertEquals(86400000, urgent.remainingMillis());
        assertEquals("urgent", urgent.urgency());
        assertEquals("1日 00時間 00分 00秒", urgent.remainingText());
        assertEquals("soon", DeadlineCountdown.from(task(2, LocalDate.of(2026, 11, 28)), now).urgency());
        assertEquals("safe", DeadlineCountdown.from(task(3, LocalDate.of(2026, 11, 29)), now).urgency());
        assertEquals("0日 00時間 00分 01秒", DeadlineCountdown.from(today,
                now.plusDays(1).minusNanos(500000000)).remainingText());
        assertEquals(0, DeadlineCountdown.from(today, now.plusDays(1)).remainingMillis());
        assertEquals(0, DeadlineCountdown.from(today, now.plusDays(2)).remainingMillis());
    }

    @Test
    void durationAccountsForDaylightSavingTime() {
        var now = ZonedDateTime.parse("2026-03-08T00:00:00-05:00[America/New_York]");
        assertEquals(23 * 3600000L, DeadlineCountdown.from(task(1, now.toLocalDate()), now).remainingMillis());
    }

    @Test
    void listOnlyIncludesActiveDatedTasksAndTrashHasNoCountdowns() {
        TodoService service = mock(TodoService.class);
        var dated = task(1, LocalDate.of(2026, 11, 26));
        var completed = task(2, dated.getDueDate());
        completed.setCompleted(true);
        var archived = task(3, dated.getDueDate());
        archived.setArchived(true);
        var deleted = task(4, dated.getDueDate());
        deleted.setDeletedAt(java.time.LocalDateTime.now());
        when(service.searchPage("", "", "manual", true, 0)).thenReturn(
                List.of(dated, completed, archived, deleted, task(5, null)));
        var controller = new HomeController(service);
        var model = new ExtendedModelMap();
        controller.todos("", "", "manual", true, 1, "", model);
        var countdowns = (List<?>) model.get("countdowns");
        assertEquals(1, countdowns.size());
        assertEquals(1L, ((DeadlineCountdown) countdowns.getFirst()).id());
        when(service.searchTrashPage("", "", "manual", 0)).thenReturn(List.of(deleted));
        controller.todos("", "", "manual", true, 1, "1", model);
        assertEquals(List.of(), model.get("countdowns"));
    }

    @Test
    void rendersCountdownCardsWithEscapedTitles() throws Exception {
        TodoService service = mock(TodoService.class);
        when(service.searchPage("", "", "manual", false, 0)).thenReturn(
                List.of(task(1, LocalDate.now().plusDays(5))));
        var templates = new ClassLoaderTemplateResolver();
        templates.setPrefix("templates/");
        templates.setSuffix(".html");
        templates.setTemplateMode("HTML");
        templates.setCharacterEncoding("UTF-8");
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(templates);
        var views = new org.thymeleaf.spring6.view.ThymeleafViewResolver();
        views.setTemplateEngine(engine);
        views.setCharacterEncoding("UTF-8");
        var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders
                .standaloneSetup(new HomeController(service)).setViewResolvers(views).build();
        String html = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/todos")
                        .requestAttr("_csrf", new org.springframework.security.web.csrf.DefaultCsrfToken(
                                "X-CSRF-TOKEN", "_csrf", "test")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andReturn().getResponse().getContentAsString();
        String article = html.substring(html.indexOf("<article"), html.indexOf("</article>"));
        assertTrue(article.contains("countdown-safe"));
        assertTrue(article.contains("data-title=\"期限テスト &lt;script&gt;\""));
        assertTrue(article.contains("href=\"/todos/1\""));
        assertTrue(article.contains("data-remaining-ms="));
        assertFalse(article.contains("<script>"));
    }
}
