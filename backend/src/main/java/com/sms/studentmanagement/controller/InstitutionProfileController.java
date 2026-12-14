package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.InstitutionDtos.InstitutionRequest;
import com.sms.studentmanagement.dto.InstitutionDtos.InstitutionResponse;
import com.sms.studentmanagement.entity.InstitutionAssetKind;
import com.sms.studentmanagement.service.InstitutionService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/institutions")
@RequiredArgsConstructor
public class InstitutionProfileController {

    private final InstitutionService service;

    @GetMapping
    public List<InstitutionResponse> list() {
        return service.list();
    }

    @GetMapping("/default")
    public InstitutionResponse getDefault() {
        return service.getDefault();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InstitutionResponse create(@Valid @RequestBody InstitutionRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public InstitutionResponse update(@PathVariable Long id, @Valid @RequestBody InstitutionRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/set-default")
    public InstitutionResponse setDefault(@PathVariable Long id) {
        return service.setDefault(id);
    }

    @PostMapping(value = "/{id}/assets/{kind}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public InstitutionResponse uploadAsset(
            @PathVariable Long id,
            @PathVariable InstitutionAssetKind kind,
            @RequestParam("file") MultipartFile file) {
        return service.uploadAsset(id, kind, file);
    }

    @GetMapping("/{id}/assets/{kind}")
    public ResponseEntity<byte[]> readAsset(@PathVariable Long id, @PathVariable InstitutionAssetKind kind) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .cacheControl(CacheControl.noCache().cachePrivate())
                .body(service.readAsset(id, kind));
    }

    @DeleteMapping("/{id}/assets/{kind}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeAsset(@PathVariable Long id, @PathVariable InstitutionAssetKind kind) {
        service.removeAsset(id, kind);
    }
}
