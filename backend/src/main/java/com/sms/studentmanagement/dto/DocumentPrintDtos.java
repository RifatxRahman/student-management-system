package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.dto.ExamDtos.ExamResponse;
import com.sms.studentmanagement.dto.ExamDtos.ExamSubjectResponse;
import com.sms.studentmanagement.dto.FeeCollectionDtos.InvoiceResponse;
import com.sms.studentmanagement.dto.GradeScaleDtos.GradeBandResponse;
import com.sms.studentmanagement.dto.InstitutionDtos.DocumentTemplateResponse;
import com.sms.studentmanagement.dto.InstitutionDtos.InstitutionResponse;
import com.sms.studentmanagement.dto.ResultDtos.ResultSubjectRow;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class DocumentPrintDtos {

    private DocumentPrintDtos() {
    }

    public record MarksheetStudentRow(
            Long resultId,
            Long enrollmentId,
            Long studentId,
            String studentCode,
            String studentName,
            boolean hasPhoto,
            String fatherName,
            String motherName,
            LocalDate dateOfBirth,
            String gender,
            Long sectionId,
            String sectionName,
            String medium,
            String shift,
            String groupName,
            int rollNumber,
            BigDecimal totalMarks,
            BigDecimal totalFullMarks,
            BigDecimal averageMarks,
            BigDecimal gpa,
            String grade,
            boolean passed,
            int failedSubjects,
            Integer positionInClass,
            Integer positionInSection,
            long workingDays,
            long presentDays,
            long absentDays,
            List<ResultSubjectRow> subjects,
            BigDecimal outstandingDue) {
    }

    public record MarksheetBundleResponse(
            InstitutionResponse institution,
            DocumentTemplateResponse template,
            ExamResponse exam,
            List<GradeBandResponse> gradeScale,
            Map<Long, BigDecimal> highestMarksBySubject,
            List<MarksheetStudentRow> rows) {
    }

    public record AdmitStudentRow(
            Long enrollmentId,
            Long studentId,
            String studentCode,
            String fullName,
            boolean hasPhoto,
            String fatherName,
            String motherName,
            String gender,
            String className,
            Long sectionId,
            String sectionName,
            String medium,
            String shift,
            String groupName,
            int rollNumber,
            BigDecimal outstandingDue,
            String roomName,
            Integer benchNumber,
            String seatPosition) {
    }

    public record AdmitBundleResponse(
            InstitutionResponse institution,
            DocumentTemplateResponse template,
            ExamResponse exam,
            List<ExamSubjectResponse> subjects,
            List<AdmitStudentRow> students) {
    }

    // ---------- Phase 2: Combined / Grand Final Marksheet ----------
    public record CombinedSubjectExamPart(
            Long examId,
            BigDecimal mcq,
            BigDecimal cq,
            BigDecimal ca,
            BigDecimal prc,
            BigDecimal totalMarks,
            boolean absent,
            boolean counted) {
    }

    public record CombinedSubjectRow(
            Long subjectId,
            String subjectName,
            String subjectCode,
            boolean optional,
            BigDecimal fullMarks,
            List<CombinedSubjectExamPart> perExam,
            BigDecimal combinedMcq,
            BigDecimal combinedCq,
            BigDecimal combinedCa,
            BigDecimal combinedPrc,
            BigDecimal combinedTotalMarks,
            String grade,
            BigDecimal gradePoint,
            boolean passed) {
    }

    public record CombinedExamSummaryRow(
            Long examId,
            String examName,
            BigDecimal totalMarks,
            String grade,
            BigDecimal gpa,
            boolean passed,
            Integer position,
            int failedSubjects) {
    }

    public record CombinedStudentRow(
            Long enrollmentId,
            Long studentId,
            String studentCode,
            String studentName,
            boolean hasPhoto,
            String fatherName,
            String motherName,
            String className,
            Long sectionId,
            String sectionName,
            String medium,
            String shift,
            String groupName,
            int rollNumber,
            long workingDays,
            long presentDays,
            long absentDays,
            List<CombinedSubjectRow> subjects,
            List<CombinedExamSummaryRow> examSummaries,
            BigDecimal grandTotalMarks,
            BigDecimal grandGpa,
            String grandGrade,
            boolean grandPassed,
            Integer grandPositionInClass,
            Integer grandPositionInSection,
            int grandFailedSubjects) {
    }

    public record CombinedMarksheetBundleResponse(
            InstitutionResponse institution,
            DocumentTemplateResponse template,
            String sessionName,
            String className,
            List<GradeBandResponse> gradeScale,
            List<ExamResponse> exams,
            List<CombinedStudentRow> students) {
    }

    // ---------- Phase 2: Result Summary (Boys / Girls Grade Matrix) ----------
    public record GenderCount(int boys, int girls, int total) {
    }

    public record ResultSummaryClassRow(
            Long classId,
            String className,
            GenderCount enrolled,
            GenderCount present,
            GenderCount absent,
            Map<String, GenderCount> grades) {
    }

    public record ResultSummaryResponse(
            InstitutionResponse institution,
            DocumentTemplateResponse template,
            String sessionName,
            String examLabel,
            List<String> gradeColumns,
            List<ResultSummaryClassRow> rows,
            ResultSummaryClassRow totals) {
    }

    // ---------- Phase 3: 12-Month Due Matrix ----------
    public record DueListStudentRow(
            Long studentId,
            String studentCode,
            String studentName,
            boolean hasPhoto,
            String phone,
            String sectionName,
            int rollNumber,
            List<BigDecimal> monthlyDues, // Jan..Dec (12 items)
            BigDecimal otherDue,
            BigDecimal totalDue) {
    }

    public record DueListResponse(
            InstitutionResponse institution,
            DocumentTemplateResponse template,
            String sessionName,
            String className,
            String sectionName,
            String medium,
            String shift,
            String yearLabel,
            List<DueListStudentRow> rows,
            List<BigDecimal> monthlyTotals,
            BigDecimal grandTotalDue) {
    }

    // ---------- Phase 3: Official Printable Fee Receipt ----------
    public record FeeReceiptBundleResponse(
            InstitutionResponse institution,
            DocumentTemplateResponse template,
            InvoiceResponse invoice,
            boolean hasPhoto,
            String medium,
            String shift,
            String groupName,
            Integer rollNumber) {
    }

    // ---------- Phase 3: Teacher Attendance Monthly Report ----------
    public record TeacherMonthlyReportRow(
            Long teacherId,
            String employeeId,
            String teacherName,
            String designation,
            int workingDays,
            int dayOffDays,
            int presentDays,
            int absentDays,
            int leaveDays,
            int lateDays,
            int earlyOutDays,
            int halfDayDays,
            BigDecimal payableDays,
            BigDecimal attendancePercentage) {
    }

    public record TeacherMonthlyReportResponse(
            InstitutionResponse institution,
            DocumentTemplateResponse template,
            int year,
            int month,
            int totalDays,
            int workingDays,
            int dayOffDays,
            List<TeacherMonthlyReportRow> rows) {
    }

    // ---------- Phase 5: Student ID Cards ----------
    public record IdCardStudentRow(
            Long enrollmentId,
            Long studentId,
            String studentCode,
            String fullName,
            boolean hasPhoto,
            String fatherName,
            String motherName,
            String phone,
            LocalDate dateOfBirth,
            String address,
            String className,
            Long sectionId,
            String sectionName,
            String medium,
            String shift,
            String groupName,
            int rollNumber,
            int qrSize,
            String qrPathData) {
    }

    public record IdCardBundleResponse(
            InstitutionResponse institution,
            DocumentTemplateResponse template,
            String sessionName,
            String className,
            String sectionName,
            List<IdCardStudentRow> students) {
    }
}
