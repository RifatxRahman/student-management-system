package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.CertificateDtos.CertificatePreviewResponse;
import com.sms.studentmanagement.dto.CertificateDtos.CertificatePrintBundle;
import com.sms.studentmanagement.dto.CertificateDtos.CertificateSummary;
import com.sms.studentmanagement.dto.CertificateDtos.IssueCertificateRequest;
import com.sms.studentmanagement.dto.CertificateDtos.RevokeCertificateRequest;
import com.sms.studentmanagement.dto.PageResponse;
import com.sms.studentmanagement.entity.CertificateType;
import com.sms.studentmanagement.service.CertificateService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/certificates")
@RequiredArgsConstructor
public class CertificateController {

    private final CertificateService service;

    /** PERF-02: সনদের রেজিস্ট্রি পাতা ভাগে। ডিফল্ট ৫০টি, সর্বোচ্চ ২০০টি। */
    @GetMapping
    public PageResponse<CertificateSummary> list(
            @RequestParam(required = false) Long studentId,
            @RequestParam(required = false) CertificateType type,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return service.list(studentId, type, q, page, size);
    }

    @GetMapping("/preview")
    public CertificatePreviewResponse preview(
            @RequestParam Long studentId,
            @RequestParam CertificateType type,
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) Long templateId,
            @RequestParam(required = false) Long examResultId) {
        return service.preview(studentId, type, institutionId, templateId, examResultId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CertificateSummary issue(
            @Valid @RequestBody IssueCertificateRequest request,
            Authentication authentication) {
        return service.issue(request, authentication.getName());
    }

    @GetMapping("/{id}")
    public CertificatePrintBundle getPrintBundle(
            @PathVariable Long id,
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) Long templateId,
            HttpServletRequest httpRequest) {
        String base = httpRequest.getScheme() + "://" + httpRequest.getServerName()
                + ((httpRequest.getServerPort() == 80 || httpRequest.getServerPort() == 443)
                        ? ""
                        : ":" + httpRequest.getServerPort());
        return service.getPrintBundle(id, institutionId, templateId, base);
    }

    @PostMapping("/{id}/revoke")
    public CertificateSummary revoke(@PathVariable Long id, @Valid @RequestBody RevokeCertificateRequest request) {
        return service.revoke(id, request.reason());
    }
}
