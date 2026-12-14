package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.AcademicDtos.SectionRequest;
import com.sms.studentmanagement.dto.AcademicDtos.SectionResponse;
import com.sms.studentmanagement.service.ClassService;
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
@RequestMapping("/api/sections")
@RequiredArgsConstructor
public class SectionController {

    private final ClassService service;

    @GetMapping
    public List<SectionResponse> list(@RequestParam(required = false) Long classId) {
        return service.listAllSections(classId);
    }

    @PutMapping("/{id}")
    public SectionResponse update(@PathVariable Long id, @Valid @RequestBody SectionRequest request) {
        return service.updateSection(
                id, request.name(), request.shift(), request.medium(),
                request.groupName(), request.institutionId(),
                request.capacity(), request.classTeacherId());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.deleteSection(id);
    }

    @PostMapping("/{id}/activate")
    public SectionResponse activate(@PathVariable Long id) {
        return service.setSectionActive(id, true);
    }

    @PostMapping("/{id}/deactivate")
    public SectionResponse deactivate(@PathVariable Long id) {
        return service.setSectionActive(id, false);
    }
}