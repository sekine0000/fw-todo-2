package com.example.todoapp;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(WebhookController.class)
@Import(AuditSecurityConfiguration.class)
class WebhookWebTests {
    @Autowired MockMvc mvc;
    @MockitoBean WebhookMapper mapper;

    @Test void requiresAdminAndCsrf() throws Exception {
        mvc.perform(get("/admin/webhooks")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/admin/webhooks").with(user("user").roles("USER"))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/webhooks/1/delete").with(user("admin").roles("ADMIN")))
            .andExpect(status().isForbidden());
        verifyNoInteractions(mapper);
    }

    @Test void rendersFormsWithoutExposingSecretAndCanAddDeleteTest() throws Exception {
        var hook = new Webhook(); hook.setId(1L); hook.setUrl("https://example.com/hook");
        hook.setEventType("*"); hook.setSecret("do-not-render-this");
        when(mapper.list()).thenReturn(List.of(hook)); when(mapper.logs()).thenReturn(List.of());
        when(mapper.find(1L)).thenReturn(hook);
        mvc.perform(get("/admin/webhooks").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk()).andExpect(content().string(containsString("name=\"_csrf\"")))
            .andExpect(content().string(not(containsString(hook.getSecret()))));
        mvc.perform(post("/admin/webhooks").with(user("admin").roles("ADMIN")).with(csrf())
            .param("url", hook.getUrl()).param("eventType", "*").param("secret", "key"))
            .andExpect(redirectedUrl("/admin/webhooks"));
        verify(mapper).insert(any(Webhook.class));
        mvc.perform(post("/admin/webhooks/1/test").with(user("admin").roles("ADMIN")).with(csrf()))
            .andExpect(redirectedUrl("/admin/webhooks")).andExpect(flash().attributeExists("message"));
        mvc.perform(post("/admin/webhooks/1/delete").with(user("admin").roles("ADMIN")).with(csrf()))
            .andExpect(redirectedUrl("/admin/webhooks"));
        verify(mapper).delete(1L);
    }

    @Test void rejectsInvalidUrlAndEvent() throws Exception {
        for (String url : List.of("file:///etc/passwd", "https://user:pass@example.com/hook", "bad")) {
            mvc.perform(post("/admin/webhooks").with(user("admin").roles("ADMIN")).with(csrf())
                .param("url", url).param("eventType", "*").param("secret", "key"))
                .andExpect(redirectedUrl("/admin/webhooks")).andExpect(flash().attributeExists("error"));
        }
        mvc.perform(post("/admin/webhooks").with(user("admin").roles("ADMIN")).with(csrf())
            .param("url", "https://example.com").param("eventType", "unknown").param("secret", "key"))
            .andExpect(flash().attributeExists("error"));
        verify(mapper, never()).insert(any());
    }
}
