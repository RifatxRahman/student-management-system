package com.sms.studentmanagement.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sms.studentmanagement.exception.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class TemporaryPasswordStoreTest {

    TemporaryPasswordStore store;

    @BeforeEach
    void setUp() {
        store = new TemporaryPasswordStore();
    }

    @Test
    void issuedTokenRevealsPasswordOnlyOnce() {
        String token = store.issue("Temp@12345");

        assertEquals("Temp@12345", store.consume(token));

        ApiException ex = assertThrows(ApiException.class, () -> store.consume(token));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatus());
    }

    @Test
    void eachIssueCreatesADifferentToken() {
        String first = store.issue("Temp@11111");
        String second = store.issue("Temp@22222");

        assertNotEquals(first, second);
        assertTrue(first.length() >= 20);
    }

    @Test
    void unknownOrBlankTokenIsRejected() {
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ApiException.class, () -> store.consume("no-such-token")).getStatus());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ApiException.class, () -> store.consume("   ")).getStatus());
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ApiException.class, () -> store.consume(null)).getStatus());
    }

    @Test
    void clearRemovesAllTokens() {
        String token = store.issue("Temp@33333");
        store.clear();

        assertThrows(ApiException.class, () -> store.consume(token));
    }

    @Test
    void ttlIsTwoMinutes() {
        assertEquals(120, TemporaryPasswordStore.ttlSeconds());
    }
}
