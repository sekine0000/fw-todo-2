package com.example.todoapp;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;

@WebMvcTest(FavoriteController.class)
@Import(AuditSecurityConfiguration.class)
@org.springframework.security.test.context.support.WithMockUser
class FavoriteSecurityTests {
    @MockitoBean FavoriteService service;
    @Autowired org.springframework.web.context.WebApplicationContext context;
    @Test void sessionRequiresCsrfAndIgnoresSuppliedIdentity() throws Exception {
        MockMvc mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(context)
                .apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()).build();
        mvc.perform(post("/api/todos/1/favorite")).andExpect(status().isForbidden());
        mvc.perform(post("/api/todos/1/favorite").with(csrf().useInvalidToken())).andExpect(status().isForbidden());
        verifyNoInteractions(service);
        when(service.toggle(1L)).thenReturn(true);
        mvc.perform(post("/api/todos/1/favorite").with(csrf()).param("user_id", "bob"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.favorite").value(true));
        verify(service).toggle(1L);
    }
}
