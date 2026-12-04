package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.SeatPlanDtos.AutoAssignSeatPlanRequest;
import com.sms.studentmanagement.dto.SeatPlanDtos.BulkSaveSeatPlanRequest;
import com.sms.studentmanagement.dto.SeatPlanDtos.SeatPlanRow;
import com.sms.studentmanagement.service.SeatPlanService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api/exams/{examId}/seat-plan")
@RequiredArgsConstructor
public class SeatPlanController {

    private final SeatPlanService service;

    @GetMapping
    public List<SeatPlanRow> list(
            @PathVariable Long examId, @RequestParam(required = false) Long sectionId) {
        return service.list(examId, sectionId);
    }

    @PostMapping("/auto-assign")
    public List<SeatPlanRow> autoAssign(
            @PathVariable Long examId, @Valid @RequestBody AutoAssignSeatPlanRequest request) {
        return service.autoAssign(examId, request);
    }

    @PutMapping
    public List<SeatPlanRow> bulkSave(
            @PathVariable Long examId, @Valid @RequestBody BulkSaveSeatPlanRequest request) {
        return service.bulkSave(examId, request);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear(@PathVariable Long examId, @RequestParam(required = false) Long sectionId) {
        service.clear(examId, sectionId);
    }
}
