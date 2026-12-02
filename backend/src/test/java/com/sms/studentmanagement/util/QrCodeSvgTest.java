package com.sms.studentmanagement.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sms.studentmanagement.util.QrCodeSvg.QrData;
import org.junit.jupiter.api.Test;

class QrCodeSvgTest {

    @Test
    void generatesValidVectorQrPathForVerificationUrl() {
        QrData v1 = QrCodeSvg.generate("VER-ABC123");
        // Version 1 (21) + 4 quiet = 25
        assertEquals(25, v1.size());
        assertFalse(v1.pathData().isBlank());
        assertTrue(v1.pathData().startsWith("M"));

        QrData v2 = QrCodeSvg.generate("/verify/VER-ABC123");
        // Version 2 (25) + 4 quiet = 29 (18 bytes payload + 2 header > 19)
        assertEquals(29, v2.size());
        assertFalse(v2.pathData().isBlank());

        QrData longUrl = QrCodeSvg.generate("https://school.example.edu.bd/verify/VER-1234567890");
        assertTrue(longUrl.size() >= 33);
        assertFalse(longUrl.pathData().isBlank());
    }
}
