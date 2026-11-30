package com.example.todoapp;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TaskShareController.class)
@Import({AuditSecurityConfiguration.class, MarkdownMemo.class})
class TaskShareWebTests {
    @Autowired MockMvc mvc;
    @MockitoBean TaskShareService service;

    @Test void anonymousCanReadButCannotMutateSharedTask() throws Exception {
        var todo = new Todo();
        todo.setTitle("Shared task");
        todo.setDetail("<p>A &amp; B</p>");
        todo.setMemo("**hello** <script>alert(1)</script>");
        when(service.view("token")).thenReturn(todo);
        mvc.perform(get("/share/token"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().string(containsString("property=\"og:title\" content=\"Shared task\"")))
                .andExpect(content().string(containsString("property=\"og:description\" content=\"A &amp; B\"")))
                .andExpect(content().string(containsString("content=\"http://localhost/share/token\"")))
                .andExpect(content().string(containsString("content=\"http://localhost/images/task-share.png\"")))
                .andExpect(content().string(containsString("<strong>hello</strong>")))
                .andExpect(content().string(not(containsString("<form"))))
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))));
        mvc.perform(post("/share/token").with(csrf())).andExpect(status().isMethodNotAllowed());
    }

    @Test void anonymousCanManageSharesWithCsrf() throws Exception {
        mvc.perform(post("/todos/1/shares/permalink")).andExpect(status().isForbidden());
        mvc.perform(post("/todos/1/shares").param("duration", "1h"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
        mvc.perform(post("/todos/1/shares/permalink").with(csrf()))
                .andExpect(redirectedUrl("/todos/1/shares"));
        verify(service).createPermalink(1L);
        mvc.perform(post("/todos/1/shares").with(csrf()).param("duration", "1h"))
                .andExpect(redirectedUrl("/todos/1/shares"));
        verify(service).create(1L, "1h", "anonymous");
        var todo = new Todo(); todo.setId(1L);
        when(service.task(1L)).thenReturn(todo);
        when(service.permalink(1L)).thenReturn("550e8400-e29b-41d4-a716-446655440001");
        when(service.list(1L)).thenReturn(List.of(new TaskShareMapper.Share(
                "550e8400-e29b-41d4-a716-446655440000", 1L, "admin", java.time.LocalDateTime.now().plusHours(1))));
        mvc.perform(get("/todos/1/shares"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/share/550e8400-e29b-41d4-a716-446655440001")))
                .andExpect(content().string(containsString("/share/550e8400-e29b-41d4-a716-446655440000")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
        mvc.perform(post("/todos/1/shares/token/revoke").with(csrf()))
                .andExpect(redirectedUrl("/todos/1/shares"));
        verify(service).revoke(1L, "token");
    }
}
