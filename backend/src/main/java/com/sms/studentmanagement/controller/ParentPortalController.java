package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildAttendanceResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildFeesResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildResultsResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalMeResponse;
import com.sms.studentmanagement.dto.StudentPortalDtos.ExamRoutineItem;
import com.sms.studentmanagement.service.ParentPortalService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/portal")
@RequiredArgsConstructor
public class ParentPortalController {

    private final ParentPortalService parentPortalService;

    @GetMapping("/me")
    public PortalMeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return parentPortalService.getMe(Long.valueOf(jwt.getSubject()));
    }

    @GetMapping("/children/{studentId}/attendance")
    public PortalChildAttendanceResponse childAttendance(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long studentId,
            @RequestParam(required = false) String month) {
        return parentPortalService.getChildAttendance(Long.valueOf(jwt.getSubject()), studentId, month);
    }

    @GetMapping("/children/{studentId}/results")
    public PortalChildResultsResponse childResults(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long studentId) {
        return parentPortalService.getChildResults(Long.valueOf(jwt.getSubject()), studentId);
    }

    @GetMapping("/children/{studentId}/fees")
    public PortalChildFeesResponse childFees(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long studentId) {
        return parentPortalService.getChildFees(Long.valueOf(jwt.getSubject()), studentId);
    }

    @GetMapping("/children/{studentId}/exam-routine")
    public List<ExamRoutineItem> childExamRoutine(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long studentId) {
        return parentPortalService.getChildExamRoutine(Long.valueOf(jwt.getSubject()), studentId);
    }
}
