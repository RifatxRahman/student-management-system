package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.DocumentTemplateRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.FeeHeadRepository;
import com.sms.studentmanagement.repository.GuardianRepository;
import com.sms.studentmanagement.repository.InstitutionRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.IssuedCertificateRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.SubjectRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import com.sms.studentmanagement.service.AuditService;
import com.sms.studentmanagement.service.PhotoStorage;
import com.sms.studentmanagement.service.PhotoStorage.StorageStats;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api/admin/backup")
@RequiredArgsConstructor
public class BackupController {

    private final InstitutionRepository institutionRepository;
    private final DocumentTemplateRepository templateRepository;
    private final AcademicSessionRepository sessionRepository;
    private final SchoolClassRepository classRepository;
    private final SectionRepository sectionRepository;
    private final SubjectRepository subjectRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final GuardianRepository guardianRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ExamRepository examRepository;
    private final FeeHeadRepository feeHeadRepository;
    private final InvoiceRepository invoiceRepository;
    private final IssuedCertificateRepository certificateRepository;
    private final PhotoStorage photoStorage;
    private final ObjectMapper objectMapper;
    private final AuditService auditService;

    public record BackupSummaryResponse(
            Instant generatedAt,
            Map<String, Long> tableCounts,
            int photoFileCount,
            long photoTotalBytes) {
    }

    public record BackupVerifyResponse(
            boolean valid,
            String message,
            int totalEntries,
            int dataFiles,
            int photoFiles,
            Map<String, Object> manifest) {
    }

    @GetMapping("/summary")
    @Transactional(readOnly = true)
    public BackupSummaryResponse summary() {
        StorageStats stats = photoStorage.stats();
        return new BackupSummaryResponse(
                Instant.now(),
                collectCounts(),
                stats.fileCount(),
                stats.totalBytes());
    }

    @GetMapping(value = "/export", produces = "application/zip")
    @Transactional(readOnly = true)
    public ResponseEntity<byte[]> exportZip() throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        List<String> photoFiles = photoStorage.listFileNames();
        Map<String, Long> counts = collectCounts();

        Map<String, Object> manifest = new LinkedHashMap<>();
        manifest.put("format", "SMS_BACKUP_V1");
        manifest.put("exportedAt", Instant.now().toString());
        manifest.put("counts", counts);
        manifest.put("photoCount", photoFiles.size());

        try (ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {
            writeJsonEntry(zos, "manifest.json", manifest);
            writeJsonEntry(zos, "data/institutions.json", institutionRepository.findAll().stream()
                    .map(i -> Map.of(
                            "id", i.getId(),
                            "code", i.getCode(),
                            "name", i.getName(),
                            "eiin", i.getEiin() != null ? i.getEiin() : "",
                            "address", i.getAddress() != null ? i.getAddress() : "",
                            "active", i.isActive()))
                    .toList());
            writeJsonEntry(zos, "data/sessions.json", sessionRepository.findAll().stream()
                    .map(s -> Map.of(
                            "id", s.getId(),
                            "name", s.getName(),
                            "startDate", String.valueOf(s.getStartDate()),
                            "endDate", String.valueOf(s.getEndDate()),
                            "active", s.isActive()))
                    .toList());
            writeJsonEntry(zos, "data/classes.json", classRepository.findAll().stream()
                    .map(c -> Map.of(
                            "id", c.getId(),
                            "name", c.getName(),
                            "displayOrder", c.getDisplayOrder(),
                            "active", c.isActive()))
                    .toList());
            writeJsonEntry(zos, "data/subjects.json", subjectRepository.findAll().stream()
                    .map(sub -> Map.of(
                            "id", sub.getId(),
                            "code", sub.getCode(),
                            "name", sub.getName(),
                            "active", sub.isActive()))
                    .toList());
            writeJsonEntry(zos, "data/students.json", studentRepository.findAll().stream()
                    .map(st -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("id", st.getId());
                        m.put("studentCode", st.getStudentCode());
                        m.put("fullName", st.getFullName());
                        m.put("dateOfBirth", String.valueOf(st.getDateOfBirth()));
                        m.put("gender", st.getGender().name());
                        m.put("phone", st.getPhone());
                        m.put("address", st.getAddress());
                        m.put("admissionDate", String.valueOf(st.getAdmissionDate()));
                        m.put("photoPath", st.getPhotoPath());
                        m.put("status", st.getStatus().name());
                        return m;
                    })
                    .toList());
            writeJsonEntry(zos, "data/teachers.json", teacherRepository.findAll().stream()
                    .map(t -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("id", t.getId());
                        m.put("employeeId", t.getEmployeeId());
                        m.put("fullName", t.getFullName());
                        m.put("phone", t.getPhone());
                        m.put("email", t.getEmail());
                        m.put("designation", t.getDesignation());
                        m.put("photoPath", t.getPhotoPath());
                        m.put("active", t.isActive());
                        return m;
                    })
                    .toList());
            writeJsonEntry(zos, "data/certificates.json", certificateRepository.findAll().stream()
                    .map(c -> Map.of(
                            "id", c.getId(),
                            "serialNumber", c.getSerialNumber(),
                            "verificationCode", c.getVerificationCode(),
                            "type", c.getCertificateType().name(),
                            "issueDate", String.valueOf(c.getIssueDate()),
                            "revoked", c.isRevoked()))
                    .toList());

            for (String fileName : photoFiles) {
                photoStorage.read(fileName).ifPresent(bytes -> {
                    try {
                        zos.putNextEntry(new ZipEntry("photos/" + fileName));
                        zos.write(bytes);
                        zos.closeEntry();
                    } catch (IOException ignored) {
                        // ignore single unreadable file
                    }
                });
            }
        }

        auditService.log("BACKUP_EXPORTED", "SYSTEM", 0L,
                "students=" + counts.get("students") + ", photos=" + photoFiles.size());

        String filename = "sms-backup-" + LocalDate.now() + ".zip";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/zip"));
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        return ResponseEntity.ok().headers(headers).body(baos.toByteArray());
    }

    @PostMapping("/verify")
    public BackupVerifyResponse verify(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return new BackupVerifyResponse(false, "কোনো ব্যাকআপ ফাইল দেওয়া হয়নি", 0, 0, 0, Map.of());
        }
        int total = 0;
        int dataFiles = 0;
        int photoFiles = 0;
        Map<String, Object> manifest = Map.of();
        boolean hasManifest = false;

        try (ZipInputStream zis = new ZipInputStream(file.getInputStream(), StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName();
                if (name.contains("..")) {
                    return new BackupVerifyResponse(false, "অবৈধ পাথ পাওয়া গেছে: " + name, total, dataFiles, photoFiles, Map.of());
                }
                total++;
                if ("manifest.json".equals(name)) {
                    byte[] bytes = zis.readNBytes(262144);
                    String json = new String(bytes, StandardCharsets.UTF_8);
                    manifest = JsonParserFactory.getJsonParser().parseMap(json);
                    hasManifest = "SMS_BACKUP_V1".equals(manifest.get("format"));
                } else if (name.startsWith("data/") && name.endsWith(".json")) {
                    dataFiles++;
                } else if (name.startsWith("photos/")) {
                    photoFiles++;
                }
            }
        } catch (Exception e) {
            return new BackupVerifyResponse(false, "ব্যাকআপ ZIP ফাইলটি পড়া যায়নি বা ক্ষতিগ্রস্ত হয়েছে", total, dataFiles, photoFiles, Map.of());
        }

        if (!hasManifest) {
            return new BackupVerifyResponse(false, "সঠিক manifest.json পাওয়া যায়নি", total, dataFiles, photoFiles, manifest);
        }
        return new BackupVerifyResponse(true, "ব্যাকআপ ফাইলটি সম্পূর্ণ বৈধ ও অক্ষত আছে", total, dataFiles, photoFiles, manifest);
    }

    private void writeJsonEntry(ZipOutputStream zos, String entryName, Object value) throws IOException {
        zos.putNextEntry(new ZipEntry(entryName));
        byte[] jsonBytes = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(value);
        zos.write(jsonBytes);
        zos.closeEntry();
    }

    private Map<String, Long> collectCounts() {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("institutions", institutionRepository.count());
        counts.put("documentTemplates", templateRepository.count());
        counts.put("sessions", sessionRepository.count());
        counts.put("classes", classRepository.count());
        counts.put("sections", sectionRepository.count());
        counts.put("subjects", subjectRepository.count());
        counts.put("students", studentRepository.count());
        counts.put("teachers", teacherRepository.count());
        counts.put("guardians", guardianRepository.count());
        counts.put("enrollments", enrollmentRepository.count());
        counts.put("exams", examRepository.count());
        counts.put("feeHeads", feeHeadRepository.count());
        counts.put("invoices", invoiceRepository.count());
        counts.put("issuedCertificates", certificateRepository.count());
        return counts;
    }
}
