package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.dto.ExamDtos.ExamResponse;
import java.math.BigDecimal;
import java.util.List;

public final class ResultDtos {

    private ResultDtos() {
    }

    public record ResultSubjectRow(
            Long examSubjectId, String subjectName, String subjectCode, boolean optional,
            BigDecimal fullMarks, BigDecimal passMarks, BigDecimal marks, boolean absent,
            String grade, BigDecimal gradePoint, boolean passed,
            BigDecimal mcqMarks, BigDecimal cqMarks, BigDecimal caMarks, BigDecimal practicalMarks) {

        public ResultSubjectRow(
                Long examSubjectId, String subjectName, String subjectCode, boolean optional,
                BigDecimal fullMarks, BigDecimal passMarks, BigDecimal marks, boolean absent,
                String grade, BigDecimal gradePoint, boolean passed) {
            this(examSubjectId, subjectName, subjectCode, optional, fullMarks, passMarks, marks, absent,
                    grade, gradePoint, passed, null, null, null, null);
        }
    }

    /** resultId = null হলে এটা প্রিভিউ (এখনো সেভ হয়নি)। ফেল হলে অবস্থান null। */
    public record ResultRow(
            Long resultId, Long enrollmentId, Long studentId, String studentCode, String studentName,
            Long sectionId, String sectionName, int rollNumber,
            BigDecimal totalMarks, BigDecimal totalFullMarks, BigDecimal averageMarks,
            BigDecimal gpa, String grade, boolean passed,
            Integer positionInClass, Integer positionInSection, List<ResultSubjectRow> subjects) {
    }

    public record MissingMark(Long enrollmentId, String studentName, int rollNumber, String sectionName, String subjectName) {
    }

    /** missing = কার কোন বিষয়ের মার্কস বাকি (প্রথম ২০টা), missingTotal = মোট কয়টা বাকি */
    public record ResultPreview(
            ExamResponse exam, int studentCount, int completeCount,
            List<MissingMark> missing, int missingTotal, List<ResultRow> rows) {
    }

    public record PublishResult(int students, int passed, int failed) {
    }

    public record GradeDistributionRow(String grade, int count, BigDecimal percentage) {
    }

    public record SubjectAnalysisRow(
            Long examSubjectId,
            String subjectName,
            boolean optional,
            BigDecimal fullMarks,
            int appearedCount,
            int absentCount,
            int passedCount,
            int failedCount,
            BigDecimal passRate,
            BigDecimal highestMarks,
            BigDecimal averageMarks) {
    }

    public record ExamResultAnalysis(
            int totalStudents,
            int passedCount,
            int failedCount,
            BigDecimal passRate,
            BigDecimal highestTotal,
            BigDecimal lowestTotal,
            BigDecimal averageGpa,
            List<GradeDistributionRow> gradeDistribution,
            List<SubjectAnalysisRow> subjectAnalysis) {
    }
}