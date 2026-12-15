package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.entity.DocumentTemplate;
import com.sms.studentmanagement.entity.DocumentType;
import com.sms.studentmanagement.entity.Institution;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class InstitutionDtos {

    private InstitutionDtos() {
    }

    public record InstitutionRequest(
            @NotBlank @Size(max = 30) String code,
            @NotBlank @Size(max = 150) String name,
            @Size(max = 150) String nameEn,
            @Size(max = 255) String address,
            @Size(max = 255) String addressEn,
            @Size(max = 50) String phone,
            @Size(max = 120) String email,
            @Size(max = 150) String website,
            @Size(max = 30) String eiin,
            @Size(max = 20) String estdYear,
            @Size(max = 30) String institutionType,
            @Size(max = 40) String defaultMedium,
            @Size(max = 40) String defaultShift,
            @Size(max = 80) String headTitleBn,
            @Size(max = 80) String headTitleEn,
            @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "থিম রঙ #RRGGBB ফরম্যাটে দিন")
            String themeColor,
            boolean defaultInstitution,
            boolean active) {
    }

    public record InstitutionResponse(
            Long id,
            String code,
            String name,
            String nameEn,
            String address,
            String addressEn,
            String phone,
            String email,
            String website,
            String eiin,
            String estdYear,
            String institutionType,
            String defaultMedium,
            String defaultShift,
            String headTitleBn,
            String headTitleEn,
            String themeColor,
            boolean hasLogo,
            boolean hasWatermark,
            boolean hasSignature,
            boolean hasSeal,
            boolean defaultInstitution,
            boolean active) {

        public static InstitutionResponse from(Institution i) {
            return new InstitutionResponse(
                    i.getId(),
                    i.getCode(),
                    i.getName(),
                    i.getNameEn(),
                    i.getAddress(),
                    i.getAddressEn(),
                    i.getPhone(),
                    i.getEmail(),
                    i.getWebsite(),
                    i.getEiin(),
                    i.getEstdYear(),
                    i.getInstitutionType(),
                    i.getDefaultMedium(),
                    i.getDefaultShift(),
                    i.getHeadTitleBn(),
                    i.getHeadTitleEn(),
                    i.getThemeColor(),
                    i.getLogoPath() != null && !i.getLogoPath().isBlank(),
                    i.getWatermarkPath() != null && !i.getWatermarkPath().isBlank(),
                    i.getSignaturePath() != null && !i.getSignaturePath().isBlank(),
                    i.getSealPath() != null && !i.getSealPath().isBlank(),
                    i.isDefaultInstitution(),
                    i.isActive());
        }
    }

    public record DocumentTemplateRequest(
            @NotNull Long institutionId,
            @NotNull DocumentType docType,
            @NotBlank @Size(max = 100) String name,
            @Size(max = 50) String presetKey,
            boolean defaultTemplate,
            boolean active,
            @NotBlank String configJson) {
    }

    public record DocumentTemplateResponse(
            Long id,
            Long institutionId,
            DocumentType docType,
            String name,
            String presetKey,
            boolean defaultTemplate,
            boolean active,
            String configJson) {

        public static DocumentTemplateResponse from(DocumentTemplate t) {
            return new DocumentTemplateResponse(
                    t.getId(),
                    t.getInstitution().getId(),
                    t.getDocType(),
                    t.getName(),
                    t.getPresetKey(),
                    t.isDefaultTemplate(),
                    t.isActive(),
                    t.getConfigJson());
        }
    }
}
