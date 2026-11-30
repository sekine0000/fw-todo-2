package com.example.todoapp;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TodoCompletionController.class)
@Import(AuditSecurityConfiguration.class)
class TodoCompletionTests {
    @Autowired MockMvc mvc;
    @MockitoBean TodoService todos;

    @Test void changesBothWaysAndAcceptsAlreadySavedState() throws Exception {
        var task = new Todo();
        task.setId(1L);
        when(todos.findById(1L)).thenReturn(task);
        for (boolean completed : List.of(true, false)) {
            task.setCompleted(completed);
            mvc.perform(post("/todos/1/completion").with(csrf()).contentType("application/json")
                    .content("{\"completed\":" + completed + "}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.completed").value(completed));
            verify(todos).updateStatusByIds(List.of(1L), completed);
        }
    }

    @Test void explainsParentAggregationAndMissingTasks() throws Exception {
        var task = new Todo();
        task.setCompleted(false);
        when(todos.findById(1L)).thenReturn(task);
        mvc.perform(post("/todos/1/completion").with(csrf()).contentType("application/json")
                .content("{\"completed\":true}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message").exists());
        mvc.perform(post("/todos/99/completion").with(csrf()).contentType("application/json")
                .content("{\"completed\":true}"))
                .andExpect(status().isNotFound());
    }

    @Test void protectsWritesAndRejectsMissingOrInvalidState() throws Exception {
        mvc.perform(post("/todos/1/completion").contentType("application/json")
                .content("{\"completed\":true}"))
                .andExpect(status().isForbidden());
        for (String body : List.of("{}", "{\"completed\":null}", "{\"completed\":\"invalid\"}")) {
            mvc.perform(post("/todos/1/completion").with(csrf()).contentType("application/json").content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(todos);
    }
}
