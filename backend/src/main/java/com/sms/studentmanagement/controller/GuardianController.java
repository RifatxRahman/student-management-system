package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.AdminUserDtos.RevealedPasswordResponse;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianDetail;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianPortalAccountRequest;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianPortalCredentialsResponse;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianPortalInfo;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianRequest;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianResponse;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianSendSmsRequest;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianSmsLogItem;
import com.sms.studentmanagement.security.TemporaryPasswordStore;
import com.sms.studentmanagement.service.GuardianService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/guardians")
@RequiredArgsConstructor
public class GuardianController {

    private final GuardianService service;
    private final TemporaryPasswordStore temporaryPasswordStore;

    @GetMapping
    public List<GuardianResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long sessionId,
            @RequestParam(required = false) Long classId,
            @RequestParam(required = false) Long sectionId) {
        return service.search(q, sessionId, classId, sectionId);
    }

    @GetMapping("/{id}")
    public GuardianDetail get(@PathVariable Long id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GuardianResponse create(@Valid @RequestBody GuardianRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public GuardianResponse update(@PathVariable Long id, @Valid @RequestBody GuardianRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/send-sms")
    @ResponseStatus(HttpStatus.CREATED)
    public GuardianSmsLogItem sendSms(@PathVariable Long id, @Valid @RequestBody GuardianSendSmsRequest request) {
        return service.sendSms(id, request);
    }

    @PostMapping("/{id}/portal-account")
    @ResponseStatus(HttpStatus.CREATED)
    public GuardianPortalCredentialsResponse createPortalAccount(
            @PathVariable Long id,
            @RequestBody(required = false) @Valid GuardianPortalAccountRequest request) {
        return service.createPortalAccount(id, request);
    }

    @PostMapping("/{id}/portal-account/reset-password")
    public GuardianPortalCredentialsResponse resetPortalPassword(@PathVariable Long id) {
        return service.resetPortalPassword(id);
    }

    @PostMapping("/{id}/portal-account/toggle-status")
    public GuardianPortalInfo togglePortalStatus(@PathVariable Long id) {
        return service.togglePortalStatus(id);
    }

    /** SEC-10: one-time token দিয়ে অভিভাবকের temporary password একবারই দেখা যায়। */
    @PostMapping("/portal-credentials/{token}")
    public ResponseEntity<RevealedPasswordResponse> revealTemporaryPassword(
            @PathVariable String token) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new RevealedPasswordResponse(temporaryPasswordStore.consume(token)));
    }
}
