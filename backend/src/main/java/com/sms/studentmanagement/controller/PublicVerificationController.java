package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.CertificateDtos.PublicVerificationResponse;
import com.sms.studentmanagement.service.CertificateService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/verify")
@RequiredArgsConstructor
public class PublicVerificationController {

    private final CertificateService certificateService;

    @GetMapping("/{code}")
    public PublicVerificationResponse verify(@PathVariable String code) {
        return certificateService.verifyPublic(code);
    }
}
