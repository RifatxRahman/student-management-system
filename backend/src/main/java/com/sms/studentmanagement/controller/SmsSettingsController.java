package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.SmsSettingsDtos.SmsSettingsRequest;
import com.sms.studentmanagement.dto.SmsSettingsDtos.SmsSettingsResponse;
import com.sms.studentmanagement.dto.SmsSettingsDtos.TestSendRequest;
import com.sms.studentmanagement.dto.SmsSettingsDtos.TestSendResponse;
import com.sms.studentmanagement.service.SmsSettingsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** CUS-03: SMS সেটিংস — শুধু ADMIN। টোকেন কখনো response-এ ফেরে না। */
@RestController
@RequestMapping("/api/admin/sms-settings")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class SmsSettingsController {

    private final SmsSettingsService service;

    @GetMapping
    public SmsSettingsResponse get() {
        return service.get();
    }

    @PutMapping
    public SmsSettingsResponse update(@Valid @RequestBody SmsSettingsRequest request) {
        return service.update(request);
    }

    @PostMapping("/test")
    public TestSendResponse testSend(@Valid @RequestBody TestSendRequest request) {
        return service.testSend(request.phone());
    }
}
