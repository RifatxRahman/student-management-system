package com.sms.studentmanagement.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

/**
 * SEC-04 regression guard: অপ্রত্যাশিত exception-এর class নাম বা ভেতরের
 * message ক্লায়েন্টের কাছে যাবে না; শুধু একটি সাধারণ বার্তা যাবে।
 */
class GlobalExceptionHandlerTest {

    @Test
    void genericErrorHidesExceptionTypeAndInternalMessage() {
        GlobalExceptionHandler handler = new GlobalExceptionHandler();
        RuntimeException leaky = new RuntimeException(
                "SQL: select * from users where password_hash = 'abc'");

        ResponseEntity<ErrorResponse> response = handler.handleGeneric(leaky);

        assertEquals(500, response.getStatusCode().value());
        ErrorResponse body = response.getBody();
        assertNotNull(body);
        assertEquals("সার্ভার ত্রুটি। একটু পরে আবার চেষ্টা করুন।", body.message());
        assertFalse(body.message().contains("RuntimeException"));
        assertFalse(body.message().contains("password_hash"));
        assertFalse(body.message().contains("SQL"));
    }
}
