package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.entity.ExamStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class MarkDtos {

    private MarkDtos() {
    }

    /** "কোন সেকশনের কোন বিষয়ে মার্কস দেব" তালিকার এক সারি */
    public record MarkTarget(
            Long sectionId, String sectionName, String className,
            Long subjectId, String subjectName, String subjectCode,
            BigDecimal fullMarks, BigDecimal passMarks, boolean optional,
            boolean hasComponents, BigDecimal mcqFull, BigDecimal cqFull,
            BigDecimal caFull, BigDecimal practicalFull) {

        public MarkTarget(
                Long sectionId, String sectionName, String className,
                Long subjectId, String subjectName, String subjectCode,
                BigDecimal fullMarks, BigDecimal passMarks, boolean optional) {
            this(sectionId, sectionName, className, subjectId, subjectName, subjectCode,
                    fullMarks, passMarks, optional, false, null, null, null, null);
        }
    }

    /** entered = false মানে এখনো কিছু দেওয়া হয়নি। absent = true হলে marks থাকে না। */
    public record MarkRow(
            Long enrollmentId, Long studentId, String studentCode, String studentName, int rollNumber,
            BigDecimal marks, BigDecimal mcqMarks, BigDecimal cqMarks,
            BigDecimal caMarks, BigDecimal practicalMarks,
            boolean absent, boolean entered) {

        public MarkRow(
                Long enrollmentId, Long studentId, String studentCode, String studentName, int rollNumber,
                BigDecimal marks, boolean absent, boolean entered) {
            this(enrollmentId, studentId, studentCode, studentName, rollNumber,
                    marks, null, null, null, null, absent, entered);
        }
    }

    /** requiresReason = true মানে ফল প্রকাশিত, বদলাতে কারণ লাগবে। */
    public record MarkSheet(
            Long examId, String examName, ExamStatus examStatus,
            Long sectionId, String sectionName, String className,
            Long subjectId, String subjectName, BigDecimal fullMarks, BigDecimal passMarks, boolean optional,
            boolean hasComponents, BigDecimal mcqFull, BigDecimal cqFull,
            BigDecimal caFull, BigDecimal practicalFull,
            boolean editable, String lockReason, boolean requiresReason, List<MarkRow> rows,
            boolean submitted, Instant submittedAt) {

        public MarkSheet(
                Long examId, String examName, ExamStatus examStatus,
                Long sectionId, String sectionName, String className,
                Long subjectId, String subjectName, BigDecimal fullMarks, BigDecimal passMarks, boolean optional,
                boolean editable, String lockReason, boolean requiresReason, List<MarkRow> rows) {
            this(examId, examName, examStatus, sectionId, sectionName, className,
                    subjectId, subjectName, fullMarks, passMarks, optional,
                    false, null, null, null, null,
                    editable, lockReason, requiresReason, rows, false, null);
        }

        public MarkSheet(
                Long examId, String examName, ExamStatus examStatus,
                Long sectionId, String sectionName, String className,
                Long subjectId, String subjectName, BigDecimal fullMarks, BigDecimal passMarks, boolean optional,
                boolean hasComponents, BigDecimal mcqFull, BigDecimal cqFull,
                BigDecimal caFull, BigDecimal practicalFull,
                boolean editable, String lockReason, boolean requiresReason, List<MarkRow> rows) {
            this(examId, examName, examStatus, sectionId, sectionName, className,
                    subjectId, subjectName, fullMarks, passMarks, optional,
                    hasComponents, mcqFull, cqFull, caFull, practicalFull,
                    editable, lockReason, requiresReason, rows, false, null);
        }
    }

    /** মার্কস জমা (submit) বা Admin-এর পুনরায় খোলা (reopen)-এর অনুরোধ। */
    public record MarksActionRequest(
            @NotNull Long examId,
            @NotNull Long sectionId,
            @NotNull Long subjectId) {
    }

    public record MarkEntryRequest(
            @NotNull Long enrollmentId,
            @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal marks,
            boolean absent,
            @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal mcqMarks,
            @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal cqMarks,
            @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal caMarks,
            @DecimalMin("0.00") @Digits(integer = 4, fraction = 2) BigDecimal practicalMarks) {

        public MarkEntryRequest(Long enrollmentId, BigDecimal marks, boolean absent) {
            this(enrollmentId, marks, absent, null, null, null, null);
        }
    }

    public record SaveMarksRequest(
            @NotNull Long examId,
            @NotNull Long sectionId,
            @NotNull Long subjectId,
            @NotEmpty @Size(max = 300) List<@Valid MarkEntryRequest> entries,
            @Size(max = 500) String reason) {
    }

    public record SaveMarksResult(int created, int changed, int unchanged) {
    }

    // ---------- মার্কস এন্ট্রি অগ্রগতি (Progress / Status) ----------
    public record SubjectMarksProgress(
            Long sectionId,
            String sectionName,
            Long subjectId,
            String subjectName,
            String subjectCode,
            String assignedTeacherName,
            int totalStudents,
            int enteredCount,
            int absentCount,
            int pendingCount,
            BigDecimal completionPercentage,
            String status) {
    }

    public record ExamMarksProgressResponse(
            Long examId,
            String examName,
            String className,
            String sessionName,
            int totalSheets,
            int completedSheets,
            int totalStudents,
            int totalEnteredMarks,
            BigDecimal overallCompletionPercentage,
            List<SubjectMarksProgress> progressList) {
    }
}