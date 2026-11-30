package com.example.todoapp;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Transactional
class ReviewFixTests {
    @Autowired WebApplicationContext context;
    @Autowired TodoService service;
    @Autowired TodoMapper mapper;
    MockMvc mvc;

    @BeforeEach void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private Todo task() {
        Todo todo = new Todo();
        todo.setTitle("review-fix-" + System.nanoTime());
        todo.setCategory("デザイン");
        todo.setPriority(2);
        todo.setCompleted(false);
        service.create(todo);
        return todo;
    }

    @Test void omittedCompletionPreservesBothStatesAndCompletionDate() throws Exception {
        Todo todo = task();
        for (boolean completed : List.of(false, true)) {
            todo.setCompleted(completed);
            service.update(todo);
            var before = mapper.findById(todo.getId());
            mvc.perform(put("/api/todos/{id}", todo.getId()).with(user("reviewer")).with(csrf())
                    .contentType("application/json")
                    .content("{\"title\":\"edited\",\"category\":\"デザイン\",\"priority\":2}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.completed").value(completed));
            var after = mapper.findById(todo.getId());
            assertEquals("edited", after.getTitle());
            assertEquals(before.getCompletedAt(), after.getCompletedAt());
        }
        mvc.perform(put("/api/todos/{id}", todo.getId()).with(user("reviewer")).with(csrf())
                .contentType("application/json")
                .content("{\"title\":\"edited\",\"category\":\"デザイン\",\"priority\":2,\"completed\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.completed").value(false));
        assertNull(mapper.findById(todo.getId()).getCompletedAt());
    }

    @Test void priorityOutsideRangeIsRejectedBeforePersistenceForApiAndForms() throws Exception {
        Todo todo = task();
        for (int priority : List.of(0, 4, 99)) {
            String json = "{\"title\":\"invalid-priority\",\"category\":\"デザイン\",\"priority\":" + priority + "}";
            mvc.perform(post("/api/todos").with(user("reviewer")).with(csrf())
                    .contentType("application/json").content(json))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("priority"));
            mvc.perform(put("/api/todos/{id}", todo.getId()).with(user("reviewer")).with(csrf())
                    .contentType("application/json").content(json)).andExpect(status().isBadRequest());
            for (String path : List.of("/todos/confirm", "/todos", "/todos/" + todo.getId())) {
                mvc.perform(post(path).with(csrf()).param("title", "invalid-priority")
                        .param("category", "デザイン").param("priority", String.valueOf(priority)))
                        .andExpect(status().isOk()).andExpect(model().attributeHasFieldErrors("todo", "priority"));
            }
        }
        assertEquals(0, mapper.count("invalid-priority", "", true));
        assertEquals(2, mapper.findById(todo.getId()).getPriority());
    }

    @Test void traditionalWritesRejectMissingAndInvalidCsrfTokens() throws Exception {
        Todo todo = task();
        for (String path : List.of("/todos", "/todos/confirm", "/todos/" + todo.getId(),
                "/todos/" + todo.getId() + "/delete", "/todos/" + todo.getId() + "/pin",
                "/todos/bulk-delete", "/todos/bulk-status", "/todo/" + todo.getId() + "/duplicate",
                "/todos/" + todo.getId() + "/subtasks")) {
            mvc.perform(post(path)).andExpect(status().isForbidden());
            mvc.perform(post(path).with(csrf().useInvalidToken())).andExpect(status().isForbidden());
        }
        assertNotNull(mapper.findById(todo.getId()));
        mvc.perform(put("/api/todos/{id}", todo.getId()).with(user("reviewer")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/todos/{id}", todo.getId()).with(user("reviewer")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/todos").with(csrf()).param("title", "csrf-valid-create")
                .param("category", "デザイン").param("priority", "2"))
                .andExpect(status().is3xxRedirection());
        assertEquals(1, mapper.count("csrf-valid-create", "", true));
        mvc.perform(get("/todos/new")).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("name=\"_csrf\"")));
    }

    @Test void favoriteFilterSurvivesPinAndBulkActionsAndIsIncludedInForms() throws Exception {
        Todo todo = task();
        String html = mvc.perform(get("/todos").param("keyword", todo.getTitle()))
                .andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        var page = org.jsoup.Jsoup.parse(html);
        assertEquals(1, page.select("form[action$='/pin'] input[name=favoriteOnly]").size());
        assertEquals(1, page.select("#bulk-delete-form input[name=favoriteOnly]").size());
        for (String path : List.of("/todos/" + todo.getId() + "/pin", "/todos/bulk-status", "/todos/bulk-delete")) {
            var result = mvc.perform(post(path).with(csrf()).param("favoriteOnly", "true")
                    .param("completed", "false").param("ids", todo.getId().toString()))
                    .andExpect(status().is3xxRedirection()).andReturn();
            assertTrue(result.getResponse().getRedirectedUrl().contains("favoriteOnly=true"));
        }
    }
}
