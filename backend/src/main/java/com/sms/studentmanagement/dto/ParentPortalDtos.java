package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.dto.StudentResultDtos.StudentResultSummary;
import com.sms.studentmanagement.entity.AttendanceStatus;
import com.sms.studentmanagement.entity.GuardianRelation;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ParentPortalDtos {

    private ParentPortalDtos() {
    }

    public record PortalGuardianProfile(
            Long id,
            String fullName,
            String fullNameEn,
            String phone,
            String altPhone,
            String email,
            String address) {
    }

    public record PortalChildAttendanceBrief(
            int present,
            int absent,
            int late,
            int leave,
            int total) {
    }

    public record PortalChildSummary(
            Long studentId,
            String studentCode,
            String fullName,
            String fullNameEn,
            GuardianRelation relation,
            boolean primary,
            boolean emergency,
            String sessionName,
            String className,
            String sectionName,
            Integer rollNumber,
            BigDecimal outstandingDue,
            PortalChildAttendanceBrief monthAttendance) {
    }

    public record PortalMeResponse(
            PortalGuardianProfile guardian,
            List<PortalChildSummary> children,
            List<PortalNoticeItem> notices) {
    }

    public record PortalAttendanceDay(
            LocalDate date,
            AttendanceStatus status,
            String remark) {
    }

    public record PortalChildAttendanceResponse(
            Long studentId,
            String studentName,
            String month,
            int present,
            int absent,
            int late,
            int leave,
            int total,
            double percentage,
            List<PortalAttendanceDay> days) {
    }

    public record PortalInvoiceItem(
            Long id,
            String invoiceNumber,
            String title,
            String billingMonth,
            LocalDate issueDate,
            LocalDate dueDate,
            BigDecimal netAmount,
            BigDecimal paidAmount,
            BigDecimal dueAmount,
            String status) {
    }

    public record PortalChildFeesResponse(
            Long studentId,
            String studentName,
            BigDecimal totalDue,
            BigDecimal totalPaid,
            List<PortalInvoiceItem> invoices) {
    }

    public record PortalNoticeItem(
            Long id,
            String title,
            Integer priority,
            LocalDate expiresAt,
            Instant createdAt) {
    }

    public record PortalChildResultsResponse(
            Long studentId,
            String studentName,
            List<StudentResultSummary> results) {
    }
}
