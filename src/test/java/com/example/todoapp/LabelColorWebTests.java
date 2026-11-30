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

@WebMvcTest(LabelColorController.class)
@Import(AuditSecurityConfiguration.class)
@org.springframework.security.test.context.support.WithMockUser
class LabelColorWebTests {
    @MockitoBean LabelColorService service;
    @Autowired org.springframework.web.context.WebApplicationContext context;
    private MockMvc mvc() {
        return org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(context)
                .apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()).build();
    }
    @Test void sessionRequiresCsrfAndIgnoresSuppliedIdentity() throws Exception {
        var mvc = mvc();

        mvc.perform(put("/api/label-colors/priority-high")
                .contentType("application/json").content("{\"color\":\"#112233\"}"))
                .andExpect(status().isForbidden());
        when(service.colors()).thenReturn(LabelColorService.DEFAULTS);
        mvc.perform(put("/api/label-colors/priority-high").with(csrf())
                .param("user_id", "bob").contentType("application/json").content("{\"color\":\"#112233\"}"))
                .andExpect(status().isOk());
        verify(service).save("priority-high", "#112233");
        mvc.perform(delete("/api/label-colors/status-done").with(csrf()))
                .andExpect(status().isOk());
        verify(service).reset("status-done");
        mvc.perform(delete("/api/label-colors").with(csrf())).andExpect(status().isOk());
        verify(service).resetAll();
        mvc.perform(get("/settings/label-colors"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("--label-priority-high:#b91c1c;")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("type=\"color\"")));
    }
}
