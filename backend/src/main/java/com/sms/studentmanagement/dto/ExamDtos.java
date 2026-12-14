package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.ExamStatus;
import com.sms.studentmanagement.entity.ExamSubject;
import com.sms.studentmanagement.entity.ExamType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ExamDtos {

    private ExamDtos() {
    }

    /** copySubjects = true হলে ক্লাসের সব সক্রিয় বিষয় ফুল, পাস ও ক্রমসহ যোগ হয়। */
    public record ExamRequest(
            @NotNull Long sessionId,
            @NotNull Long classId,
            @NotBlank @Size(max = 100) String name,
            @NotNull ExamType type,
            boolean copySubjects,
            LocalDate startDate,
            LocalDate endDate) {

        public ExamRequest(Long sessionId, Long classId, String name, ExamType type, boolean copySubjects) {
            this(sessionId, classId, name, type, copySubjects, null, null);
        }
    }

    public record ExamUpdateRequest(
            @NotBlank @Size(max = 100) String name,
            @NotNull ExamType type,
            LocalDate startDate,
            LocalDate endDate) {

        public ExamUpdateRequest(String name, ExamType type) {
            this(name, type, null, null);
        }
    }

    public record ExamSubjectOrderRequest(@NotNull List<Long> examSubjectIds) {
    }

    public record ExamSubjectRequest(
            @NotNull Long subjectId,
            @NotNull @DecimalMin("0.01") @Digits(integer = 4, fraction = 2) BigDecimal fullMarks,
            @NotNull @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal passMarks,
            boolean optional,
            boolean hasComponents,
            @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal mcqFull,
            @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal cqFull,
            @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal caFull,
            @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal practicalFull,
            Integer subjectOrder,
            LocalDate examDate,
            @Size(max = 40) String examTime) {

        public ExamSubjectRequest(Long subjectId, BigDecimal fullMarks, BigDecimal passMarks, boolean optional) {
            this(subjectId, fullMarks, passMarks, optional, false, null, null, null, null, 0, null, null);
        }

        public ExamSubjectRequest(
                Long subjectId, BigDecimal fullMarks, BigDecimal passMarks, boolean optional,
                boolean hasComponents, BigDecimal mcqFull, BigDecimal cqFull,
                BigDecimal caFull, BigDecimal practicalFull) {
            this(subjectId, fullMarks, passMarks, optional, hasComponents,
                    mcqFull, cqFull, caFull, practicalFull, 0, null, null);
        }
    }

    public record ExamSubjectUpdateRequest(
            @NotNull @DecimalMin("0.01") @Digits(integer = 4, fraction = 2) BigDecimal fullMarks,
            @NotNull @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal passMarks,
            boolean optional,
            boolean hasComponents,
            @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal mcqFull,
            @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal cqFull,
            @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal caFull,
            @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal practicalFull,
            Integer subjectOrder,
            LocalDate examDate,
            @Size(max = 40) String examTime) {

        public ExamSubjectUpdateRequest(BigDecimal fullMarks, BigDecimal passMarks, boolean optional) {
            this(fullMarks, passMarks, optional, false, null, null, null, null, null, null, null);
        }

        public ExamSubjectUpdateRequest(
                BigDecimal fullMarks, BigDecimal passMarks, boolean optional,
                boolean hasComponents, BigDecimal mcqFull, BigDecimal cqFull,
                BigDecimal caFull, BigDecimal practicalFull) {
            this(fullMarks, passMarks, optional, hasComponents,
                    mcqFull, cqFull, caFull, practicalFull, null, null, null);
        }
    }

    public record ExamResponse(
            Long id, Long sessionId, String sessionName, Long classId, String className,
            String name, ExamType type, ExamStatus status, Instant publishedAt,
            boolean locked, Instant lockedAt, LocalDate startDate, LocalDate endDate) {

        public ExamResponse(
                Long id, Long sessionId, String sessionName, Long classId, String className,
                String name, ExamType type, ExamStatus status, Instant publishedAt) {
            this(id, sessionId, sessionName, classId, className, name, type, status, publishedAt,
                    false, null, null, null);
        }

        public ExamResponse(
                Long id, Long sessionId, String sessionName, Long classId, String className,
                String name, ExamType type, ExamStatus status, Instant publishedAt,
                boolean locked, Instant lockedAt) {
            this(id, sessionId, sessionName, classId, className, name, type, status, publishedAt,
                    locked, lockedAt, null, null);
        }

        public static ExamResponse from(Exam e) {
            return new ExamResponse(
                    e.getId(), e.getSession().getId(), e.getSession().getName(),
                    e.getSchoolClass().getId(), e.getSchoolClass().getName(),
                    e.getName(), e.getExamType(), e.getStatus(), e.getPublishedAt(),
                    e.isLocked(), e.getLockedAt(), e.getStartDate(), e.getEndDate());
        }
    }

    public record ExamSubjectResponse(
            Long id, Long subjectId, String subjectName, String subjectCode,
            BigDecimal fullMarks, BigDecimal passMarks, boolean optional,
            boolean hasComponents, BigDecimal mcqFull, BigDecimal cqFull,
            BigDecimal caFull, BigDecimal practicalFull,
            int subjectOrder, LocalDate examDate, String examTime) {

        public ExamSubjectResponse(
                Long id, Long subjectId, String subjectName, String subjectCode,
                BigDecimal fullMarks, BigDecimal passMarks, boolean optional,
                boolean hasComponents, BigDecimal mcqFull, BigDecimal cqFull,
                BigDecimal caFull, BigDecimal practicalFull) {
            this(id, subjectId, subjectName, subjectCode, fullMarks, passMarks, optional,
                    hasComponents, mcqFull, cqFull, caFull, practicalFull, 0, null, null);
        }

        public static ExamSubjectResponse from(ExamSubject es) {
            return new ExamSubjectResponse(
                    es.getId(), es.getSubject().getId(), es.getSubject().getName(), es.getSubject().getCode(),
                    es.getFullMarks(), es.getPassMarks(), es.isOptional(),
                    es.isHasComponents(), es.getMcqFull(), es.getCqFull(),
                    es.getCaFull(), es.getPracticalFull(),
                    es.getSubjectOrder(), es.getExamDate(), es.getExamTime());
        }
    }

    /** totalFullMarks = ঐচ্ছিক বাদে সব বিষয়ের ফুল মার্কসের যোগ। */
    public record ExamDetail(ExamResponse exam, List<ExamSubjectResponse> subjects, BigDecimal totalFullMarks) {
    }
}