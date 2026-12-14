package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.InstitutionDtos.DocumentTemplateRequest;
import com.sms.studentmanagement.dto.InstitutionDtos.DocumentTemplateResponse;
import com.sms.studentmanagement.entity.DocumentType;
import com.sms.studentmanagement.service.DocumentTemplateService;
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
@RequestMapping("/api/document-templates")
@RequiredArgsConstructor
public class DocumentTemplateController {

    private final DocumentTemplateService service;

    @GetMapping
    public List<DocumentTemplateResponse> list(
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) DocumentType docType) {
        return service.list(institutionId, docType);
    }

    @GetMapping("/resolve")
    public DocumentTemplateResponse resolve(
            @RequestParam(required = false) Long institutionId,
            @RequestParam DocumentType docType,
            @RequestParam(required = false) Long templateId) {
        return service.resolveTemplate(institutionId, docType, templateId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentTemplateResponse create(@Valid @RequestBody DocumentTemplateRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public DocumentTemplateResponse update(@PathVariable Long id, @Valid @RequestBody DocumentTemplateRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/set-default")
    public DocumentTemplateResponse setDefault(@PathVariable Long id) {
        return service.setDefault(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
