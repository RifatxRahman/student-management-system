package com.sms.studentmanagement.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** CUS-03: SMS সেটিংসের request/response। টোকেন কখনো plain ফেরানো হয় না। */
public final class SmsSettingsDtos {

    private SmsSettingsDtos() {
    }

    public record SmsSettingsResponse(
            boolean enabled,
            String provider,
            String apiUrl,
            String senderId,
            String defaultLanguage,
            BigDecimal costPerSms,
            boolean tokenConfigured,
            String tokenHint,
            boolean demoMode) {
    }

    public record SmsSettingsRequest(
            boolean enabled,
            @NotBlank @Size(max = 40) String provider,
            @Size(max = 255) String apiUrl,
            @Size(max = 200) String token,
            @Size(max = 60) String senderId,
            @Size(max = 8) String defaultLanguage,
            @NotNull @DecimalMin("0") BigDecimal costPerSms) {
    }

    public record TestSendRequest(
            @NotBlank @Size(max = 20) String phone) {
    }

    public record TestSendResponse(
            boolean ok,
            boolean demo,
            String message) {
    }
}
