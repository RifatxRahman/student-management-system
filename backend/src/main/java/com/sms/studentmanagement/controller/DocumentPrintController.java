package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.DocumentPrintDtos.AdmitBundleResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.CombinedMarksheetBundleResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.FeeReceiptBundleResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.IdCardBundleResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.MarksheetBundleResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.ResultSummaryResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.TeacherMonthlyReportResponse;
import com.sms.studentmanagement.dto.FeeCollectionDtos.DueListSmsRequest;
import com.sms.studentmanagement.dto.FeeCollectionDtos.DueListSmsResponse;
import com.sms.studentmanagement.entity.DocumentType;
import com.sms.studentmanagement.entity.ExamType;
import com.sms.studentmanagement.security.Actor;
import com.sms.studentmanagement.service.DocumentPrintService;
import com.sms.studentmanagement.service.DueListSmsService;
import com.sms.studentmanagement.service.StudentPhotoService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/documents")
@RequiredArgsConstructor
public class DocumentPrintController {

    private final DocumentPrintService printService;
    private final StudentPhotoService studentPhotoService;
    private final DueListSmsService dueListSmsService;

    @GetMapping("/exams/{examId}/marksheet-bundle")
    public MarksheetBundleResponse marksheetBundle(
            Authentication authentication,
            @PathVariable Long examId,
            @RequestParam(required = false) Long sectionId,
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) Long templateId) {
        return printService.getMarksheetBundle(Actor.from(authentication), examId, sectionId, institutionId, templateId);
    }

    @GetMapping("/exams/{examId}/admit-bundle")
    public AdmitBundleResponse admitBundle(
            Authentication authentication,
            @PathVariable Long examId,
            @RequestParam(required = false) Long sectionId,
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) Long templateId,
            @RequestParam(defaultValue = "ADMIT_CARD") DocumentType docType) {
        return printService.getAdmitBundle(
                Actor.from(authentication), examId, sectionId, institutionId, templateId, docType);
    }

    @GetMapping("/combined-marksheet")
    public CombinedMarksheetBundleResponse combinedMarksheet(
            Authentication authentication,
            @RequestParam Long sessionId,
            @RequestParam Long classId,
            @RequestParam(required = false) Long sectionId,
            @RequestParam(required = false) List<Long> examIds,
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) Long templateId) {
        return printService.getCombinedMarksheetBundle(
                Actor.from(authentication), sessionId, classId, sectionId, examIds, institutionId, templateId);
    }

    @GetMapping("/result-summary")
    public ResultSummaryResponse resultSummary(
            Authentication authentication,
            @RequestParam Long sessionId,
            @RequestParam(required = false) ExamType examType,
            @RequestParam(required = false) String examName,
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) Long templateId) {
        return printService.getResultSummary(
                Actor.from(authentication), sessionId, examType, examName, institutionId, templateId);
    }

    @GetMapping("/due-list")
    public DueListResponse dueList(
            @RequestParam Long sessionId,
            @RequestParam Long classId,
            @RequestParam(required = false) Long sectionId,
            @RequestParam(required = false) String year,
            @RequestParam(defaultValue = "false") boolean onlyWithDue,
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) Long templateId) {
        return printService.getDueList(sessionId, classId, sectionId, year, onlyWithDue, institutionId, templateId);
    }

    @PostMapping("/due-list/sms-reminders")
    public DueListSmsResponse dueListSmsReminders(@Valid @RequestBody DueListSmsRequest request) {
        return dueListSmsService.sendDueReminders(request);
    }

    @GetMapping("/invoices/{invoiceId}/receipt-bundle")
    public FeeReceiptBundleResponse feeReceiptBundle(
            @PathVariable Long invoiceId,
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) Long templateId) {
        return printService.getFeeReceiptBundle(invoiceId, institutionId, templateId);
    }

    @GetMapping("/teacher-attendance-report")
    public TeacherMonthlyReportResponse teacherAttendanceReport(
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) Long templateId) {
        return printService.getTeacherMonthlyReport(year, month, institutionId, templateId);
    }

    @GetMapping("/id-cards")
    public IdCardBundleResponse idCards(
            Authentication authentication,
            @RequestParam(required = false) Long sessionId,
            @RequestParam(required = false) Long classId,
            @RequestParam(required = false) Long sectionId,
            @RequestParam(required = false) Long studentId,
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) Long templateId) {
        boolean isStaff = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_STAFF".equals(a.getAuthority()));
        return printService.getIdCardBundle(
                Actor.from(authentication), isStaff, sessionId, classId, sectionId, studentId, institutionId, templateId);
    }

    @GetMapping("/students/{studentId}/photo")
    public ResponseEntity<byte[]> studentPhoto(Authentication authentication, @PathVariable Long studentId) {
        boolean teacher = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_TEACHER".equals(a.getAuthority()));
        if (teacher) {
            printService.requireStudentPhotoAccess(Actor.from(authentication), studentId);
        }
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.noCache().cachePrivate())
                .body(studentPhotoService.read(studentId));
    }
}
