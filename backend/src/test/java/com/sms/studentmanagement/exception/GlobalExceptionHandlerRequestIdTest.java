package com.sms.studentmanagement.exception;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sms.studentmanagement.security.RequestIdFilter;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

/** QUA-01: ৫০০ error-এর message-এ সেই request id থাকে, তাই লগে খুঁজে পাওয়া যায়। */
class GlobalExceptionHandlerRequestIdTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void genericErrorMentionsRequestId() {
        MDC.put(RequestIdFilter.MDC_KEY, "req-1234-5678");
        try {
            ErrorResponse body = handler.handleGeneric(new RuntimeException("boom")).getBody();

            assertTrue(body != null && body.message().contains("req-1234-5678"),
                    "message-এ রেফারেন্স থাকা উচিত: " + (body == null ? "null" : body.message()));
            assertFalse(body.message().contains("boom"), "ভেতরের exception message ফাঁস হওয়া যাবে না");
        } finally {
            MDC.remove(RequestIdFilter.MDC_KEY);
        }
    }

    @Test
    void genericErrorWithoutRequestIdStillWorks() {
        ErrorResponse body = handler.handleGeneric(new RuntimeException("boom")).getBody();

        assertTrue(body != null && body.message().contains("সার্ভার ত্রুটি"));
    }
}
