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
import com.sms.studentmanagement.service.BackupEncryptionService;
import com.sms.studentmanagement.service.BackupScheduler;
import com.sms.studentmanagement.service.DatabaseBackupService;
import com.sms.studentmanagement.service.PhotoStorage;
import com.sms.studentmanagement.service.PhotoStorage.StorageStats;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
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
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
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
    private final DatabaseBackupService databaseBackupService;
    private final BackupScheduler backupScheduler;
    private final BackupEncryptionService backupEncryptionService;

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

    public record RestoreResponse(
            boolean valid,
            boolean dryRun,
            String message,
            int tableCount,
            int insertStatements,
            String safetyCopy) {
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

    @GetMapping(value = "/export", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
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

        // OPS-02: ZIP-এ শিক্ষার্থী/অভিভাবক/শিক্ষকের PII ও ছবি থাকে, তাই encrypted পাঠাই।
        String filename = "sms-backup-" + LocalDate.now() + ".zip.enc";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        return ResponseEntity.ok().headers(headers).body(backupEncryptionService.encrypt(baos.toByteArray()));
    }

    @PostMapping("/verify")
    public BackupVerifyResponse verify(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return new BackupVerifyResponse(false, "কোনো ব্যাকআপ ফাইল দেওয়া হয়নি", 0, 0, 0, Map.of());
        }
        int total = 0;
        int dataFiles = 0;
        int photoFiles = 0;
        Map<String, Object> manifest = Map.of();
        boolean hasManifest = false;
        Path plain = null;

        try {
            // OPS-02: encrypted ফাইল হলে আগে decrypt করে নিই
            plain = plainCopy(file);
            try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(plain), StandardCharsets.UTF_8)) {
                ZipEntry entry;
                while ((entry = zis.getNextEntry()) != null) {
                    if (entry.isDirectory()) {
                        continue;
                    }
                    String name = entry.getName();
                    if (name.contains("..")) {
                        return new BackupVerifyResponse(false, "অবৈধ পাথ পাওয়া গেছে: " + name, total, dataFiles, photoFiles, Map.of());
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
            }
        } catch (Exception e) {
            return new BackupVerifyResponse(false, "ব্যাকআপ ZIP ফাইলটি পড়া যায়নি বা ক্ষতিগ্রস্ত হয়েছে", total, dataFiles, photoFiles, Map.of());
        } finally {
            deleteQuietly(plain);
        }

        if (!hasManifest) {
            return new BackupVerifyResponse(false, "সঠিক manifest.json পাওয়া যায়নি", total, dataFiles, photoFiles, manifest);
        }
        return new BackupVerifyResponse(true, "ব্যাকআপ ফাইলটি সম্পূর্ণ বৈধ ও অক্ষত আছে", total, dataFiles, photoFiles, manifest);
    }

    /** OPS-03: শেষ স্বয়ংক্রিয় (scheduled) ব্যাকআপের ফল। */
    @GetMapping("/status")
    public BackupScheduler.ScheduledBackupStatus scheduledStatus() {
        return backupScheduler.status();
    }

    /** OPS-01: সব table-এর পূর্ণ SQL ডাম্প — restore এই ফাইল দিয়েই হয়। */
    @GetMapping(value = "/full", produces = "application/sql")
    public ResponseEntity<StreamingResponseBody> fullDump() throws IOException {
        Path plain = Files.createTempFile("sms-full-", ".sql");
        Path encrypted;
        long bytes;
        int tableCount;
        try {
            DatabaseBackupService.DumpResult dump = databaseBackupService.dumpTo(plain);
            tableCount = dump.tableCount();
            // OPS-02: পুরো ডাটাবেসেই PII আছে, তাই ফাইলটা encrypted হয়েই ডাউনলোড হবে।
            encrypted = Files.createTempFile("sms-full-", ".sql.enc");
            backupEncryptionService.encryptTo(plain, encrypted);
            bytes = Files.size(encrypted);
        } finally {
            Files.deleteIfExists(plain); // ব্যর্থ হলেও plain ডাম্প temp-এ থাকবে না
        }

        auditService.log("FULL_BACKUP_DOWNLOADED", "SYSTEM", 0L,
                "tables=" + tableCount + ", bytes=" + bytes);

        StreamingResponseBody body = outputStream -> {
            try (InputStream in = Files.newInputStream(encrypted)) {
                in.transferTo(outputStream);
            } finally {
                Files.deleteIfExists(encrypted);
            }
        };

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("sms-full-" + LocalDate.now() + ".sql.enc").build());
        headers.setContentLength(bytes);
        return ResponseEntity.ok().headers(headers).body(body);
    }

    /**
     * OPS-01: SQL ডাম্প থেকে রিস্টোর। `dryRun=true` (ডিফল্ট) শুধু যাচাই করে, কিছু বদলায় না।
     * আসল রিস্টোরের আগে বর্তমান অবস্থার safety copy নেওয়া হয়।
     */
    @PostMapping("/restore")
    public RestoreResponse restore(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "dryRun", defaultValue = "true") boolean dryRun) throws IOException {
        if (file == null || file.isEmpty()) {
            return new RestoreResponse(false, dryRun, "কোনো SQL ফাইল দেওয়া হয়নি", 0, 0, null);
        }

        Path temp;
        try {
            temp = plainCopy(file);
        } catch (IOException ex) {
            return new RestoreResponse(false, dryRun, ex.getMessage(), 0, 0, null);
        }

        try {
            if (dryRun) {
                DatabaseBackupService.ParsedDump parsed = databaseBackupService.parse(temp);
                return new RestoreResponse(true, true,
                        "ফাইল যাচাই হয়েছে — কিছুই বদলানো হয়নি",
                        parsed.tableCount(), parsed.insertStatements(), null);
            }

            String safetyCopy;
            try {
                safetyCopy = databaseBackupService.safetyCopy().file().getFileName().toString();
            } catch (IOException e) {
                return new RestoreResponse(false, false,
                        "safety copy তৈরি করা যায়নি, তাই রিস্টোর শুরু করা হয়নি", 0, 0, null);
            }
            DatabaseBackupService.ParsedDump restored = databaseBackupService.restore(temp);
            auditService.log("DATABASE_RESTORED", "SYSTEM", 0L,
                    "tables=" + restored.tableCount() + ", safetyCopy=" + safetyCopy);

            return new RestoreResponse(true, false,
                    "রিস্টোর সম্পন্ন হয়েছে। সিস্টেম ব্যবহারকারীদের আবার লগইন করতে হতে পারে।",
                    restored.tableCount(), restored.insertStatements(), safetyCopy);
        } catch (DatabaseBackupService.RestoreException e) {
            return new RestoreResponse(false, dryRun, e.getMessage(), 0, 0, null);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /** আপলোড করা ফাইল temp-এ নামায়; encrypted হলে decrypt করে plain ফাইল ফেরায় (caller মুছে দেবে)। */
    private Path plainCopy(MultipartFile file) throws IOException {
        Path uploaded = Files.createTempFile("sms-upload-", ".bin");
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, uploaded, StandardCopyOption.REPLACE_EXISTING);
        }
        if (!backupEncryptionService.isEncrypted(uploaded)) {
            return uploaded;
        }
        Path plain = Files.createTempFile("sms-upload-", ".dec");
        try {
            backupEncryptionService.decryptTo(uploaded, plain);
        } catch (IOException ex) {
            deleteQuietly(plain);
            deleteQuietly(uploaded);
            throw ex;
        }
        Files.deleteIfExists(uploaded);
        return plain;
    }

    private static void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // best effort
        }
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
