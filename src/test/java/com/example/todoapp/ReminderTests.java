package com.example.todoapp;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ReminderTests {
    @Test
    void apiUsesDefaultWindowAndRejectsInvalidWindows() throws Exception {
        var mapper = mock(ReminderMapper.class);
        var today = LocalDate.now();
        when(mapper.findDueSoon(today, today.plusDays(1))).thenReturn(
                List.of(new ReminderMapper.Reminder(1L, "期限タスク", today)));
        var mvc = MockMvcBuilders.standaloneSetup(new ReminderController(mapper)).build();
        mvc.perform(get("/api/todos/reminders")).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].dueDate").value(today.toString()));
        verify(mapper).findDueSoon(today, today.plusDays(1));
        clearInvocations(mapper);
        for (String days : List.of("-1", "31", "abc")) {
            mvc.perform(get("/api/todos/reminders").param("days", days)).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(mapper);
        mvc.perform(get("/settings/notifications")).andExpect(view().name("notification-settings"));
    }

    @Test
    void sqlIncludesWindowBoundariesAndExcludesInactiveTasks() throws Exception {
        var ds = new org.springframework.jdbc.datasource.DriverManagerDataSource(
                "jdbc:h2:mem:reminders;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new org.springframework.jdbc.core.JdbcTemplate(ds);
        jdbc.execute("""
                CREATE TABLE todos (id BIGINT PRIMARY KEY, title VARCHAR(255), due_date DATE,
                completed BOOLEAN DEFAULT FALSE, archived BOOLEAN DEFAULT FALSE,
                deleted_at TIMESTAMP, parent_id BIGINT)
                """);
        var today = LocalDate.of(2026, 11, 30);
        for (int i = 1; i <= 9; i++) {
            jdbc.update("INSERT INTO todos(id, title, due_date) VALUES (?, ?, ?)", i, "Task " + i, today);
        }
        jdbc.update("UPDATE todos SET due_date = ? WHERE id = 2", today.plusDays(1));
        jdbc.update("UPDATE todos SET due_date = ? WHERE id = 3", today.plusDays(2));
        jdbc.update("UPDATE todos SET due_date = ? WHERE id = 4", today.minusDays(1));
        jdbc.update("UPDATE todos SET completed = TRUE WHERE id = 5");
        jdbc.update("UPDATE todos SET archived = TRUE WHERE id = 6");
        jdbc.update("UPDATE todos SET deleted_at = CURRENT_TIMESTAMP WHERE id = 7");
        jdbc.update("UPDATE todos SET parent_id = 1 WHERE id = 8");
        jdbc.update("UPDATE todos SET due_date = NULL WHERE id = 9");
        var factory = new org.mybatis.spring.SqlSessionFactoryBean();
        factory.setDataSource(ds);
        var configuration = new org.apache.ibatis.session.Configuration();
        configuration.addMapper(ReminderMapper.class);
        factory.setConfiguration(configuration);
        var mapper = new org.mybatis.spring.SqlSessionTemplate(factory.getObject()).getMapper(ReminderMapper.class);
        var results = mapper.findDueSoon(today, today.plusDays(1));
        assertEquals(List.of(1L, 2L), results.stream().map(ReminderMapper.Reminder::id).toList());
        assertEquals(today, results.getFirst().dueDate());
        assertEquals("Task 1", results.getFirst().title());
        assertEquals(1, mapper.findDueSoon(today, today).size());
    }
}
