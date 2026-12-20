package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.dto.InstitutionDtos.DocumentTemplateResponse;
import com.sms.studentmanagement.dto.InstitutionDtos.InstitutionResponse;
import com.sms.studentmanagement.dto.StudentResultDtos.StudentResultSummary;
import com.sms.studentmanagement.entity.CertificateType;
import com.sms.studentmanagement.entity.IssuedCertificate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class CertificateDtos {

    private CertificateDtos() {
    }

    public record CertificatePreviewResponse(
            InstitutionResponse institution,
            DocumentTemplateResponse template,
            CertificateType certificateType,
            Long studentId,
            String studentCode,
            String studentName,
            String fatherName,
            String motherName,
            LocalDate dateOfBirth,
            String address,
            Long enrollmentId,
            String className,
            String sectionName,
            String sessionName,
            Integer rollNumber,
            Long examResultId,
            String examName,
            BigDecimal gpa,
            String grade,
            BigDecimal outstandingDue,
            int unpaidInvoicesCount,
            boolean duesCleared,
            String suggestedSerialNumber,
            String suggestedBody,
            List<StudentResultSummary> examHistory) {
    }

    public record IssueCertificateRequest(
            @NotNull Long studentId,
            @NotNull Long institutionId,
            @NotNull CertificateType certificateType,
            Long enrollmentId,
            Long examResultId,
            @Size(max = 50) String serialNumber,
            LocalDate issueDate,
            @NotBlank String renderedBody,
            @Size(max = 255) String remarks,
            boolean ignoreDuesWarning) {
    }

    public record RevokeCertificateRequest(@NotBlank @Size(max = 255) String reason) {
    }

    public record CertificateSummary(
            Long id,
            CertificateType certificateType,
            String certificateTypeLabel,
            String serialNumber,
            String verificationCode,
            LocalDate issueDate,
            Long institutionId,
            String institutionName,
            Long studentId,
            String studentCode,
            String studentName,
            String className,
            String sectionName,
            Integer rollNumber,
            BigDecimal gpa,
            String grade,
            boolean duesCleared,
            BigDecimal dueAmountAtIssue,
            boolean revoked,
            String revokedReason,
            String issuedBy) {

        public static CertificateSummary from(IssuedCertificate c) {
            return from(c, s -> s);
        }

        public static CertificateSummary from(IssuedCertificate c, java.util.function.UnaryOperator<String> actorName) {
            return new CertificateSummary(
                    c.getId(),
                    c.getCertificateType(),
                    c.getCertificateType().getBanglaLabel(),
                    c.getSerialNumber(),
                    c.getVerificationCode(),
                    c.getIssueDate(),
                    c.getInstitution().getId(),
                    c.getInstitution().getName(),
                    c.getStudent().getId(),
                    c.getStudentCode(),
                    c.getStudentName(),
                    c.getClassName(),
                    c.getSectionName(),
                    c.getRollNumber(),
                    c.getGpa(),
                    c.getGrade(),
                    c.isDuesCleared(),
                    c.getDueAmountAtIssue(),
                    c.isRevoked(),
                    c.getRevokedReason(),
                    actorName.apply(c.getIssuedBy()));
        }
    }

    public record CertificatePrintBundle(
            CertificateSummary certificate,
            InstitutionResponse institution,
            DocumentTemplateResponse template,
            String fatherName,
            String motherName,
            LocalDate dateOfBirth,
            String address,
            String sessionName,
            String examName,
            String renderedBody,
            String remarks,
            int qrSize,
            String qrPath) {
    }

    public record PublicVerificationResponse(
            boolean found,
            boolean valid,
            boolean revoked,
            String revokedReason,
            String institutionName,
            String institutionAddress,
            String certificateType,
            String certificateTypeLabel,
            String serialNumber,
            String verificationCode,
            LocalDate issueDate,
            String studentName,
            String className,
            String examName) {
    }
}
