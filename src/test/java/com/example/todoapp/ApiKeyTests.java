package com.example.todoapp;

import java.time.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.*;
import org.springframework.security.core.context.SecurityContextHolder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApiKeyTests {
    @Test void issueStoresOnlySha256AndKeysAreUnique() {
        var mapper = mock(ApiKeyMapper.class);
        var service = new ApiKeyService(mapper);
        String first = service.issue("automation", "admin");
        String second = service.issue("automation", "admin");
        assertNotEquals(first, second);
        assertTrue(first.matches("todo_[A-Za-z0-9_-]{43}"));
        var hashes = ArgumentCaptor.forClass(String.class);
        verify(mapper, times(2)).insert(eq("automation"), eq("admin"), hashes.capture());
        assertEquals(ApiKeyService.hash(first), hashes.getAllValues().getFirst());
        assertEquals(64, hashes.getAllValues().getFirst().length());
        when(mapper.findByHash(ApiKeyService.hash(first)))
                .thenReturn(new ApiKeyMapper.KeyInfo(1L, "automation", "admin", null));
        assertEquals("admin", service.authenticate(first).owner());
        assertNull(service.authenticate("invalid"));
        assertNull(service.authenticate(second));
    }

    @Test void limiterEnforcesBoundaryAndResetsAfterOneHour() {
        var instant = new java.util.concurrent.atomic.AtomicReference<>(Instant.EPOCH);
        Clock clock = new Clock() {
            public ZoneId getZone() { return ZoneOffset.UTC; }
            public Clock withZone(ZoneId zone) { return this; }
            public Instant instant() { return instant.get(); }
        };
        var limiter = new ApiKeyRateLimiter(clock);
        for (int i = 0; i < 1000; i++) assertEquals(0, limiter.acquire(1));
        assertEquals(3600, limiter.acquire(1));
        assertEquals(0, limiter.acquire(2));
        instant.set(Instant.EPOCH.plusSeconds(3599));
        assertEquals(1, limiter.acquire(1));
        instant.set(Instant.EPOCH.plusSeconds(3600));
        assertEquals(0, limiter.acquire(1));
    }

    @Test void concurrentRequestsCannotExceedLimit() throws Exception {
        var limiter = new ApiKeyRateLimiter();
        var accepted = new AtomicInteger();
        try (var executor = Executors.newFixedThreadPool(12)) {
            var futures = new java.util.ArrayList<Future<?>>();
            for (int i = 0; i < 2000; i++) futures.add(executor.submit(() -> {
                if (limiter.acquire(1) == 0) accepted.incrementAndGet();
            }));
            for (var future : futures) future.get();
        }
        assertEquals(1000, accepted.get());
    }

    @Test void filterRejectsMissingInvalidAndRevokedKeysAndLimitsValidKey() throws Exception {
        var service = mock(ApiKeyService.class);
        @SuppressWarnings("unchecked") ObjectProvider<ApiKeyService> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(service);
        var filter = new ApiKeyFilter(provider);
        var calls = new AtomicInteger();
        jakarta.servlet.FilterChain chain = (req, res) -> {
            assertEquals("owner", SecurityContextHolder.getContext().getAuthentication().getName());
            assertNull(SecurityContextHolder.getContext().getAuthentication().getCredentials());
            assertTrue(SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                    .noneMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
            calls.incrementAndGet();
        };
        try {
            assertEquals(401, call(filter, null, chain).getStatus());
            assertEquals(401, call(filter, "bad", chain).getStatus());
            when(service.authenticate("valid")).thenReturn(new ApiKeyMapper.KeyInfo(1L, "test", "owner", null));
            for (int i = 0; i < 1000; i++) {
                SecurityContextHolder.clearContext();
                assertEquals(200, call(filter, "valid", chain).getStatus());
            }
            var limited = call(filter, "valid", chain);
            assertEquals(429, limited.getStatus());
            assertNotNull(limited.getHeader("Retry-After"));
            when(service.authenticate("valid")).thenReturn(null);
            assertEquals(401, call(filter, "valid", chain).getStatus());
            assertEquals(1000, calls.get());
        } finally { SecurityContextHolder.clearContext(); }
    }

    private MockHttpServletResponse call(ApiKeyFilter filter, String key, jakarta.servlet.FilterChain chain) throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/todos");
        if (key != null) request.addHeader("X-API-Key", key);
        var response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }
}
