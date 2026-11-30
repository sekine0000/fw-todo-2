package com.example.todoapp;

import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

class TwoFactorPersistenceTests {
    TotpService totp = new TotpService();
    JdbcTemplate jdbc;
    TwoFactorService service;
    TransactionTemplate transactions;
    String secret;
    @BeforeEach void setup() {
        var ds = new DriverManagerDataSource("jdbc:h2:mem:" + java.util.UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(ds);
        service = new TwoFactorService(jdbc, totp, Base64.getEncoder().encodeToString(new byte[32]));
        transactions = new TransactionTemplate(new DataSourceTransactionManager(ds));
        service.afterPropertiesSet();
        secret = totp.newSecret();
    }
    String code(int drift) { return totp.code(secret, Instant.now().getEpochSecond() + drift * 30L, 6); }
    boolean verify(String code, boolean disable) { return transactions.execute(s -> service.verify("alice", code, disable)); }
    @Test void enrollmentEncryptionReplayAndDisable() {
        assertFalse(service.enabled("alice"));
        assertFalse(service.enable("alice", secret, "invalid"));
        assertTrue(service.enable("alice", secret, code(-1)));
        assertTrue(service.enabled("alice"));
        assertFalse(jdbc.queryForObject("SELECT secret FROM user_two_factor WHERE username = 'alice'", String.class).contains(secret));
        assertFalse(verify(code(-1), false));
        assertTrue(verify(code(0), false));
        assertFalse(verify(code(0), false));
        assertFalse(verify("invalid", true));
        assertTrue(service.enabled("alice"));
        assertTrue(verify(code(1), true));
        assertFalse(service.enabled("alice"));
        assertEquals("", jdbc.queryForObject("SELECT secret FROM user_two_factor WHERE username = 'alice'", String.class));
        assertTrue(service.enable("alice", secret, code(0)));
    }
    @Test void failuresLockAccountAcrossSessions() {
        assertTrue(service.enable("alice", secret, code(-1)));
        for (int i = 0; i < 5; i++) assertFalse(verify("bad", false));
        assertFalse(verify(code(0), false));
        jdbc.update("UPDATE user_two_factor SET locked_until = 0");
        assertTrue(verify(code(0), false));
    }
    @Test void concurrentRequestsCannotReuseTheSameCode() throws Exception {
        assertTrue(service.enable("alice", secret, code(-1)));
        String input = code(0);
        var start = new java.util.concurrent.CountDownLatch(1);
        try (var executor = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            java.util.concurrent.Callable<Boolean> attempt = () -> { start.await(); return verify(input, false); };
            var first = executor.submit(attempt);
            var second = executor.submit(attempt);
            start.countDown();
            assertNotEquals(first.get(5, java.util.concurrent.TimeUnit.SECONDS), second.get(5, java.util.concurrent.TimeUnit.SECONDS));
        }
    }
    @Test void persistedSettingsSurviveServiceRestartAndAreIsolated() {
        assertTrue(service.enable("alice", secret, code(-1)));
        var restarted = new TwoFactorService(jdbc, totp, Base64.getEncoder().encodeToString(new byte[32]));
        restarted.afterPropertiesSet();
        assertTrue(restarted.enabled("alice"));
        assertFalse(restarted.enabled("bob"));
        assertFalse(restarted.enable("alice", totp.newSecret(), code(0)));
    }
    @Test void missingEncryptionKeyDoesNotAllowEnrollment() {
        var unconfigured = new TwoFactorService(jdbc, totp, "");
        assertFalse(unconfigured.configured());
        assertThrows(IllegalStateException.class, () -> unconfigured.enable("alice", secret, code(0)));
        assertFalse(service.enabled("alice"));
    }
}
