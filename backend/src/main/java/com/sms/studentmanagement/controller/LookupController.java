package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.AcademicDtos.ClassResponse;
import com.sms.studentmanagement.dto.AcademicDtos.SectionResponse;
import com.sms.studentmanagement.dto.AcademicDtos.SessionResponse;
import com.sms.studentmanagement.service.LookupService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/lookups")
@RequiredArgsConstructor
public class LookupController {

    private final LookupService service;

    @GetMapping("/sessions")
    public List<SessionResponse> sessions(Authentication authentication) {
        return service.sessions(authentication);
    }

    @GetMapping("/classes")
    public List<ClassResponse> classes(Authentication authentication) {
        return service.classes(authentication);
    }

    @GetMapping("/classes/{classId}/sections")
    public List<SectionResponse> sections(Authentication authentication, @PathVariable Long classId) {
        return service.sections(authentication, classId);
    }
}
