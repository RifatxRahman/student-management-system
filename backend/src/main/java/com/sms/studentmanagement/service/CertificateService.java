package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.CertificateDtos.CertificatePreviewResponse;
import com.sms.studentmanagement.dto.CertificateDtos.CertificatePrintBundle;
import com.sms.studentmanagement.dto.CertificateDtos.CertificateSummary;
import com.sms.studentmanagement.dto.CertificateDtos.IssueCertificateRequest;
import com.sms.studentmanagement.dto.CertificateDtos.PublicVerificationResponse;
import com.sms.studentmanagement.dto.InstitutionDtos.DocumentTemplateResponse;
import com.sms.studentmanagement.dto.InstitutionDtos.InstitutionResponse;
import com.sms.studentmanagement.dto.PageResponse;
import com.sms.studentmanagement.dto.StudentResultDtos.StudentResultSummary;
import com.sms.studentmanagement.entity.CertificateType;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.ExamResult;
import com.sms.studentmanagement.entity.GuardianRelation;
import com.sms.studentmanagement.entity.Institution;
import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.entity.InvoiceStatus;
import com.sms.studentmanagement.entity.IssuedCertificate;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamResultRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.IssuedCertificateRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.util.QrCodeSvg;
import com.sms.studentmanagement.util.QrCodeSvg.QrData;
import com.sms.studentmanagement.util.SearchTerms;
import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CertificateService {

    private static final DateTimeFormatter DOB_FMT = DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.ENGLISH);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    /** অটো সিরিয়ালের ফরম্যাট, যেমন TM-2026-0007। */
    /** PERF-02: সনদের রেজিস্ট্রিতে এক পাতায় সর্বোচ্চ কত সারি। */
    private static final int MAX_PAGE_SIZE = 200;
    private static final Pattern SERIAL_PATTERN = Pattern.compile("^([A-Z]{2}-[0-9]{4})-([0-9]{1,9})$");

    private final IssuedCertificateRepository certificateRepository;
    private final StudentRepository studentRepository;
    private final StudentGuardianRepository studentGuardianRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ExamResultRepository examResultRepository;
    private final InvoiceRepository invoiceRepository;
    private final StudentResultService studentResultService;
    private final InstitutionService institutionService;
    private final DocumentTemplateService templateService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public CertificatePreviewResponse preview(
            Long studentId, CertificateType certType, Long institutionId, Long templateId, Long examResultId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new NotFoundException("শিক্ষার্থী পাওয়া যায়নি"));
        Institution institution = institutionService.resolveOrDefault(institutionId);
        DocumentTemplateResponse template = templateService.resolveTemplate(
                institution.getId(), certType.toDocumentType(), templateId);

        String fatherName = null;
        String motherName = null;
        for (StudentGuardian sg : studentGuardianRepository.findAllWithGuardian(studentId)) {
            if (sg.getRelation() == GuardianRelation.FATHER && fatherName == null) {
                fatherName = sg.getGuardian().getFullName();
            } else if (sg.getRelation() == GuardianRelation.MOTHER && motherName == null) {
                motherName = sg.getGuardian().getFullName();
            }
        }

        List<Enrollment> enrollments = enrollmentRepository.findAllByStudent(studentId);
        Enrollment latestEnrollment = enrollments.isEmpty() ? null : enrollments.get(0);

        List<StudentResultSummary> history = studentResultService.history(studentId);
        StudentResultSummary chosenResult = null;
        if (examResultId != null) {
            chosenResult = history.stream()
                    .filter(r -> r.resultId().equals(examResultId))
                    .findFirst()
                    .orElse(null);
        }
        if (chosenResult == null && !history.isEmpty()) {
            chosenResult = history.get(0);
        }

        BigDecimal dueTotal = BigDecimal.ZERO;
        int unpaidCount = 0;
        for (Invoice inv : invoiceRepository.findByStudentId(studentId)) {
            if (inv.getStatus() != InvoiceStatus.CANCELLED
                    && inv.getDueAmount() != null
                    && inv.getDueAmount().signum() > 0) {
                dueTotal = dueTotal.add(inv.getDueAmount());
                unpaidCount++;
            }
        }
        boolean duesCleared = dueTotal.signum() == 0;

        String className = chosenResult != null
                ? chosenResult.className()
                : (latestEnrollment != null ? latestEnrollment.getSchoolClass().getName() : "");
        String sectionName = chosenResult != null
                ? chosenResult.sectionName()
                : (latestEnrollment != null ? latestEnrollment.getSection().getName() : "");
        String sessionName = chosenResult != null
                ? chosenResult.sessionName()
                : (latestEnrollment != null ? latestEnrollment.getSession().getName() : String.valueOf(LocalDate.now().getYear()));
        Integer rollNumber = chosenResult != null
                ? chosenResult.rollNumber()
                : (latestEnrollment != null ? latestEnrollment.getRollNumber() : null);

        String rawBody = extractBodyTemplate(template.configJson());
        String duesStatement = duesCleared
                ? "He/She has cleared all dues of the institution."
                : "Total outstanding dues at issue: Tk " + dueTotal.stripTrailingZeros().toPlainString() + ".";

        String dobFormatted = student.getDateOfBirth() != null ? student.getDateOfBirth().format(DOB_FMT) : "—";
        String renderedBody = rawBody
                .replace("{{student_name}}", safe(student.getFullName()))
                .replace("{{student_code}}", safe(student.getStudentCode()))
                .replace("{{father_name}}", fatherName != null ? fatherName : "—")
                .replace("{{mother_name}}", motherName != null ? motherName : "—")
                .replace("{{class_name}}", safe(className))
                .replace("{{section_name}}", safe(sectionName))
                .replace("{{session_name}}", safe(sessionName))
                .replace("{{roll_number}}", rollNumber != null ? String.valueOf(rollNumber) : "—")
                .replace("{{exam_name}}", chosenResult != null ? chosenResult.examName() : "Annual Examination")
                .replace("{{gpa}}", chosenResult != null && chosenResult.gpa() != null ? chosenResult.gpa().toString() : "—")
                .replace("{{grade}}", chosenResult != null && chosenResult.grade() != null ? chosenResult.grade() : "—")
                .replace("{{dob}}", dobFormatted)
                .replace("{{address}}", student.getAddress() != null && !student.getAddress().isBlank() ? student.getAddress() : "—")
                .replace("{{dues_statement}}", duesStatement);

        String suggestedSerial = peekNextSerialNumber(certType);

        return new CertificatePreviewResponse(
                InstitutionResponse.from(institution),
                template,
                certType,
                student.getId(),
                student.getStudentCode(),
                student.getFullName(),
                fatherName,
                motherName,
                student.getDateOfBirth(),
                student.getAddress(),
                latestEnrollment != null ? latestEnrollment.getId() : null,
                className,
                sectionName,
                sessionName,
                rollNumber,
                chosenResult != null ? chosenResult.resultId() : null,
                chosenResult != null ? chosenResult.examName() : null,
                chosenResult != null ? chosenResult.gpa() : null,
                chosenResult != null ? chosenResult.grade() : null,
                dueTotal,
                unpaidCount,
                duesCleared,
                suggestedSerial,
                renderedBody,
                history);
    }

    @Transactional
    public CertificateSummary issue(IssueCertificateRequest req, String issuedByUsername) {
        Student student = studentRepository.findById(req.studentId())
                .orElseThrow(() -> new NotFoundException("শিক্ষার্থী পাওয়া যায়নি"));
        Institution institution = institutionService.resolveOrDefault(req.institutionId());

        BigDecimal dueTotal = BigDecimal.ZERO;
        for (Invoice inv : invoiceRepository.findByStudentId(student.getId())) {
            if (inv.getStatus() != InvoiceStatus.CANCELLED
                    && inv.getDueAmount() != null
                    && inv.getDueAmount().signum() > 0) {
                dueTotal = dueTotal.add(inv.getDueAmount());
            }
        }
        boolean duesCleared = dueTotal.signum() == 0;
        if (req.certificateType() == CertificateType.TRANSFER_CERTIFICATE
                && !duesCleared
                && !req.ignoreDuesWarning()) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "এই শিক্ষার্থীর ৳" + dueTotal.stripTrailingZeros().toPlainString()
                            + " বকেয়া রয়েছে। TC ইস্যু করতে বকেয়া পরিশোধ করুন অথবা 'বকেয়া থাকা সত্ত্বেও ইস্যু' টিক দিন।");
        }

        String serial;
        if (req.serialNumber() != null && !req.serialNumber().isBlank()) {
            serial = req.serialNumber().trim();
            if (certificateRepository.existsBySerialNumber(serial)) {
                throw new ApiException(HttpStatus.CONFLICT, "এই সিরিয়াল নম্বর আগে থেকেই ব্যবহৃত হয়েছে: " + serial);
            }
            adoptManualSequence(serial);
        } else {
            serial = nextSerialNumber(req.certificateType());
        }

        String fatherName = null;
        String motherName = null;
        for (StudentGuardian sg : studentGuardianRepository.findAllWithGuardian(student.getId())) {
            if (sg.getRelation() == GuardianRelation.FATHER && fatherName == null) {
                fatherName = sg.getGuardian().getFullName();
            } else if (sg.getRelation() == GuardianRelation.MOTHER && motherName == null) {
                motherName = sg.getGuardian().getFullName();
            }
        }

        Enrollment enrollment = req.enrollmentId() != null
                ? enrollmentRepository.findById(req.enrollmentId()).orElse(null)
                : enrollmentRepository.findAllByStudent(student.getId()).stream().findFirst().orElse(null);

        ExamResult result = req.examResultId() != null
                ? examResultRepository.findById(req.examResultId()).orElse(null)
                : null;

        IssuedCertificate cert = new IssuedCertificate();
        cert.setInstitution(institution);
        cert.setStudent(student);
        cert.setEnrollment(enrollment);
        cert.setExamResult(result);
        cert.setCertificateType(req.certificateType());
        cert.setSerialNumber(serial);
        cert.setVerificationCode(generateVerificationCode());
        cert.setIssueDate(req.issueDate() != null ? req.issueDate() : LocalDate.now());
        cert.setStudentName(student.getFullName());
        cert.setStudentCode(student.getStudentCode());
        cert.setFatherName(fatherName);
        cert.setMotherName(motherName);
        cert.setDateOfBirth(student.getDateOfBirth());
        cert.setAddress(student.getAddress());

        if (result != null) {
            cert.setExamName(result.getExam().getName());
            cert.setGpa(result.getGpa());
            cert.setGrade(result.getGrade());
            cert.setClassName(result.getExam().getSchoolClass().getName());
            cert.setSessionName(result.getExam().getSession().getName());
            cert.setSectionName(result.getEnrollment().getSection().getName());
            cert.setRollNumber(result.getEnrollment().getRollNumber());
        } else if (enrollment != null) {
            cert.setClassName(enrollment.getSchoolClass().getName());
            cert.setSectionName(enrollment.getSection().getName());
            cert.setSessionName(enrollment.getSession().getName());
            cert.setRollNumber(enrollment.getRollNumber());
        }

        cert.setDueAmountAtIssue(dueTotal);
        cert.setDuesCleared(duesCleared);
        cert.setRenderedBody(req.renderedBody().trim());
        cert.setRemarks(req.remarks() != null && !req.remarks().isBlank() ? req.remarks().trim() : null);
        cert.setIssuedBy(issuedByUsername);

        IssuedCertificate saved = certificateRepository.saveAndFlush(cert);
        auditService.log("CERTIFICATE_ISSUED", "CERTIFICATE", saved.getId(),
                saved.getCertificateType() + " · " + saved.getSerialNumber() + " · " + saved.getStudentCode());
        return CertificateSummary.from(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<CertificateSummary> list(
            Long studentId, CertificateType certType, String q, int page, int size) {
        String query = SearchTerms.clean(q);
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<IssuedCertificate> result = certificateRepository.searchPage(studentId, certType, query, pageable);
        return PageResponse.of(result, result.stream().map(CertificateSummary::from).toList());
    }

    @Transactional(readOnly = true)
    public CertificatePrintBundle getPrintBundle(Long id, Long institutionId, Long templateId, String verifyBaseUrl) {
        IssuedCertificate cert = certificateRepository.findByIdWithRefs(id)
                .orElseThrow(() -> new NotFoundException("সার্টিফিকেট পাওয়া যায়নি"));
        Institution institution = institutionId != null
                ? institutionService.resolveOrDefault(institutionId)
                : cert.getInstitution();
        DocumentTemplateResponse template = templateService.resolveTemplate(
                institution.getId(), cert.getCertificateType().toDocumentType(), templateId);

        String qrPayload = (verifyBaseUrl != null && !verifyBaseUrl.isBlank()
                ? verifyBaseUrl.replaceAll("/$", "")
                : "") + "/verify/" + cert.getVerificationCode();
        QrData qr = QrCodeSvg.generate(qrPayload);

        return new CertificatePrintBundle(
                CertificateSummary.from(cert),
                InstitutionResponse.from(institution),
                template,
                cert.getFatherName(),
                cert.getMotherName(),
                cert.getDateOfBirth(),
                cert.getAddress(),
                cert.getSessionName(),
                cert.getExamName(),
                cert.getRenderedBody(),
                cert.getRemarks(),
                qr.size(),
                qr.pathData());
    }

    @Transactional
    public CertificateSummary revoke(Long id, String reason) {
        IssuedCertificate cert = certificateRepository.findByIdWithRefs(id)
                .orElseThrow(() -> new NotFoundException("সার্টিফিকেট পাওয়া যায়নি"));
        cert.setRevoked(true);
        cert.setRevokedReason(reason.trim());
        certificateRepository.flush();
        auditService.log("CERTIFICATE_REVOKED", "CERTIFICATE", cert.getId(),
                cert.getSerialNumber() + " | " + reason.trim());
        return CertificateSummary.from(cert);
    }

    @Transactional(readOnly = true)
    public PublicVerificationResponse verifyPublic(String verificationCode) {
        String code = verificationCode == null ? "" : verificationCode.trim().toUpperCase(Locale.ROOT);
        IssuedCertificate cert = certificateRepository.findByVerificationCodeWithInstitution(code).orElse(null);
        if (cert == null) {
            return new PublicVerificationResponse(
                    false, false, false, null, null, null, null, null, null, code,
                    null, null, null, null);
        }
        return new PublicVerificationResponse(
                true,
                !cert.isRevoked(),
                cert.isRevoked(),
                cert.getRevokedReason(),
                cert.getInstitution().getName(),
                cert.getInstitution().getAddress(),
                cert.getCertificateType().name(),
                cert.getCertificateType().getBanglaLabel(),
                cert.getSerialNumber(),
                cert.getVerificationCode(),
                cert.getIssueDate(),
                cert.getStudentName(),
                cert.getClassName(),
                cert.getExamName());
    }

    /** period key, যেমন TM-2026 — এখানেই suffix যোগ হয় না। */
    private static String serialPeriodKey(CertificateType type) {
        return type.getSerialPrefix() + "-" + LocalDate.now().getYear();
    }

    /**
     * ইস্যুর সময়েই নম্বর নির্ধারিত হয় — atomic increment, তাই সমান্তরাল ইস্যুতে
     * একই সিরিয়াল দুবার আসে না। নম্বর আর ফেরত যায় না (ফাঁক থাকতে পারে)।
     */
    String nextSerialNumber(CertificateType type) {
        String periodKey = serialPeriodKey(type);
        certificateRepository.incrementCertificateSequence(periodKey);
        return serialNumber(periodKey, certificateRepository.lastIssuedSequenceValue());
    }

    /** preview-এর জন্য আন্দাজ — কোনো নম্বর খরচ করে না। */
    private String peekNextSerialNumber(CertificateType type) {
        String periodKey = serialPeriodKey(type);
        int used = certificateRepository.findCertificateSequenceValue(periodKey).orElse(0);
        return serialNumber(periodKey, used + 1);
    }

    /**
     * ম্যানুয়াল সিরিয়াল অটো ফরম্যাটে হলে counter-টাও ওই নম্বর পর্যন্ত এগিয়ে দেওয়া হয়।
     * নাহলে পরে অটো নম্বর ওই সিরিয়ালে পৌঁছে UNIQUE constraint-এ ব্যর্থ হতো।
     */
    void adoptManualSequence(String serial) {
        Matcher matcher = SERIAL_PATTERN.matcher(serial);
        if (matcher.matches()) {
            certificateRepository.adoptCertificateSequence(
                    matcher.group(1), Integer.parseInt(matcher.group(2)));
        }
    }

    private static String serialNumber(String periodKey, long value) {
        return periodKey + "-" + String.format("%04d", value);
    }

    private static String generateVerificationCode() {
        StringBuilder sb = new StringBuilder("VER-");
        for (int i = 0; i < 10; i++) {
            sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
        }
        return sb.toString();
    }

    private static String extractBodyTemplate(String configJson) {
        if (configJson == null || configJson.isBlank()) {
            return "";
        }
        try {
            Map<String, Object> map = JsonParserFactory.getJsonParser().parseMap(configJson);
            Object val = map.get("bodyTemplate");
            return val != null ? String.valueOf(val) : "";
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static String safe(String val) {
        return val != null ? val : "";
    }
}
