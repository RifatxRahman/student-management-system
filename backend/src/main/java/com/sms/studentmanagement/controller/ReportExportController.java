package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.service.ReportExportService;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** এক্সেল (XLSX) রিপোর্ট ডাউনলোড: ফি স্ট্রাকচার, বকেয়া তালিকা, মাসিক আয়-ব্যয়, শিক্ষক ও অভিভাবক তালিকা। */
@RestController
@RequestMapping("/api/reports/export")
@RequiredArgsConstructor
public class ReportExportController {

    private static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ReportExportService service;

    @GetMapping("/fee-structures")
    public ResponseEntity<byte[]> feeStructures(
            @RequestParam(required = false) Long sessionId,
            @RequestParam(required = false) Long classId) {
        return xlsx(service.exportFeeStructures(sessionId, classId), "fee_structures.xlsx");
    }

    @GetMapping("/due-list")
    public ResponseEntity<byte[]> dueList(
            @RequestParam Long sessionId,
            @RequestParam Long classId,
            @RequestParam(required = false) Long sectionId,
            @RequestParam(required = false) String yearFilter,
            @RequestParam(defaultValue = "false") boolean onlyWithDue) {
        return xlsx(service.exportDueList(sessionId, classId, sectionId, yearFilter, onlyWithDue), "due_list.xlsx");
    }

    @GetMapping("/monthly-statement")
    public ResponseEntity<byte[]> monthlyStatement(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return xlsx(service.exportMonthlyStatement(startDate, endDate), "monthly_income_expense.xlsx");
    }

    @GetMapping("/teachers")
    public ResponseEntity<byte[]> teachers() {
        return xlsx(service.exportTeachers(), "teachers.xlsx");
    }

    @GetMapping("/guardians")
    public ResponseEntity<byte[]> guardians() {
        return xlsx(service.exportGuardians(), "guardians.xlsx");
    }

    private static ResponseEntity<byte[]> xlsx(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename, StandardCharsets.UTF_8).build().toString())
                .contentType(XLSX)
                .body(bytes);
    }
}
