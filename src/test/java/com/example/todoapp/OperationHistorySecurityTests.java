package com.example.todoapp;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;

@WebMvcTest(OperationHistoryController.class)
@Import(AuditSecurityConfiguration.class)
@org.springframework.security.test.context.support.WithMockUser
class OperationHistorySecurityTests {
    @MockitoBean OperationHistoryService service;
    @Autowired org.springframework.web.context.WebApplicationContext context;
    @Test void undoRequiresCsrfToken() throws Exception {
        var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(context)
                .apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()).build();
        mvc.perform(post("/api/undo/1")).andExpect(status().isForbidden());
        mvc.perform(post("/api/undo/1").with(csrf().useInvalidToken())).andExpect(status().isForbidden());
        verifyNoInteractions(service);
        mvc.perform(post("/api/undo/1").with(csrf())).andExpect(status().isNoContent());
        verify(service).undo(1L);
    }
}
