package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.SmsAnalyticsDtos.SmsAnalyticsResponse;
import com.sms.studentmanagement.entity.NotificationStatus;
import com.sms.studentmanagement.entity.NotificationType;
import com.sms.studentmanagement.entity.SmsSetting;
import com.sms.studentmanagement.repository.NotificationLogRepository;
import com.sms.studentmanagement.repository.NotificationLogRepository.StatusSummary;
import com.sms.studentmanagement.repository.NotificationLogRepository.TypeSummary;
import com.sms.studentmanagement.repository.SmsSettingRepository;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SmsAnalyticsServiceTest {

    @Test
    void calculatesCostOnlyForSentPartsAndKeepsZeroStatuses() {
        NotificationLogRepository logRepo = mock(NotificationLogRepository.class);
        SmsSettingRepository settingRepo = mock(SmsSettingRepository.class);
        SmsSetting setting = new SmsSetting();
        setting.setCostPerSms(new BigDecimal("0.25"));
        when(settingRepo.findById(1L)).thenReturn(Optional.of(setting));
        List<StatusSummary> statusRows = List.of(
                status(NotificationStatus.SENT, 8, 24),
                status(NotificationStatus.FAILED, 2, 6));
        List<TypeSummary> typeRows = List.of(
                type(NotificationType.PAYMENT_RECEIPT, 8, 24),
                type(NotificationType.FEE_DUE, 2, 6));
        when(logRepo.summarizeByStatus(any())).thenReturn(statusRows);
        when(logRepo.summarizeByType(any())).thenReturn(typeRows);

        SmsAnalyticsResponse result = new SmsAnalyticsService(logRepo, settingRepo).getAnalytics(30);

        assertEquals(30, result.days());
        assertEquals(10, result.totalLogs());
        assertEquals(8, result.sent());
        assertEquals(2, result.failed());
        assertEquals(0, result.pending());
        assertEquals(24, result.sentParts());
        assertEquals(30, result.totalParts());
        assertEquals(new BigDecimal("6.00"), result.estimatedCost());
        assertEquals(3, result.statusBreakdown().size());
        assertEquals(0, result.statusBreakdown().get(0).count());
        assertEquals("প্রেরিত", result.statusBreakdown().get(1).label());
        assertEquals(2, result.typeBreakdown().size());
        assertEquals("ফি বকেয়া নোটিশ", result.typeBreakdown().get(0).label());
        assertEquals("ফি পরিশোধ রসিদ", result.typeBreakdown().get(1).label());
    }

    @Test
    void clampsPeriodAndFallsBackToDefaultCostWhenSettingMissing() {
        NotificationLogRepository logRepo = mock(NotificationLogRepository.class);
        SmsSettingRepository settingRepo = mock(SmsSettingRepository.class);
        when(settingRepo.findById(1L)).thenReturn(Optional.empty());
        when(logRepo.summarizeByStatus(any())).thenReturn(List.of());
        when(logRepo.summarizeByType(any())).thenReturn(List.of());
        SmsAnalyticsService service = new SmsAnalyticsService(logRepo, settingRepo);

        SmsAnalyticsResponse defaultDays = service.getAnalytics(null);
        SmsAnalyticsResponse minDays = service.getAnalytics(0);
        SmsAnalyticsResponse maxDays = service.getAnalytics(500);

        assertEquals(30, defaultDays.days());
        assertEquals(1, minDays.days());
        assertEquals(365, maxDays.days());
        assertEquals(new BigDecimal("0.25"), minDays.costPerSms());
        assertEquals(new BigDecimal("0.00"), minDays.estimatedCost());
        assertEquals(0, minDays.totalLogs());
        assertEquals(3, minDays.statusBreakdown().size());
        assertTrue(minDays.typeBreakdown().isEmpty());
    }

    @Test
    void queryWindowMatchesRequestedPeriodAndNegativeCostIsIgnored() {
        NotificationLogRepository logRepo = mock(NotificationLogRepository.class);
        SmsSettingRepository settingRepo = mock(SmsSettingRepository.class);
        SmsSetting setting = new SmsSetting();
        setting.setCostPerSms(new BigDecimal("-5"));
        when(settingRepo.findById(1L)).thenReturn(Optional.of(setting));
        List<StatusSummary> statusRows = List.of(status(NotificationStatus.SENT, 1, 2));
        when(logRepo.summarizeByStatus(any())).thenReturn(statusRows);
        when(logRepo.summarizeByType(any())).thenReturn(List.of());

        SmsAnalyticsResponse result = new SmsAnalyticsService(logRepo, settingRepo).getAnalytics(7);

        ArgumentCaptor<Instant> fromCaptor = ArgumentCaptor.forClass(Instant.class);
        verify(logRepo).summarizeByStatus(fromCaptor.capture());
        long seconds = Math.abs(Duration.between(Instant.now().minus(Duration.ofDays(7)), fromCaptor.getValue()).toSeconds());
        assertTrue(seconds <= 5, "query window 7 days থেকে সরে গেছে: " + seconds + "s");
        assertEquals(new BigDecimal("0.25"), result.costPerSms());
        assertEquals(new BigDecimal("0.50"), result.estimatedCost());
    }

    private static StatusSummary status(NotificationStatus status, long count, long parts) {
        StatusSummary summary = mock(StatusSummary.class);
        when(summary.getStatus()).thenReturn(status);
        when(summary.getCount()).thenReturn(count);
        when(summary.getParts()).thenReturn(parts);
        return summary;
    }

    private static TypeSummary type(NotificationType type, long count, long parts) {
        TypeSummary summary = mock(TypeSummary.class);
        when(summary.getType()).thenReturn(type);
        when(summary.getCount()).thenReturn(count);
        when(summary.getParts()).thenReturn(parts);
        return summary;
    }
}
