package com.sms.studentmanagement.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class FeeReminderDtos {

    private FeeReminderDtos() {
    }

    public record FeeReminderSettingsRequest(
            @NotNull Boolean enabled,
            @NotEmpty(message = "অন্তত একটি তারিখ বাছুন")
            @Size(max = 10, message = "সর্বোচ্চ ১০টি তারিখ বাছা যায়")
            List<@Min(1) @Max(31) Integer> sendDays,
            @NotBlank(message = "এসএমএস-এর লেখা আবশ্যক")
            @Size(max = 500, message = "লেখা ৫০০ অক্ষরের বেশি হতে পারে না")
            String message) {
    }

    public record FeeReminderSettingsResponse(
            boolean enabled,
            List<Integer> sendDays,
            String message,
            Instant lastRunAt,
            LocalDate lastRunDate,
            Integer lastTotal,
            Integer lastSent,
            Integer lastFailed,
            Integer lastSkipped,
            Boolean lastDemo,
            boolean demoMode,
            String scheduleHint) {
    }

    public record FeeReminderRunResponse(
            int classes,
            int total,
            int sent,
            int failed,
            int skipped,
            boolean demo,
            String message) {
    }
}
