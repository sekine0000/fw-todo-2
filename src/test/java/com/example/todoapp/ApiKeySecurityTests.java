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
        com.example.todoapp.api.ProgressController.class, TodoSseController.class})
@Import(AuditSecurityConfiguration.class)
class ApiKeySecurityTests {
    @Autowired MockMvc mvc;
    @MockitoBean ApiKeyService keys;
    @MockitoBean ApiKeyMapper mapper;
    @MockitoBean FavoriteService favorites;
    @MockitoBean ProgressMapper progress;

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
