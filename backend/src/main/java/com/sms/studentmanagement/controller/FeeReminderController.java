package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.FeeReminderDtos.FeeReminderRunResponse;
import com.sms.studentmanagement.dto.FeeReminderDtos.FeeReminderSettingsRequest;
import com.sms.studentmanagement.dto.FeeReminderDtos.FeeReminderSettingsResponse;
import com.sms.studentmanagement.service.FeeReminderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** বকেয়া ফি অটো রিমাইন্ডারের সেটিংস — শুধু ADMIN। */
@RestController
@RequestMapping("/api/admin/fee-reminder-settings")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class FeeReminderController {

    private final FeeReminderService service;

    @GetMapping
    public FeeReminderSettingsResponse get() {
        return service.get();
    }

    @PutMapping
    public FeeReminderSettingsResponse update(@Valid @RequestBody FeeReminderSettingsRequest request) {
        return service.update(request);
    }

    /** এখনই সব শ্রেণির বকেয়া শিক্ষার্থীর অভিভাবককে রিমাইন্ডার পাঠায় (হাতে যাচাইয়ের জন্যও)। */
    @PostMapping("/run-now")
    public FeeReminderRunResponse runNow() {
        return service.runNow();
    }
}
