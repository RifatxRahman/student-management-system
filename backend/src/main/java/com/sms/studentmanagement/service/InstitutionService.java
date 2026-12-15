package com.sms.studentmanagement.service;

import com.sms.studentmanagement.config.InstitutionProperties;
import com.sms.studentmanagement.dto.InstitutionDtos.InstitutionRequest;
import com.sms.studentmanagement.dto.InstitutionDtos.InstitutionResponse;
import com.sms.studentmanagement.entity.Institution;
import com.sms.studentmanagement.entity.InstitutionAssetKind;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.InstitutionRepository;
import com.sms.studentmanagement.util.SafeImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
@RequiredArgsConstructor
public class InstitutionService {

    private final InstitutionRepository institutionRepository;
    private final InstitutionProperties fallbackProperties;
    private final PhotoStorage photoStorage;
    private final DocumentTemplateService templateService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<InstitutionResponse> list() {
        return institutionRepository.findAllByOrderByDefaultInstitutionDescIdAsc().stream()
                .map(InstitutionResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public Institution resolveOrDefault(Long institutionId) {
        if (institutionId != null) {
            return institutionRepository.findById(institutionId)
                    .orElseThrow(() -> new NotFoundException("প্রতিষ্ঠান/ব্রাঞ্চ পাওয়া যায়নি"));
        }
        return institutionRepository.findFirstByDefaultInstitutionTrueAndActiveTrueOrderByIdAsc()
                .or(() -> institutionRepository.findFirstByActiveTrueOrderByIdAsc())
                .orElseGet(this::virtualFallback);
    }

    @Transactional(readOnly = true)
    public InstitutionResponse getDefault() {
        return InstitutionResponse.from(resolveOrDefault(null));
    }

    @Transactional
    public InstitutionResponse create(InstitutionRequest req) {
        String code = req.code().trim().toUpperCase(Locale.ROOT);
        if (institutionRepository.existsByCodeIgnoreCase(code)) {
            throw new ApiException(HttpStatus.CONFLICT, "এই কোড দিয়ে ইতিমধ্যে একটি স্কুল/ব্রাঞ্চ আছে: " + code);
        }
        if (req.defaultInstitution()) {
            clearDefault();
        }
        Institution inst = new Institution();
        inst.setCode(code);
        applyFields(inst, req);
        Institution saved = institutionRepository.saveAndFlush(inst);
        templateService.seedDefaultsForInstitution(saved);
        auditService.log("INSTITUTION_CREATED", "INSTITUTION", saved.getId(), saved.getName());
        return InstitutionResponse.from(saved);
    }

    @Transactional
    public InstitutionResponse update(Long id, InstitutionRequest req) {
        Institution inst = find(id);
        String code = req.code().trim().toUpperCase(Locale.ROOT);
        if (institutionRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw new ApiException(HttpStatus.CONFLICT, "এই কোড দিয়ে অন্য একটি স্কুল/ব্রাঞ্চ আছে: " + code);
        }
        if (req.defaultInstitution()) {
            clearDefault();
        }
        inst.setCode(code);
        applyFields(inst, req);
        institutionRepository.flush();
        auditService.log("INSTITUTION_UPDATED", "INSTITUTION", inst.getId(), inst.getName());
        return InstitutionResponse.from(inst);
    }

    @Transactional
    public InstitutionResponse setDefault(Long id) {
        Institution inst = find(id);
        clearDefault();
        inst.setDefaultInstitution(true);
        inst.setActive(true);
        institutionRepository.flush();
        auditService.log("INSTITUTION_DEFAULT_SET", "INSTITUTION", inst.getId(), inst.getName());
        return InstitutionResponse.from(inst);
    }

    @Transactional
    public InstitutionResponse uploadAsset(Long id, InstitutionAssetKind kind, MultipartFile file) {
        Institution inst = find(id);
        byte[] raw;
        try {
            raw = file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("ছবি পড়া যায়নি", e);
        }
        byte[] safePng = SafeImage.toSafePng(raw);
        String filename = photoStorage.savePng(safePng);
        String previous = getAssetPath(inst, kind);
        setAssetPath(inst, kind, filename);
        institutionRepository.flush();
        if (previous != null) {
            photoStorage.delete(previous);
        }
        auditService.log("INSTITUTION_ASSET_UPLOADED", "INSTITUTION", inst.getId(), kind.name());
        return InstitutionResponse.from(inst);
    }

    @Transactional(readOnly = true)
    public byte[] readAsset(Long id, InstitutionAssetKind kind) {
        Institution inst = find(id);
        String path = getAssetPath(inst, kind);
        if (path == null) {
            throw new NotFoundException("এই প্রতিষ্ঠানের " + kind.name() + " আপলোড করা হয়নি");
        }
        return photoStorage.read(path)
                .orElseThrow(() -> new NotFoundException("ফাইল পাওয়া যায়নি"));
    }

    @Transactional
    public void removeAsset(Long id, InstitutionAssetKind kind) {
        Institution inst = find(id);
        String previous = getAssetPath(inst, kind);
        setAssetPath(inst, kind, null);
        institutionRepository.flush();
        if (previous != null) {
            photoStorage.delete(previous);
        }
        auditService.log("INSTITUTION_ASSET_REMOVED", "INSTITUTION", inst.getId(), kind.name());
    }

    private void applyFields(Institution inst, InstitutionRequest req) {
        inst.setName(req.name().trim());
        inst.setNameEn(trimOrNull(req.nameEn()));
        inst.setAddress(trimOrNull(req.address()));
        inst.setAddressEn(trimOrNull(req.addressEn()));
        inst.setPhone(trimOrNull(req.phone()));
        inst.setEmail(trimOrNull(req.email()));
        inst.setWebsite(trimOrNull(req.website()));
        inst.setEiin(trimOrNull(req.eiin()));
        inst.setEstdYear(trimOrNull(req.estdYear()));
        inst.setInstitutionType(req.institutionType() != null && !req.institutionType().isBlank()
                ? req.institutionType().trim().toUpperCase(Locale.ROOT) : "SCHOOL");
        inst.setDefaultMedium(req.defaultMedium() != null && !req.defaultMedium().isBlank()
                ? req.defaultMedium().trim() : "বাংলা");
        inst.setDefaultShift(req.defaultShift() != null && !req.defaultShift().isBlank()
                ? req.defaultShift().trim() : "দিবা");
        inst.setHeadTitleBn(req.headTitleBn() != null && !req.headTitleBn().isBlank()
                ? req.headTitleBn().trim() : "প্রধান শিক্ষক / অধ্যক্ষ");
        inst.setHeadTitleEn(req.headTitleEn() != null && !req.headTitleEn().isBlank()
                ? req.headTitleEn().trim() : "Principal / Headmaster");
        inst.setThemeColor(req.themeColor() == null || req.themeColor().isBlank()
                ? null : req.themeColor().trim().toUpperCase(Locale.ROOT));
        inst.setDefaultInstitution(req.defaultInstitution());
        inst.setActive(req.active());
    }

    private void clearDefault() {
        for (Institution item : institutionRepository.findAll()) {
            if (item.isDefaultInstitution()) {
                item.setDefaultInstitution(false);
            }
        }
    }

    private Institution find(Long id) {
        return institutionRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("প্রতিষ্ঠান/ব্রাঞ্চ পাওয়া যায়নি"));
    }

    private Institution virtualFallback() {
        Institution inst = new Institution();
        inst.setCode("MAIN");
        inst.setName(fallbackProperties.getName());
        inst.setAddress(fallbackProperties.getAddress());
        inst.setPhone(fallbackProperties.getPhone());
        inst.setDefaultInstitution(true);
        inst.setActive(true);
        return inst;
    }

    private static String getAssetPath(Institution inst, InstitutionAssetKind kind) {
        return switch (kind) {
            case LOGO -> inst.getLogoPath();
            case WATERMARK -> inst.getWatermarkPath();
            case SIGNATURE -> inst.getSignaturePath();
            case SEAL -> inst.getSealPath();
        };
    }

    private static void setAssetPath(Institution inst, InstitutionAssetKind kind, String path) {
        switch (kind) {
            case LOGO -> inst.setLogoPath(path);
            case WATERMARK -> inst.setWatermarkPath(path);
            case SIGNATURE -> inst.setSignaturePath(path);
            case SEAL -> inst.setSealPath(path);
        }
    }

    private static String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
