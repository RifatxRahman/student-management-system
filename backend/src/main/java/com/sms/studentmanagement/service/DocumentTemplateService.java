package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.InstitutionDtos.DocumentTemplateRequest;
import com.sms.studentmanagement.dto.InstitutionDtos.DocumentTemplateResponse;
import com.sms.studentmanagement.entity.DocumentTemplate;
import com.sms.studentmanagement.entity.DocumentType;
import com.sms.studentmanagement.entity.Institution;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.DocumentTemplateRepository;
import com.sms.studentmanagement.repository.InstitutionRepository;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DocumentTemplateService {

    private final DocumentTemplateRepository templateRepository;
    private final InstitutionRepository institutionRepository;
    private final AuditService auditService;

    private static final Map<DocumentType, String> DEFAULT_CONFIGS = Map.ofEntries(
            Map.entry(DocumentType.MARKSHEET,
                    "{\"language\":\"BILINGUAL\",\"borderStyle\":\"classic\",\"accentColor\":\"#212121\",\"titleText\":\"একাডেমিক ট্রান্সক্রিপ্ট / Marks Sheet\",\"showLogo\":true,\"showWatermark\":true,\"showStudentPhoto\":true,\"showFatherMother\":true,\"showGradeScaleTop\":true,\"showHighestMarks\":true,\"showAttendance\":true,\"showComments\":true,\"showQr\":false,\"showDigitalSignature\":true,\"leftSignatureLabel\":\"অভিভাবকের স্বাক্ষর\",\"centerSignatureLabel\":\"শ্রেণি শিক্ষকের স্বাক্ষর\",\"rightSignatureLabel\":\"প্রধান শিক্ষক / অধ্যক্ষের স্বাক্ষর\",\"footerNote\":\"Powered by Student Management System\"}"),
            Map.entry(DocumentType.COMBINED_MARKSHEET,
                    "{\"language\":\"EN\",\"borderStyle\":\"classic\",\"accentColor\":\"#212121\",\"titleText\":\"Marks Sheet (Grand Final)\",\"showLogo\":true,\"showWatermark\":true,\"showStudentPhoto\":true,\"showGradeScaleTop\":true,\"showAttendance\":true,\"showComments\":true,\"showDigitalSignature\":true,\"leftSignatureLabel\":\"Guardian's Signature\",\"centerSignatureLabel\":\"Class Teacher's Signature\",\"rightSignatureLabel\":\"Head Master's Signature\",\"footerNote\":\"Powered by Student Management System\"}"),
            Map.entry(DocumentType.RESULT_SUMMARY,
                    "{\"language\":\"EN\",\"borderStyle\":\"clean\",\"accentColor\":\"#1F9D55\",\"titleText\":\"Result Summary\",\"showLogo\":true,\"leftSignatureLabel\":\"Exam Controller\",\"rightSignatureLabel\":\"Principal / Headmaster\"}"),
            Map.entry(DocumentType.FEE_RECEIPT,
                    "{\"language\":\"BILINGUAL\",\"borderStyle\":\"clean\",\"accentColor\":\"#1F9D55\",\"titleText\":\"Fee Receipt / টাকা জমার রসিদ\",\"showLogo\":true,\"showWatermark\":false,\"showStudentPhoto\":true,\"showDigitalSignature\":true,\"leftSignatureLabel\":\"Accountant's Signature\",\"rightSignatureLabel\":\"Principal's Signature\",\"footerNote\":\"Powered by Student Management System\"}"),
            Map.entry(DocumentType.DUE_LIST,
                    "{\"language\":\"BILINGUAL\",\"borderStyle\":\"clean\",\"accentColor\":\"#1F9D55\",\"titleText\":\"Due List / বকেয়া তালিকা\",\"showLogo\":true,\"showStudentPhoto\":true,\"showPhone\":true}"),
            Map.entry(DocumentType.TEACHER_ATTENDANCE_REPORT,
                    "{\"language\":\"EN\",\"borderStyle\":\"clean\",\"accentColor\":\"#0E7490\",\"titleText\":\"Teacher Attendance Report Details\",\"showLogo\":true,\"showDigitalSignature\":true,\"leftSignatureLabel\":\"Office Assistant\",\"rightSignatureLabel\":\"Principal / Headmaster\"}"),
            Map.entry(DocumentType.ADMIT_CARD,
                    "{\"language\":\"BILINGUAL\",\"borderStyle\":\"classic\",\"accentColor\":\"#212121\",\"titleText\":\"প্রবেশপত্র / ADMIT CARD\",\"showLogo\":true,\"showWatermark\":false,\"showStudentPhoto\":true,\"showFatherMother\":false,\"showSubjects\":true,\"showInstructions\":true,\"showDigitalSignature\":true,\"leftSignatureLabel\":\"শ্রেণি শিক্ষকের স্বাক্ষর\",\"rightSignatureLabel\":\"অধ্যক্ষ / প্রধান শিক্ষকের স্বাক্ষর\",\"instructionsText\":\"১. পরীক্ষা শুরুর অন্তত ২০ মিনিট পূর্বে নিজ নিজ আসনে প্রবেশ করতে হবে।\\n২. পরীক্ষা কক্ষে মোবাইল ফোন বা অননুমোদিত ইলেকট্রনিক ডিভাইস বহন সম্পূর্ণ নিষিদ্ধ।\"}"),
            Map.entry(DocumentType.SEAT_PLAN,
                    "{\"language\":\"BILINGUAL\",\"borderStyle\":\"clean\",\"accentColor\":\"#374151\",\"titleText\":\"Seat Plan / আসন বিন্যাস\",\"showLogo\":true,\"showStudentPhoto\":true,\"cardsPerPage\":10,\"columns\":2}"),
            Map.entry(DocumentType.RESULT_SHEET,
                    "{\"language\":\"BN\",\"borderStyle\":\"clean\",\"accentColor\":\"#212121\",\"titleText\":\"শ্রেণিভিত্তিক ফলাফল (Result Sheet)\",\"showLogo\":true,\"showRemarks\":true,\"leftSignatureLabel\":\"শ্রেণি শিক্ষকের স্বাক্ষর\",\"centerSignatureLabel\":\"পরীক্ষা নিয়ন্ত্রকের স্বাক্ষর\",\"rightSignatureLabel\":\"অধ্যক্ষের স্বাক্ষর\"}"),
            Map.entry(DocumentType.TESTIMONIAL,
                    "{\"language\":\"EN\",\"borderStyle\":\"ornate\",\"accentColor\":\"#1E3A8A\",\"titleText\":\"Testimonial\",\"showLogo\":true,\"showWatermark\":true,\"showDigitalSignature\":true,\"rightSignatureLabel\":\"Headmaster / Principal Signature\",\"bodyTemplate\":\"It is hereby certified that {{student_name}}, son/daughter of {{father_name}} and {{mother_name}}, was a student of Class {{class_name}} of this institution. In the year {{session_name}}, he/she appeared in the {{exam_name}} from this institution and passed with Letter Grade {{grade}} and GPA {{gpa}}. His/Her Roll Number is {{roll_number}} and date of birth is {{dob}}.\\n\\nHe/She is a Bangladeshi by birth. To the best of my knowledge, he/she has not been involved in any anti-state activities.\\n\\nI wish him/her a bright future and all-round well-being, as he/she possesses good moral character.\"}"),
            Map.entry(DocumentType.TRANSFER_CERTIFICATE,
                    "{\"language\":\"EN\",\"borderStyle\":\"ornate\",\"accentColor\":\"#1E3A8A\",\"titleText\":\"Transfer Certificate\",\"showLogo\":true,\"showWatermark\":true,\"showDigitalSignature\":true,\"rightSignatureLabel\":\"Headmaster / Principal Signature\",\"bodyTemplate\":\"It is hereby certified that {{student_name}}, ID No. {{student_code}}, son/daughter of {{father_name}} and {{mother_name}}, resident of {{address}}, was a student of Class {{class_name}} in this institution. According to the admission register, his/her date of birth is {{dob}}. {{dues_statement}}\\n\\nHe/She is a Bangladeshi by birth. To the best of my knowledge, he/she has not been involved in any anti-state activities.\\n\\nI wish him/her a bright future and all-round well-being, as he/she possesses good moral character.\"}"),
            Map.entry(DocumentType.BONAFIDE_CERTIFICATE,
                    "{\"language\":\"EN\",\"borderStyle\":\"ornate\",\"accentColor\":\"#1E3A8A\",\"titleText\":\"To Whom It May Concern (Studentship Certificate)\",\"showLogo\":true,\"showWatermark\":true,\"showQr\":true,\"showDigitalSignature\":true,\"rightSignatureLabel\":\"Headmaster / Principal Signature\",\"bodyTemplate\":\"This is to certify that {{student_name}}, ID No. {{student_code}}, son/daughter of {{father_name}} and {{mother_name}}, is a regular bonafide student of Class {{class_name}}, Section {{section_name}} (Roll No. {{roll_number}}) in session {{session_name}} of this institution.\\n\\nAccording to our admission register, his/her date of birth is {{dob}}. He/She bears a good moral character and conducts himself/herself satisfactorily.\\n\\nI wish him/her every success in life.\"}"),
            Map.entry(DocumentType.STUDENT_ID_CARD,
                    "{\"language\":\"BILINGUAL\",\"borderStyle\":\"classic\",\"accentColor\":\"#212121\",\"titleText\":\"STUDENT IDENTITY CARD\",\"showLogo\":true,\"showStudentPhoto\":true,\"showFatherMother\":true,\"showPhone\":true,\"showQr\":true,\"showDigitalSignature\":true,\"cardsPerPage\":8,\"rightSignatureLabel\":\"Principal / Headmaster\"}"));

    @Transactional(readOnly = true)
    public List<DocumentTemplateResponse> list(Long institutionId, DocumentType docType) {
        if (institutionId == null) {
            Institution fallback = institutionRepository.findFirstByDefaultInstitutionTrueAndActiveTrueOrderByIdAsc()
                    .or(() -> institutionRepository.findFirstByActiveTrueOrderByIdAsc())
                    .orElse(null);
            if (fallback == null) {
                return List.of();
            }
            institutionId = fallback.getId();
        }
        List<DocumentTemplate> list = docType != null
                ? templateRepository.findByInstitutionIdAndDocTypeOrderByDefaultTemplateDescIdAsc(institutionId, docType)
                : templateRepository.findByInstitutionIdOrderByDocTypeAscDefaultTemplateDescIdAsc(institutionId);
        return list.stream().map(DocumentTemplateResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DocumentTemplateResponse resolveTemplate(Long institutionId, DocumentType docType, Long templateId) {
        if (templateId != null) {
            DocumentTemplate explicit = find(templateId);
            return DocumentTemplateResponse.from(explicit);
        }
        if (institutionId != null) {
            var found = templateRepository
                    .findFirstByInstitutionIdAndDocTypeAndDefaultTemplateTrueOrderByIdAsc(institutionId, docType)
                    .or(() -> templateRepository.findFirstByInstitutionIdAndDocTypeAndActiveTrueOrderByIdAsc(
                            institutionId, docType));
            if (found.isPresent()) {
                return DocumentTemplateResponse.from(found.get());
            }
        }
        String fallbackJson = DEFAULT_CONFIGS.getOrDefault(docType, "{}");
        return new DocumentTemplateResponse(null, institutionId, docType, "ডিফল্ট", "SYSTEM_DEFAULT", true, true,
                fallbackJson);
    }

    @Transactional
    public DocumentTemplateResponse create(DocumentTemplateRequest req) {
        Institution institution = institutionRepository.findById(req.institutionId())
                .orElseThrow(() -> new NotFoundException("প্রতিষ্ঠান পাওয়া যায়নি"));
        if (req.defaultTemplate()) {
            clearDefault(institution.getId(), req.docType());
        }
        DocumentTemplate tpl = new DocumentTemplate();
        tpl.setInstitution(institution);
        tpl.setDocType(req.docType());
        tpl.setName(req.name().trim());
        tpl.setPresetKey(req.presetKey() != null && !req.presetKey().isBlank() ? req.presetKey().trim() : "CUSTOM");
        tpl.setDefaultTemplate(req.defaultTemplate());
        tpl.setActive(req.active());
        tpl.setConfigJson(req.configJson());

        DocumentTemplate saved = templateRepository.saveAndFlush(tpl);
        auditService.log("TEMPLATE_CREATED", "DOCUMENT_TEMPLATE", saved.getId(),
                saved.getDocType() + " · " + saved.getName());
        return DocumentTemplateResponse.from(saved);
    }

    @Transactional
    public DocumentTemplateResponse update(Long id, DocumentTemplateRequest req) {
        DocumentTemplate tpl = find(id);
        if (req.defaultTemplate()) {
            clearDefault(tpl.getInstitution().getId(), req.docType());
        }
        tpl.setName(req.name().trim());
        tpl.setPresetKey(req.presetKey() != null && !req.presetKey().isBlank() ? req.presetKey().trim() : tpl.getPresetKey());
        tpl.setDefaultTemplate(req.defaultTemplate());
        tpl.setActive(req.active());
        tpl.setConfigJson(req.configJson());
        templateRepository.flush();
        auditService.log("TEMPLATE_UPDATED", "DOCUMENT_TEMPLATE", tpl.getId(),
                tpl.getDocType() + " · " + tpl.getName());
        return DocumentTemplateResponse.from(tpl);
    }

    @Transactional
    public DocumentTemplateResponse setDefault(Long id) {
        DocumentTemplate tpl = find(id);
        clearDefault(tpl.getInstitution().getId(), tpl.getDocType());
        tpl.setDefaultTemplate(true);
        tpl.setActive(true);
        templateRepository.flush();
        auditService.log("TEMPLATE_DEFAULT_SET", "DOCUMENT_TEMPLATE", tpl.getId(),
                tpl.getDocType() + " · " + tpl.getName());
        return DocumentTemplateResponse.from(tpl);
    }

    @Transactional
    public void delete(Long id) {
        DocumentTemplate tpl = find(id);
        if (tpl.isDefaultTemplate()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "ডিফল্ট টেমপ্লেট সরাসরি মুছা যাবে না। আগে অন্য একটি টেমপ্লেট ডিফল্ট করুন");
        }
        templateRepository.delete(tpl);
        auditService.log("TEMPLATE_DELETED", "DOCUMENT_TEMPLATE", id, tpl.getName());
    }

    @Transactional
    public void seedDefaultsForInstitution(Institution institution) {
        for (Map.Entry<DocumentType, String> entry : DEFAULT_CONFIGS.entrySet()) {
            DocumentTemplate tpl = new DocumentTemplate();
            tpl.setInstitution(institution);
            tpl.setDocType(entry.getKey());
            tpl.setName("স্ট্যান্ডার্ড " + entry.getKey().name());
            tpl.setPresetKey("CLASSIC_BORDER");
            tpl.setDefaultTemplate(true);
            tpl.setActive(true);
            tpl.setConfigJson(entry.getValue());
            templateRepository.save(tpl);
        }
    }

    private void clearDefault(Long institutionId, DocumentType docType) {
        List<DocumentTemplate> existing = templateRepository
                .findByInstitutionIdAndDocTypeOrderByDefaultTemplateDescIdAsc(institutionId, docType);
        for (DocumentTemplate item : existing) {
            if (item.isDefaultTemplate()) {
                item.setDefaultTemplate(false);
            }
        }
    }

    private DocumentTemplate find(Long id) {
        return templateRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("ডকুমেন্ট টেমপ্লেট পাওয়া যায়নি"));
    }
}
