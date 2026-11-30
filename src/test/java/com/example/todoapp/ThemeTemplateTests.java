package com.example.todoapp;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;
import org.springframework.mock.web.MockServletContext;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import static org.junit.jupiter.api.Assertions.*;

class ThemeTemplateTests {
    @Test
    void rendersSharedThemeControlsAndInitializesBeforeStylesheets() throws Exception {
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        var servletContext = new MockServletContext();
        var request = new MockHttpServletRequest(servletContext);
        var exchange = JakartaServletWebApplication.buildApplication(servletContext)
                .buildExchange(request, new MockHttpServletResponse());
        String html = engine.process("fragments/theme", new WebContext(exchange));
        assertTrue(html.indexOf("localStorage.getItem('theme')") < html.indexOf("<link"));
        assertTrue(html.contains("prefers-color-scheme: dark"));
        assertTrue(html.contains("data-theme-toggle"));
        assertTrue(html.contains("aria-pressed=\"false\""));
        assertTrue(html.contains("dark_mode"));
        assertTrue(html.contains("defer"));
        try (var pages = Files.list(Path.of("src/main/resources/templates"))) {
            for (Path page : pages.filter(path -> path.toString().endsWith(".html")).toList()) {
                String source = Files.readString(page);
                assertTrue(source.contains("fragments/theme :: head"), page.toString());
                assertTrue(source.contains("fragments/theme :: toggle"), page.toString());
                assertTrue(source.indexOf("fragments/theme :: head") < source.indexOf("stylesheet"), page.toString());
            }
        }
    }
}