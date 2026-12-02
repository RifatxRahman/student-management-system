package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.dto.ExamDtos.ExamResponse;
import com.sms.studentmanagement.dto.ExamDtos.ExamSubjectResponse;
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
            List<ResultSubjectRow> subjects) {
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
            int rollNumber) {
    }

    public record AdmitBundleResponse(
            InstitutionResponse institution,
            DocumentTemplateResponse template,
            ExamResponse exam,
            List<ExamSubjectResponse> subjects,
            List<AdmitStudentRow> students) {
    }
}
