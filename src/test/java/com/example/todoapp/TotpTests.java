package com.example.todoapp;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TotpTests {
    private final TotpService totp = new TotpService();
    private static final String SECRET = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";
    @Test void rfc6238Sha1Vectors() {
        long[] times = {59, 1111111109L, 1111111111L, 1234567890L, 2000000000L, 20000000000L};
        String[] codes = {"94287082", "07081804", "14050471", "89005924", "69279037", "65353130"};
        for (int i = 0; i < times.length; i++) assertEquals(codes[i], totp.code(SECRET, times[i], 8));
    }
    @Test void sixDigitsDriftAndInvalidInput() {
        assertEquals("287082", totp.code(SECRET, 59, 6));
        String code = totp.code(SECRET, 3000, 6);
        assertEquals(100, totp.matchingStep(SECRET, code, 2970));
        assertEquals(100, totp.matchingStep(SECRET, code, 3030));
        assertEquals(-1, totp.matchingStep(SECRET, code, 3060));
        for (String invalid : new String[]{"", "12345", "1234567", "１２３４５６", " 123456", "abcdef"}) {
            assertEquals(-1, totp.matchingStep(SECRET, invalid, 3000));
        }
        assertEquals(-1, totp.matchingStep(SECRET, null, 3000));
    }
    @Test void independent160BitBase32Secrets() {
        String first = totp.newSecret();
        assertTrue(first.matches("[A-Z2-7]{32}"));
        assertNotEquals(first, totp.newSecret());
    }
}
