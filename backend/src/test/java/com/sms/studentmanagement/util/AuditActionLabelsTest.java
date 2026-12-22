package com.sms.studentmanagement.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class AuditActionLabelsTest {

    @Test
    void knownActionReturnsBanglaLabel() {
        assertEquals("লগইন সফল", AuditActionLabels.label("AUTH_LOGIN_SUCCESS"));
        assertEquals("শিক্ষার্থী তৈরি", AuditActionLabels.label("STUDENT_CREATED"));
    }

    @Test
    void unknownActionFallsBackToCodeAndNullBecomesEmpty() {
        assertEquals("CUSTOM_ACTION", AuditActionLabels.label("CUSTOM_ACTION"));
        assertEquals("", AuditActionLabels.label(null));
    }
}
