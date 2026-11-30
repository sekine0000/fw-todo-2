package com.example.todoapp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({HomeController.class, SubtaskController.class})
@Import({MarkdownMemo.class, AuditSecurityConfiguration.class})
class MarkdownMemoWebTests {
    @Autowired MockMvc mvc;
    @MockitoBean TodoService service;
    @MockitoBean FavoriteMapper favorites;

    @Test void rendersEditorWithLocalLibraries() throws Exception {
        mvc.perform(get("/todos/new"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-memo-editor")))
                .andExpect(content().string(containsString("name=\"memo\"")))
                .andExpect(content().string(containsString("/vendor/marked-18.3.0.js")))
                .andExpect(content().string(containsString("/vendor/purify-3.5.0.min.js")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/todos/confirm", "/todos/1/confirm"})
    void richDescriptionConfirmationSanitizesMarkup(String path) throws Exception {
        mvc.perform(post(path).with(csrf()).param("title", "Task").param("category", "デザイン")
                        .param("priority", "2").param("detail", "<h2>説明</h2><script>attack()</script>"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<h2>説明</h2>")))
                .andExpect(content().string(not(containsString("<script>attack()</script>"))))
                .andExpect(content().string(containsString("name=\"detail\"")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/todos/confirm", "/todos/1/confirm"})
    void confirmsSanitizedHtmlAndPreservesEscapedSource(String path) throws Exception {
        mvc.perform(post(path).with(csrf()).param("title", "Task").param("category", "デザイン")
                        .param("priority", "2").param("memo", "**hello**\n<script>alert(1)</script>"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<strong>hello</strong>")))
                .andExpect(content().string(containsString("&lt;script&gt;")))
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))))
                .andExpect(content().string(containsString("name=\"memo\"")));
        verifyNoInteractions(service);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/todos/confirm", "/todos/1/confirm", "/todos", "/todos/1"})
    void rejectsOversizedMemoEvenWhenConfirmationIsBypassed(String path) throws Exception {
        mvc.perform(post(path).with(csrf()).param("title", "Task").param("category", "デザイン")
                        .param("priority", "2").param("memo", "x".repeat(16001)))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("todo", "memo"));
        verifyNoInteractions(service);
    }

    @Test void savesMarkdownSourceWithoutRenderingIt() throws Exception {
        mvc.perform(post("/todos").with(csrf()).param("title", "Task").param("category", "デザイン")
                        .param("priority", "2").param("memo", "**保存**\n- 項目"))
                .andExpect(status().is3xxRedirection());
        verify(service).create(argThat(todo -> "**保存**\n- 項目".equals(todo.getMemo())));
    }

    @Test void reloadsMarkdownForEditing() throws Exception {
        Todo todo = new Todo();
        todo.setId(1L);
        todo.setMemo("**編集**\n</textarea><script>alert(1)</script>");
        when(service.findById(1L)).thenReturn(todo);
        mvc.perform(get("/todos/1/edit"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("**編集**")))
                .andExpect(content().string(containsString("&lt;/textarea&gt;")))
                .andExpect(content().string(not(containsString("<script>alert(1)</script>"))));
    }

    @Test void detailRendersSanitizedSavedMarkdown() throws Exception {
        Todo todo = new Todo();
        todo.setId(1L);
        todo.setCompleted(false);
        todo.setMemo("**詳細**\n\n<img src=x onerror=alert(1)>");
        todo.setDetail("<h2>説明</h2><script>attack()</script>");
        when(service.findById(1L)).thenReturn(todo);
        when(service.subtasks(1L)).thenReturn(java.util.List.of());
        mvc.perform(get("/todos/1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<strong>詳細</strong>")))
                .andExpect(content().string(containsString("<h2>説明</h2>")))
                .andExpect(content().string(not(containsString("<script>attack()</script>"))))
                .andExpect(content().string(not(containsString("onerror"))));
    }
}
