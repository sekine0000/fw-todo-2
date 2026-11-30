package com.example.todoapp;

import java.io.IOException;
import java.util.List;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public final class ApiKeyFilter extends OncePerRequestFilter {
    static final String AUTHENTICATED = ApiKeyFilter.class.getName() + ".authenticated";
    private final ObjectProvider<ApiKeyService> services;
    private final ApiKeyRateLimiter limiter = new ApiKeyRateLimiter();

    public ApiKeyFilter(ObjectProvider<ApiKeyService> services) { this.services = services; }

    @Override protected boolean shouldNotFilter(HttpServletRequest request) {
        var session = request.getSession(false);
        // Let the existing two-factor gate handle sessions awaiting verification.
        if (session != null && session.getAttribute(TwoFactorLogin.PENDING) != null) return true;
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !path.equals("/api") && !path.startsWith("/api/");
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        String raw = request.getHeader("X-API-Key");
        if (raw == null) {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
                chain.doFilter(request, response); return;
            }
            reject(response, 401, "API key required"); return;
        }
        var service = services.getIfAvailable();
        var key = service == null ? null : service.authenticate(raw);
        if (key == null) { reject(response, 401, "Invalid API key"); return; }
        long retry = limiter.acquire(key.id());
        if (retry > 0) {
            response.setHeader("Retry-After", Long.toString(retry));
            reject(response, 429, "Rate limit exceeded"); return;
        }
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                key.owner(), null, List.of(new SimpleGrantedAuthority("ROLE_API"))));
        SecurityContextHolder.setContext(context);
        request.setAttribute(AUTHENTICATED, true);
        chain.doFilter(request, response);
    }

    private void reject(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
