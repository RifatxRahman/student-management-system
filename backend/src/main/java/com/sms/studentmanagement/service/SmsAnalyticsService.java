package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.SmsAnalyticsDtos.SmsAnalyticsResponse;
import com.sms.studentmanagement.dto.SmsAnalyticsDtos.StatusBreakdownItem;
import com.sms.studentmanagement.dto.SmsAnalyticsDtos.TypeBreakdownItem;
import com.sms.studentmanagement.entity.NotificationStatus;
import com.sms.studentmanagement.entity.NotificationType;
import com.sms.studentmanagement.entity.SmsSetting;
import com.sms.studentmanagement.repository.NotificationLogRepository;
import com.sms.studentmanagement.repository.NotificationLogRepository.StatusSummary;
import com.sms.studentmanagement.repository.NotificationLogRepository.TypeSummary;
import com.sms.studentmanagement.repository.SmsSettingRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** SMS খরচ ও ডেলিভারির ড্যাশবোর্ড: কত SMS গেল, কত ব্যর্থ, আনুমানিক খরচ কত। */
@Service
@RequiredArgsConstructor
public class SmsAnalyticsService {

    private static final BigDecimal DEFAULT_COST = new BigDecimal("0.25");

    private final NotificationLogRepository notificationLogRepository;
    private final SmsSettingRepository smsSettingRepository;

    @Transactional(readOnly = true)
    public SmsAnalyticsResponse getAnalytics(Integer daysParam) {
        int days = daysParam == null ? 30 : Math.min(Math.max(daysParam, 1), 365);
        Instant from = Instant.now().minus(days, ChronoUnit.DAYS);

        BigDecimal costPerSms = smsSettingRepository.findById(1L)
                .map(SmsSetting::getCostPerSms)
                .orElse(DEFAULT_COST);
        if (costPerSms == null || costPerSms.signum() < 0) {
            costPerSms = DEFAULT_COST;
        }

        List<StatusSummary> statusRows = notificationLogRepository.summarizeByStatus(from);
        Map<NotificationStatus, StatusSummary> byStatus = new HashMap<>();
        long totalLogs = 0;
        long totalParts = 0;
        long sentParts = 0;
        for (int i = 0; i < statusRows.size(); i++) {
            StatusSummary row = statusRows.get(i);
            byStatus.put(row.getStatus(), row);
            totalLogs += row.getCount();
            totalParts += row.getParts();
            if (row.getStatus() == NotificationStatus.SENT) {
                sentParts = row.getParts();
            }
        }

        long sent = countOf(byStatus, NotificationStatus.SENT);
        long failed = countOf(byStatus, NotificationStatus.FAILED);
        long pending = countOf(byStatus, NotificationStatus.PENDING);

        List<StatusBreakdownItem> statusBreakdown = new ArrayList<>();
        for (NotificationStatus status : NotificationStatus.values()) {
            StatusSummary row = byStatus.get(status);
            statusBreakdown.add(new StatusBreakdownItem(
                    status.name(),
                    statusLabel(status),
                    row == null ? 0 : row.getCount(),
                    row == null ? 0 : row.getParts()));
        }

        List<TypeSummary> typeRows = notificationLogRepository.summarizeByType(from);
        Map<NotificationType, TypeSummary> byType = new HashMap<>();
        for (int i = 0; i < typeRows.size(); i++) {
            byType.put(typeRows.get(i).getType(), typeRows.get(i));
        }
        List<TypeBreakdownItem> typeBreakdown = new ArrayList<>();
        for (NotificationType type : NotificationType.values()) {
            TypeSummary row = byType.get(type);
            if (row != null) {
                typeBreakdown.add(new TypeBreakdownItem(
                        type.name(), type.getBanglaLabel(), row.getCount(), row.getParts()));
            }
        }

        BigDecimal estimatedCost = costPerSms.multiply(BigDecimal.valueOf(sentParts))
                .setScale(2, RoundingMode.HALF_UP);

        return new SmsAnalyticsResponse(
                days, from, costPerSms, totalLogs, sent, failed, pending,
                sentParts, totalParts, estimatedCost, statusBreakdown, typeBreakdown);
    }

    private static long countOf(Map<NotificationStatus, StatusSummary> map, NotificationStatus status) {
        StatusSummary row = map.get(status);
        return row == null ? 0 : row.getCount();
    }

    private static String statusLabel(NotificationStatus status) {
        return switch (status) {
            case PENDING -> "অপেক্ষমাণ";
            case SENT -> "প্রেরিত";
            case FAILED -> "ব্যর্থ";
        };
    }
}
