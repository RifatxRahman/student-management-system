package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.InstitutionDtos.InstitutionResponse;
import com.sms.studentmanagement.service.InstitutionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/institution")
@RequiredArgsConstructor
public class InstitutionController {

    private final InstitutionService institutionService;

    // লগইন করা যে কেউ ডিফল্ট প্রতিষ্ঠানের তথ্য ও ব্র্যান্ডিং দেখতে পারে
    @GetMapping
    public InstitutionResponse get() {
        return institutionService.getDefault();
    }
}
