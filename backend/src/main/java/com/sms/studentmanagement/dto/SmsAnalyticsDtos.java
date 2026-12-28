package com.sms.studentmanagement.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class SmsAnalyticsDtos {

    private SmsAnalyticsDtos() {
    }

    public record StatusBreakdownItem(String status, String label, long count, long parts) {
    }

    public record TypeBreakdownItem(String type, String label, long count, long parts) {
    }

    /** SMS খরচ ও ডেলিভারির সারসংক্ষেপ (নোটিফিকেশন লগ থেকে, নির্দিষ্ট সময়সীমায়)। */
    public record SmsAnalyticsResponse(
            int days,
            Instant from,
            BigDecimal costPerSms,
            long totalLogs,
            long sent,
            long failed,
            long pending,
            long sentParts,
            long totalParts,
            BigDecimal estimatedCost,
            List<StatusBreakdownItem> statusBreakdown,
            List<TypeBreakdownItem> typeBreakdown) {
    }
}
