package com.example.todoapp;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

/** RFC 6238: SHA-1, six digits, 30-second periods, allowing one period of clock drift. */
@Service
public class TotpService {
    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    public String newSecret() {
        byte[] bytes = new byte[20];
        new SecureRandom().nextBytes(bytes);
        StringBuilder result = new StringBuilder();
        int buffer = 0, bits = 0;
        for (byte value : bytes) {
            buffer = (buffer << 8) | (value & 255);
            bits += 8;
            while (bits >= 5) { bits -= 5; result.append(ALPHABET.charAt((buffer >>> bits) & 31)); }
        }
        return result.toString();
    }
    public String code(String secret, long epochSeconds, int digits) {
        if (digits != 6 && digits != 8) throw new IllegalArgumentException("Unsupported digits");
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(decode(secret), "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(epochSeconds / 30).array());
            int offset = hash[hash.length - 1] & 15;
            int binary = ByteBuffer.wrap(hash, offset, 4).getInt() & 0x7fffffff;
            return String.format(java.util.Locale.ROOT, "%0" + digits + "d", binary % (digits == 6 ? 1_000_000 : 100_000_000));
        } catch (java.security.GeneralSecurityException e) { throw new IllegalStateException("TOTP unavailable", e); }
    }
    public long matchingStep(String secret, String input) {
        return matchingStep(secret, input, Instant.now().getEpochSecond());
    }
    long matchingStep(String secret, String input, long seconds) {
        if (input == null || !input.matches("[0-9]{6}")) return -1;
        long current = seconds / 30;
        for (long step = current + 1; step >= current - 1 && step >= 0; step--) {
            if (MessageDigest.isEqual(code(secret, step * 30, 6).getBytes(StandardCharsets.US_ASCII),
                    input.getBytes(StandardCharsets.US_ASCII))) return step;
        }
        return -1;
    }
    private byte[] decode(String value) {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        int buffer = 0, bits = 0;
        for (char character : value.toCharArray()) {
            int index = ALPHABET.indexOf(character);
            if (index < 0) throw new IllegalArgumentException("Invalid Base32 secret");
            buffer = (buffer << 5) | index; bits += 5;
            if (bits >= 8) { bits -= 8; bytes.write((buffer >>> bits) & 255); }
        }
        return bytes.toByteArray();
    }
}
