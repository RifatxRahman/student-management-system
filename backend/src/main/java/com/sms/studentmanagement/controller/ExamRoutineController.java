package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.StudentPortalDtos.ExamRoutineItem;
import com.sms.studentmanagement.security.Actor;
import com.sms.studentmanagement.service.ExamRoutineService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/exam-routine")
@RequiredArgsConstructor
public class ExamRoutineController {

    private final ExamRoutineService service;

    @GetMapping
    public List<ExamRoutineItem> list(
            Authentication authentication,
            @RequestParam(required = false) Long classId) {
        return service.listForStaff(Actor.from(authentication), classId);
    }
}
