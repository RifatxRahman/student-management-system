package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sms.studentmanagement.exception.ApiException;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    @Test
    void acceptsStrongPassword() {
        assertDoesNotThrow(() -> PasswordPolicy.validate("StrongPass123", "admin"));
    }

    @Test
    void rejectsNineCharacterPassword() {
        // QUA-03: সর্বনিম্ন দৈর্ঘ্য এখন ১০, তাই পুরনো ৯ অক্ষরের পাসওয়ার্ড আর চলবে না
        assertThrows(ApiException.class, () -> PasswordPolicy.validate("Strong123", "admin"));
    }

    @Test
    void rejectsCommonPasswordFromBlocklist() {
        assertThrows(ApiException.class, () -> PasswordPolicy.validate("password123", "admin"));
        assertThrows(ApiException.class, () -> PasswordPolicy.validate("Qwerty12345", "admin"));
    }

    @Test
    void rejectsShortPassword() {
        assertThrows(ApiException.class, () -> PasswordPolicy.validate("Ab1", "admin"));
    }

    @Test
    void rejectsPasswordWithoutDigit() {
        assertThrows(ApiException.class, () -> PasswordPolicy.validate("OnlyLetters", "admin"));
    }

    @Test
    void rejectsPasswordWithoutLetter() {
        assertThrows(ApiException.class, () -> PasswordPolicy.validate("1234567890", "admin"));
    }

    @Test
    void rejectsPasswordSameAsUsername() {
        assertThrows(ApiException.class, () -> PasswordPolicy.validate("teacher123", "TEACHER123"));
    }

    @Test
    void rejectsTooLongPassword() {
        assertThrows(ApiException.class, () -> PasswordPolicy.validate("a1".repeat(40), "admin"));
    }
}