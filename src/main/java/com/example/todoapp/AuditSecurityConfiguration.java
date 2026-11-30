package com.example.todoapp;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
@org.springframework.transaction.annotation.EnableTransactionManagement(order = Integer.MAX_VALUE - 1)
public class AuditSecurityConfiguration {
    @Bean
    @org.springframework.core.annotation.Order(1)
    SecurityFilterChain auditSecurity(HttpSecurity http,
            org.springframework.beans.factory.ObjectProvider<TwoFactorService> twoFactor) throws Exception {
        // Scope security to the new administration area; existing app routes retain their behavior.
        return http.securityMatcher("/admin/**", "/login", "/logout", "/2fa", "/settings/2fa", "/settings/2fa/**")
                .addFilterBefore(new TwoFactorLogin(), org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth.requestMatchers("/login", "/2fa").permitAll()
                        .requestMatchers("/settings/2fa", "/settings/2fa/**").authenticated()
                        .anyRequest().hasRole("ADMIN"))
                .formLogin(form -> form.successHandler(TwoFactorLogin.successHandler(twoFactor)))
                .build();
    }

    @Bean
    @org.springframework.core.annotation.Order(2)
    SecurityFilterChain applicationSecurity(HttpSecurity http,
            org.springframework.beans.factory.ObjectProvider<ApiKeyService> apiKeys) throws Exception {
        // REST APIs accept API keys or a login session; MCP keeps its existing behavior.
        return http.addFilterBefore(new ApiKeyFilter(apiKeys), org.springframework.security.web.csrf.CsrfFilter.class)
                .addFilterBefore(new TwoFactorLogin(), org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(auth -> auth.requestMatchers("/share/**").permitAll()
                        .requestMatchers("/todos/*/shares", "/todos/*/shares/**").permitAll()

                        .anyRequest().permitAll())
                .exceptionHandling(errors -> errors.authenticationEntryPoint(
                        new org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint("/login")))
                .csrf(csrf -> csrf.ignoringRequestMatchers(request -> Boolean.TRUE.equals(request.getAttribute(ApiKeyFilter.AUTHENTICATED)))
                        .requireCsrfProtectionMatcher(request ->
                        (request.getRequestURI().substring(request.getContextPath().length()).startsWith("/ui-api/")
                                && !java.util.Set.of("GET", "HEAD", "OPTIONS", "TRACE").contains(request.getMethod())) ||
                        ("POST".equals(request.getMethod())
                                && request.getRequestURI().substring(request.getContextPath().length())
                                        .matches("/todos/[^/]+/completion")) ||
                        ("POST".equals(request.getMethod())
                                && request.getRequestURI().substring(request.getContextPath().length())
                                        .matches("/api/saved-searches(?:/.*)?")) ||
                        (("PUT".equals(request.getMethod()) || "DELETE".equals(request.getMethod()))
                          && request.getRequestURI().substring(request.getContextPath().length()).matches("/api/label-colors(?:/.*)?")) ||
                        ("POST".equals(request.getMethod())
                                && request.getRequestURI().substring(request.getContextPath().length()).startsWith("/api/undo/"))
                        ||
                        ("POST".equals(request.getMethod())
                                && request.getRequestURI().substring(request.getContextPath().length())
                                        .matches("/api/todos/[^/]+/favorite"))
                        || ("POST".equals(request.getMethod())
                                && request.getRequestURI().substring(request.getContextPath().length())
                                        .matches("/todos/[^/]+/shares(?:/.*)?"))
                        || ("POST".equals(request.getMethod())
                                && (request.getContextPath() + "/api/todo").equals(request.getRequestURI()))
                        || ("PATCH".equals(request.getMethod())
                                && request.getRequestURI().substring(request.getContextPath().length())
                                        .matches("/api/todos/[^/]+/status"))))
                .build();
    }
}
