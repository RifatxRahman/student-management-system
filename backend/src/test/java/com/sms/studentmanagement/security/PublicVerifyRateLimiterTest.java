package com.sms.studentmanagement.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sms.studentmanagement.exception.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class PublicVerifyRateLimiterTest {

    PublicVerifyRateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter = new PublicVerifyRateLimiter();
    }

    @Test
    void allowsRequestsUnderTheIpLimit() {
        for (int i = 0; i < PublicVerifyRateLimiter.MAX_REQUESTS_PER_IP; i++) {
            int index = i;
            assertDoesNotThrow(() -> rateLimiter.check("203.0.113.7", "VER-AAAA" + index));
        }
    }

    @Test
    void blocksRequestsAboveTheIpLimit() {
        for (int i = 0; i < PublicVerifyRateLimiter.MAX_REQUESTS_PER_IP; i++) {
            rateLimiter.check("203.0.113.8", "VER-BBBB" + i);
        }

        ApiException ex = assertThrows(ApiException.class,
                () -> rateLimiter.check("203.0.113.8", "VER-BBBB-X"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatus());
    }

    @Test
    void blocksRepeatedAttemptsOnTheSameCodeFromDifferentIps() {
        String code = "VER-CCCC1234";
        for (int i = 0; i < PublicVerifyRateLimiter.MAX_REQUESTS_PER_CODE; i++) {
            rateLimiter.check("198.51.100." + i, code);
        }

        ApiException ex = assertThrows(ApiException.class,
                () -> rateLimiter.check("198.51.100.200", code));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ex.getStatus());
    }

    @Test
    void codeLimitIgnoresCaseAndSurroundingSpaces() {
        for (int i = 0; i < PublicVerifyRateLimiter.MAX_REQUESTS_PER_CODE; i++) {
            rateLimiter.check("198.51.101." + i, "VER-DDDD1234");
        }

        assertThrows(ApiException.class, () -> rateLimiter.check("198.51.101.200", "  ver-dddd1234  "));
    }

    @Test
    void separateIpsHaveSeparateBudgets() {
        for (int i = 0; i < PublicVerifyRateLimiter.MAX_REQUESTS_PER_IP; i++) {
            rateLimiter.check("192.0.2.10", "VER-EEEE" + i);
        }
        assertThrows(ApiException.class, () -> rateLimiter.check("192.0.2.10", "VER-EEEE-X"));

        assertDoesNotThrow(() -> rateLimiter.check("192.0.2.11", "VER-FFFF1"));
    }

    @Test
    void resetClearsAllWindows() {
        for (int i = 0; i < PublicVerifyRateLimiter.MAX_REQUESTS_PER_IP; i++) {
            rateLimiter.check("192.0.2.20", "VER-GGGG" + i);
        }
        assertThrows(ApiException.class, () -> rateLimiter.check("192.0.2.20", "VER-GGGG-X"));

        rateLimiter.reset();
        assertDoesNotThrow(() -> rateLimiter.check("192.0.2.20", "VER-GGGG-X"));
    }

    @Test
    void blankIpDoesNotBreakTheLimiter() {
        assertDoesNotThrow(() -> rateLimiter.check(null, "VER-HHHH1234"));
        assertDoesNotThrow(() -> rateLimiter.check("   ", "VER-HHHH1234"));
    }
}
