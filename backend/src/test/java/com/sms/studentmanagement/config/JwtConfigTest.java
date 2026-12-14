package com.sms.studentmanagement.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;

/**
 * SEC-01 regression guard: খালি বা ছোট JWT secret দিয়ে অ্যাপ চালু হতে পারবে না।
 * আগে compose/.env.example-এ fixed public secret ছিল, তাই চুরি করা key দিয়ে
 * token forge করা যেত। এখন secret না দিলে startup-এই fail হবে।
 */
class JwtConfigTest {

    @Test
    void emptySecretIsRejected() {
        AppProperties.Security security = new AppProperties.Security("", 15, 7, false, 5, 15);
        AppProperties props = new AppProperties(security, null);

        assertThrows(IllegalStateException.class, () -> new JwtConfig().jwtSecretKey(props));
    }

    @Test
    void shortSecretIsRejected() {
        AppProperties.Security security =
                new AppProperties.Security("CHANGE_ME", 15, 7, false, 5, 15);
        AppProperties props = new AppProperties(security, null);

        assertThrows(IllegalStateException.class, () -> new JwtConfig().jwtSecretKey(props));
    }

    @Test
    void longRandomSecretIsAccepted() {
        String secret = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
        AppProperties.Security security = new AppProperties.Security(secret, 15, 7, false, 5, 15);
        AppProperties props = new AppProperties(security, null);

        SecretKey key = new JwtConfig().jwtSecretKey(props);

        assertEquals("HmacSHA256", key.getAlgorithm());
    }
}
