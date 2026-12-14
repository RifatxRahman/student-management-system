package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** OPS-01: SQL string literal escape — restore ঠিকভাবে ফিরে আসার ভিত্তি। */
class DatabaseBackupServiceEscapeTest {

    @Test
    void escapesQuoteAndBackslash() {
        assertEquals("রফিক\\'s", DatabaseBackupService.escapeString("রফিক's"));
        assertEquals("a\\\\b", DatabaseBackupService.escapeString("a\\b"));
    }

    @Test
    void escapesControlCharacters() {
        assertEquals("লাইন১\\nলাইন২", DatabaseBackupService.escapeString("লাইন১\nলাইন২"));
        assertEquals("a\\rb\\tc", DatabaseBackupService.escapeString("a\rb\tc"));
        assertEquals("a\\0b", DatabaseBackupService.escapeString("a\0b"));
        assertEquals("a\\Zb", DatabaseBackupService.escapeString("a\u001Ab"));
    }

    @Test
    void keepsPlainTextUnchanged() {
        assertEquals("সাধারণ লেখা ১২৩", DatabaseBackupService.escapeString("সাধারণ লেখা ১২৩"));
    }
}
