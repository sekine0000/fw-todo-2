package com.example.todoapp;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@DependsOnDatabaseInitialization
public class TwoFactorService implements InitializingBean {
    private final JdbcTemplate jdbc;
    private final TotpService totp;
    private final String encryptionKey;
    public TwoFactorService(JdbcTemplate jdbc, TotpService totp,
            @Value("${app.two-factor.encryption-key:}") String encryptionKey) {
        this.jdbc = jdbc; this.totp = totp; this.encryptionKey = encryptionKey;
    }
    @Override public void afterPropertiesSet() {
        jdbc.execute("CREATE TABLE IF NOT EXISTS user_two_factor (username VARCHAR(191) PRIMARY KEY, "
                + "secret VARCHAR(255) NOT NULL, enabled BOOLEAN NOT NULL DEFAULT FALSE, "
                + "last_step BIGINT NOT NULL DEFAULT -1, failures INT NOT NULL DEFAULT 0, locked_until BIGINT NOT NULL DEFAULT 0)");
    }
    public boolean enabled(String username) {
        return Boolean.TRUE.equals(jdbc.query("SELECT enabled FROM user_two_factor WHERE username = ?",
                rs -> rs.next() && rs.getBoolean(1), username));
    }
    public boolean configured() {
        try { return Base64.getDecoder().decode(encryptionKey).length == 32; }
        catch (IllegalArgumentException e) { return false; }
    }
    public boolean enable(String username, String secret, String code) {
        long step = totp.matchingStep(secret, code);
        if (step < 0 || enabled(username)) return false;
        String encrypted = encrypt(secret);
        // Keep the row when disabled so account-wide throttling survives setup and login sessions.
        jdbc.update("INSERT INTO user_two_factor (username, secret) SELECT ?, '' WHERE NOT EXISTS "
                + "(SELECT 1 FROM user_two_factor WHERE username = ?)", username, username);
        return jdbc.update("UPDATE user_two_factor SET secret = ?, enabled = TRUE, last_step = ?, failures = 0, locked_until = 0 "
                + "WHERE username = ? AND enabled = FALSE", encrypted, step, username) == 1;
    }
    @Transactional
    public boolean verify(String username, String code, boolean disable) {
        return jdbc.query("SELECT secret, last_step, failures, locked_until FROM user_two_factor "
                + "WHERE username = ? AND enabled = TRUE FOR UPDATE", rs -> {
            if (!rs.next()) return false;
            long now = Instant.now().getEpochSecond();
            if (rs.getLong("locked_until") > now) return false;
            long step = totp.matchingStep(decrypt(rs.getString("secret")), code);
            if (step < 0 || step <= rs.getLong("last_step")) {
                int failures = rs.getInt("failures") + 1;
                jdbc.update("UPDATE user_two_factor SET failures = ?, locked_until = ? WHERE username = ?",
                        failures >= 5 ? 0 : failures, failures >= 5 ? now + 300 : 0, username);
                return false;
            }
            jdbc.update("UPDATE user_two_factor SET last_step = ?, failures = 0, locked_until = 0, "
                    + "enabled = ?, secret = ? WHERE username = ?", step, !disable,
                    disable ? "" : rs.getString("secret"), username);
            return true;
        }, username);
    }
    private String encrypt(String secret) {
        byte[] iv = new byte[12]; new SecureRandom().nextBytes(iv);
        byte[] cipher = crypt(Cipher.ENCRYPT_MODE, secret.getBytes(StandardCharsets.US_ASCII), iv);
        return Base64.getEncoder().encodeToString(iv) + "." + Base64.getEncoder().encodeToString(cipher);
    }
    private String decrypt(String encrypted) {
        String[] parts = encrypted.split("\\.");
        return new String(crypt(Cipher.DECRYPT_MODE, Base64.getDecoder().decode(parts[1]),
                Base64.getDecoder().decode(parts[0])), StandardCharsets.US_ASCII);
    }
    private byte[] crypt(int mode, byte[] bytes, byte[] iv) {
        if (!configured()) throw new IllegalStateException("Set TWO_FACTOR_ENCRYPTION_KEY to a Base64-encoded 32-byte key");
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(mode, new SecretKeySpec(Base64.getDecoder().decode(encryptionKey), "AES"), new GCMParameterSpec(128, iv));
            return cipher.doFinal(bytes);
        } catch (java.security.GeneralSecurityException e) { throw new IllegalStateException("Cannot access 2FA secret", e); }
    }
}
