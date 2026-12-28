package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildAttendanceResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildFeesResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildResultsResponse;
import com.sms.studentmanagement.dto.RoutineDtos.TimetableResponse;
import com.sms.studentmanagement.dto.StudentPortalDtos.ExamRoutineItem;
import com.sms.studentmanagement.dto.StudentPortalDtos.StudentPortalMeResponse;
import com.sms.studentmanagement.service.StudentPortalService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student")
@RequiredArgsConstructor
public class StudentPortalController {

    private final StudentPortalService service;

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }

    @GetMapping("/me")
    public StudentPortalMeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return service.getMe(userId(jwt));
    }

    @GetMapping("/attendance")
    public PortalChildAttendanceResponse attendance(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) String month) {
        return service.getAttendance(userId(jwt), month);
    }

    @GetMapping("/results")
    public PortalChildResultsResponse results(@AuthenticationPrincipal Jwt jwt) {
        return service.getResults(userId(jwt));
    }

    @GetMapping("/fees")
    public PortalChildFeesResponse fees(@AuthenticationPrincipal Jwt jwt) {
        return service.getFees(userId(jwt));
    }

    @GetMapping("/routine")
    public List<TimetableResponse> routine(@AuthenticationPrincipal Jwt jwt) {
        return service.getRoutine(userId(jwt));
    }

    @GetMapping("/exam-routine")
    public List<ExamRoutineItem> examRoutine(@AuthenticationPrincipal Jwt jwt) {
        return service.getExamRoutine(userId(jwt));
    }
}
