package com.sms.studentmanagement.dto;

import java.time.Instant;
import java.util.List;

/** একই IP থেকে বারবার ব্যর্থ লগইনের সতর্কবার্তা (Audit Logs পাতায় দেখানো হয়)। */
public final class LoginAlertDtos {

    private LoginAlertDtos() {
    }

    public record LoginFailureAlert(
            String ipAddress,
            long failedCount,
            String usernames,
            Instant lastAttemptAt) {
    }

    public record LoginFailureAlertResponse(
            Instant since,
            int hours,
            int threshold,
            List<LoginFailureAlert> alerts) {
    }
}
