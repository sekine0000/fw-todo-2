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

@WebMvcTest(SavedSearchController.class)
@Import(AuditSecurityConfiguration.class)
@org.springframework.security.test.context.support.WithMockUser
class SavedSearchWebTests {
    @MockitoBean SavedSearchService service;
    @Autowired org.springframework.web.context.WebApplicationContext context;

    @Test void validatesRequestsAndProtectsWrites() throws Exception {
        var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup(context)
                .apply(org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity()).build();
        String body = """
                {"name":"開発", "conditions":{"keyword":"API", "category":"プログラミング",
                "order":"asc", "showCompleted":true, "favoriteOnly":false, "trash":false}}
                """;
        mvc.perform(post("/api/saved-searches").contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/saved-searches/1/execute")).andExpect(status().isForbidden());
        verifyNoInteractions(service);
        mvc.perform(post("/api/saved-searches").with(csrf()).contentType("application/json").content(body))
                .andExpect(status().isCreated());
        verify(service).save(eq("開発"), eq(new SearchConditions("API", "プログラミング", "asc", true, false, false)));
        mvc.perform(post("/api/saved-searches").with(csrf()).contentType("application/json")
                .content(body.replace("\"asc\"", "\"invalid\""))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/saved-searches").with(csrf()).contentType("application/json")
                .content("{\"name\":\"  \",\"conditions\":null}")).andExpect(status().isBadRequest());
        var conditions = new SearchConditions("API", "", "manual", false, true, true);
        when(service.execute(1)).thenReturn(conditions);
        mvc.perform(post("/api/saved-searches/1/execute").with(csrf()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.keyword").value("API"))
                .andExpect(jsonPath("$.trash").value(true));
        mvc.perform(get("/api/saved-searches")).andExpect(status().isOk());
    }
}
