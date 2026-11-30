package com.example.todoapp;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({ApiKeyController.class, FavoriteController.class,
        com.example.todoapp.api.ProgressController.class, TodoSseController.class,
        com.example.todoapp.api.TodoApiController.class,
        com.example.todoapp.api.HolidayApiController.class,
        com.example.todoapp.api.WeatherApiController.class})
@Import(AuditSecurityConfiguration.class)
class ApiKeySecurityTests {
    @Autowired MockMvc mvc;
    @MockitoBean ApiKeyService keys;
    @MockitoBean ApiKeyMapper mapper;
    @MockitoBean FavoriteService favorites;
    @MockitoBean ProgressMapper progress;
    @MockitoBean TodoService todos;
    @MockitoBean com.example.todoapp.api.HolidayClient holidays;
    @MockitoBean com.example.todoapp.api.WeatherClient weather;

    @Test void publicCalendarLoadsDatesWithoutExposingAuthenticatedApiRoutes() throws Exception {
        var from = java.time.LocalDate.of(2026, 11, 1);
        var to = java.time.LocalDate.of(2026, 11, 30);
        var task = new Todo();
        task.setId(42L);
        task.setTitle("打ち合わせ");
        task.setDueDate(from.plusDays(3));
        when(todos.search("", "", "asc", from, to)).thenReturn(List.of(task));
        when(holidays.fetchHolidays()).thenReturn(new com.example.todoapp.api.HolidayClient.Result(
                java.util.Map.of("2026-11-03", "文化の日", "2026-12-01", "範囲外"), false));
        when(weather.fetchWeather(35, 139, from, to)).thenReturn(
                new com.example.todoapp.api.WeatherClient.Result(java.util.Map.of("2026-11-04", "晴れ"), false));
        mvc.perform(get("/calendar/todos").param("from", from.toString()).param("to", to.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(42))
                .andExpect(jsonPath("$[0].title").value("打ち合わせ"))
                .andExpect(jsonPath("$[0].dueDate").value("2026-11-04"));
        mvc.perform(get("/calendar/holidays").param("from", from.toString()).param("to", to.toString()))
                .andExpect(status().isOk()).andExpect(content().json("{\"2026-11-03\":\"文化の日\"}"))
                .andExpect(header().doesNotExist("X-Holidays-Unavailable"));
        mvc.perform(get("/calendar/weather").param("latitude", "35").param("longitude", "139")
                .param("from", from.toString()).param("to", to.toString()))
                .andExpect(status().isOk()).andExpect(content().json("{\"2026-11-04\":\"晴れ\"}"));
        for (String path : List.of("/api/todos", "/api/holidays", "/api/weather")) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/calendar/todos")).andExpect(status().isMethodNotAllowed());
        when(holidays.fetchHolidays()).thenReturn(new com.example.todoapp.api.HolidayClient.Result(java.util.Map.of(), true));
        mvc.perform(get("/calendar/holidays")).andExpect(status().isOk())
                .andExpect(header().string("X-Holidays-Unavailable", "true"));
    }

    @Test void publicTaskWidgetsWorkWithoutOpeningAuthenticatedApiRoutes() throws Exception {
        when(progress.categoryProgress()).thenReturn(List.of());
        mvc.perform(get("/todos/progress"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.overall.total").value(0));
        mvc.perform(get("/todos/events"))
                .andExpect(status().isOk()).andExpect(request().asyncStarted())
                .andExpect(content().contentTypeCompatibleWith("text/event-stream"));
        mvc.perform(get("/api/todos/progress")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/todos/events")).andExpect(status().isUnauthorized());
    }

    @Test void apiRequiresAuthenticationAndKeyBypassesCsrfOnlyAfterValidation() throws Exception {
        mvc.perform(post("/api/todos/1/favorite").with(csrf())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/todos/1/favorite").with(user("admin"))
                .header("X-API-Key", "bad")).andExpect(status().isUnauthorized());
        verifyNoInteractions(favorites);
        when(keys.authenticate("valid")).thenReturn(new ApiKeyMapper.KeyInfo(1L, "bot", "owner", null));
        when(favorites.toggle(1L)).thenReturn(true);
        mvc.perform(post("/api/todos/1/favorite").header("X-API-Key", "valid"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/todos/1/favorite").with(user("owner")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/todos/1/favorite").with(user("owner")).with(csrf()))
                .andExpect(status().isOk());
        mvc.perform(post("/api/todos/1/favorite")).andExpect(status().isUnauthorized());
    }

    @Test void managementRequiresAdminAndCsrfAndDoesNotExposeStoredSecrets() throws Exception {
        mvc.perform(get("/admin/api-keys")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin/api-keys").header("X-API-Key", "valid"))
                .andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin/api-keys").with(user("user")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/api-keys").with(user("admin").roles("ADMIN"))
                .contentType("application/json").content("{\"name\":\"bot\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(keys, mapper);
        when(keys.issue("bot", "admin")).thenReturn("one-time-key");
        mvc.perform(post("/admin/api-keys").with(user("admin").roles("ADMIN")).with(csrf())
                .contentType("application/json").content("{\"name\":\"bot\"}"))
                .andExpect(status().isCreated()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.key").value("one-time-key"));
        mvc.perform(post("/admin/api-keys").with(user("admin").roles("ADMIN")).with(csrf())
                .contentType("application/json").content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest());
        when(mapper.findAll()).thenReturn(List.of(new ApiKeyMapper.KeyInfo(1L, "bot", "admin", null)));
        mvc.perform(get("/admin/api-keys").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].key").doesNotExist())
                .andExpect(jsonPath("$[0].keyHash").doesNotExist());
        mvc.perform(delete("/admin/api-keys/1").with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());
        when(mapper.delete(1)).thenReturn(1);
        mvc.perform(delete("/admin/api-keys/1").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/admin/api-keys/2").with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(status().isNotFound());
    }
}
