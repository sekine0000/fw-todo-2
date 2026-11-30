package com.example.todoapp;

import java.io.IOException;
import java.time.Instant;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.DelegatingSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

public final class TwoFactorLogin extends OncePerRequestFilter {
    static final String PENDING = TwoFactorLogin.class.getName() + ".pending";
    record Pending(Authentication authentication, long expiresAt) implements java.io.Serializable { }
    static SecurityContextRepository repository() {
        return new DelegatingSecurityContextRepository(new RequestAttributeSecurityContextRepository(),
                new HttpSessionSecurityContextRepository());
    }

    static org.springframework.security.web.authentication.AuthenticationSuccessHandler successHandler(
            ObjectProvider<TwoFactorService> services) {
        var normal = new SavedRequestAwareAuthenticationSuccessHandler();
        normal.setDefaultTargetUrl("/admin/audit-logs");
        return (request, response, authentication) -> {
            var session = request.getSession();
            // The password filter already saved its context. Revoke it before any DB access,
            // so an unavailable database cannot leave a fully authenticated session behind.
            session.setAttribute(PENDING, new Pending(authentication, Instant.now().getEpochSecond() + 300));
            SecurityContextHolder.clearContext();
            var repository = repository();
            repository.saveContext(SecurityContextHolder.createEmptyContext(), request, response);
            TwoFactorService service = services.getIfAvailable();
            if (service != null && service.enabled(authentication.getName())) {
                response.sendRedirect(request.getContextPath() + "/2fa");
            } else {
                session.removeAttribute(PENDING);
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
                repository.saveContext(context, request, response);
                normal.onAuthenticationSuccess(request, response, authentication);
            }
        };
    }
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        var session = request.getSession(false);
        var pending = session == null ? null : (Pending) session.getAttribute(PENDING);
        if (pending != null) {
            String path = request.getRequestURI().substring(request.getContextPath().length());
            if (pending.expiresAt() <= Instant.now().getEpochSecond()) {
                session.invalidate(); SecurityContextHolder.clearContext();
                response.sendRedirect(request.getContextPath() + "/login?expired"); return;
            }
            if (!path.equals("/2fa") && !path.equals("/logout") && !path.equals("/login")
                    && !(request.getMethod().equals("GET") && java.util.Set.of("/css/style.css", "/css/label-colors.css", "/js/theme.js").contains(path))) {
                response.sendRedirect(request.getContextPath() + "/2fa"); return;
            }
        }
        chain.doFilter(request, response);
    }
}
