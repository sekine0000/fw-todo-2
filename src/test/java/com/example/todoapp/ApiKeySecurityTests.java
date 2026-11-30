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
        com.example.todoapp.api.WeatherApiController.class,
        com.example.todoapp.api.DateParseController.class, LabelColorController.class,
        SavedSearchController.class, KanbanController.class, OperationHistoryController.class,
        ReminderController.class, DashboardController.class,
        com.example.todoapp.api.TaskDependencyController.class})
@Import(AuditSecurityConfiguration.class)
class ApiKeySecurityTests {
    @Autowired MockMvc mvc;
    @MockitoBean ApiKeyService keys;
    @MockitoBean ApiKeyMapper mapper;
    @MockitoBean FavoriteService favorites;
    @MockitoBean FavoriteMapper favoriteMapper;
    @MockitoBean ProgressMapper progress;
    @MockitoBean TodoService todos;
    @MockitoBean com.example.todoapp.api.HolidayClient holidays;
    @MockitoBean com.example.todoapp.api.WeatherClient weather;
    @MockitoBean SmartDateParser dateParser;
    @MockitoBean LabelColorService colors;
    @MockitoBean SavedSearchService searches;
    @MockitoBean KanbanService kanban;
    @MockitoBean OperationHistoryService history;
    @MockitoBean ReminderMapper reminders;
    @MockitoBean DashboardService dashboard;
    @MockitoBean TaskDependencyService dependencies;

    @Test void publicScreenReadsWorkWhileExternalApiStillRequiresAuthentication() throws Exception {
        when(dateParser.parse("")).thenThrow(new IllegalArgumentException("日付を入力してください"));
        for (String path : List.of("/ui-api/saved-searches", "/ui-api/todos/reminders",
                "/ui-api/dashboard/categories", "/ui-api/dashboard/priorities",
                "/ui-api/todos/1/dependencies", "/ui-api/todos.csv")) {
            mvc.perform(get(path)).andExpect(status().isOk());
            mvc.perform(get(path.replace("/ui-api/", "/api/"))).andExpect(status().isUnauthorized());
        }
        mvc.perform(get("/ui-api/date/parse").param("input", ""))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/date/parse").param("input", ""))
                .andExpect(status().isUnauthorized());
    }

    @Test void publicScreenWritesRequireCsrfAndWorkWithToken() throws Exception {
        for (String path : List.of("/ui-api/todos/1/favorite", "/ui-api/undo/1")) {
            mvc.perform(post(path)).andExpect(status().isForbidden());
            mvc.perform(post(path).with(csrf())).andExpect(status().is2xxSuccessful());
        }
        mvc.perform(post("/ui-api/todo").contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/ui-api/todo").with(csrf()).contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/ui-api/todo/reorder").contentType("application/json").content("{\"ids\":[1]}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/ui-api/todo/reorder").with(csrf()).contentType("application/json").content("{\"ids\":[1]}"))
                .andExpect(status().isNoContent());
        mvc.perform(patch("/ui-api/todos/1/status").contentType("application/json").content("{\"status\":\"DONE\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/ui-api/todos/1/status").with(csrf()).contentType("application/json").content("{\"status\":\"DONE\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/ui-api/label-colors")).andExpect(status().isForbidden());
        mvc.perform(delete("/ui-api/label-colors").with(csrf())).andExpect(status().isOk());
        mvc.perform(post("/ui-api/todos/1/dependencies").with(csrf()).contentType("application/json")
                .content("{\"prerequisiteId\":2}"))
                .andExpect(status().isNoContent());
        verify(dependencies).add(1L, 2L);
    }

    @Test void csvRespectsFavoritesAndKeepsTrashIndependent() throws Exception {
        var favorite = new Todo(); favorite.setId(1L); favorite.setTitle("favorite-task");
        var other = new Todo(); other.setId(2L); other.setTitle("other-task");
        when(favoriteMapper.ids()).thenReturn(List.of(1L));
        when(todos.searchCsv("", "", "asc", false, false)).thenReturn(List.of(favorite, other));
        when(todos.searchCsv("", "", "asc", false, true)).thenReturn(List.of(favorite, other));
        for (String path : List.of("/ui-api/todos.csv", "/api/todos.csv")) {
            mvc.perform(get(path).with(user("owner")).param("favoriteOnly", "true"))
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("favorite-task")))
                    .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("other-task"))));
        }
        mvc.perform(get("/ui-api/todos.csv"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("other-task")));
        mvc.perform(get("/ui-api/todos.csv").param("favoriteOnly", "true").param("trash", "1"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("other-task")));
    }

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
        mvc.perform(post("/calendar/todos").with(csrf())).andExpect(status().isMethodNotAllowed());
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
        mvc.perform(put("/api/todo/reorder").header("X-API-Key", "valid")
                .contentType("application/json").content("{\"ids\":[1]}"))
                .andExpect(status().isNoContent());
        mvc.perform(put("/api/todo/reorder").with(user("owner"))
                .contentType("application/json").content("{\"ids\":[1]}"))
                .andExpect(status().isForbidden());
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
