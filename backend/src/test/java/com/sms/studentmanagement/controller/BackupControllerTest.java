package com.sms.studentmanagement.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.BackupDtos.BackupSummaryResponse;
import com.sms.studentmanagement.dto.BackupDtos.BackupVerifyResponse;
import com.sms.studentmanagement.dto.BackupDtos.RestoreResponse;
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
import com.sms.studentmanagement.service.BackupService;
import com.sms.studentmanagement.service.DatabaseBackupService;
import com.sms.studentmanagement.service.PhotoStorage;
import com.sms.studentmanagement.service.PhotoStorage.StorageStats;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.databind.ObjectMapper;

/** ARC-02: ব্যাকআপের কাজ BackupService-এ, controller শুধু HTTP — দুটোই এখানে যাচাই হয়। */
class BackupControllerTest {

    /** টেস্টে আসল encryption service — export→verify round trip প্রমাণ করার জন্য। */
    private static BackupEncryptionService encryptionService() {
        return new BackupEncryptionService("11".repeat(32), "", "./target/test-backups");
    }

    private static BackupService service(
            StudentRepository stRepo,
            PhotoStorage storage,
            DatabaseBackupService dbBackup,
            BackupEncryptionService encryption) {
        return new BackupService(
                mock(InstitutionRepository.class),
                mock(DocumentTemplateRepository.class),
                mock(AcademicSessionRepository.class),
                mock(SchoolClassRepository.class),
                mock(SectionRepository.class),
                mock(SubjectRepository.class),
                stRepo,
                mock(TeacherRepository.class),
                mock(GuardianRepository.class),
                mock(EnrollmentRepository.class),
                mock(ExamRepository.class),
                mock(FeeHeadRepository.class),
                mock(InvoiceRepository.class),
                mock(IssuedCertificateRepository.class),
                storage,
                new ObjectMapper(),
                mock(AuditService.class),
                dbBackup,
                encryption);
    }

    @Test
    void exportsValidZipAndVerifiesItCleanly() throws Exception {
        StudentRepository stRepo = mock(StudentRepository.class);
        PhotoStorage storage = mock(PhotoStorage.class);
        when(stRepo.count()).thenReturn(12L);
        when(storage.stats()).thenReturn(new StorageStats(2, 4096L));
        when(storage.listFileNames()).thenReturn(List.of());
        BackupService service = service(stRepo, storage, mock(DatabaseBackupService.class), encryptionService());

        BackupController controller = new BackupController(service, mock(BackupScheduler.class));

        BackupSummaryResponse summary = controller.summary();
        assertEquals(12L, summary.tableCounts().get("students"));
        assertEquals(2, summary.photoFileCount());

        ResponseEntity<byte[]> exported = controller.exportZip();
        byte[] zipBytes = exported.getBody();
        assertTrue(zipBytes != null && zipBytes.length > 0);
        assertFalse(new String(zipBytes, 0, 2, java.nio.charset.StandardCharsets.US_ASCII).equals("PK"),
                "ZIP আর plain অবস্থায় পাঠানো যাবে না");

        MockMultipartFile upload = new MockMultipartFile(
                "file", "sms-backup.zip", "application/zip", zipBytes);
        BackupVerifyResponse verified = controller.verify(upload);
        assertTrue(verified.valid());
        assertEquals(7, verified.dataFiles());
    }

    @Test
    void statusReturnsLastScheduledBackup() {
        BackupScheduler scheduler = mock(BackupScheduler.class);
        BackupScheduler.ScheduledBackupStatus expected = new BackupScheduler.ScheduledBackupStatus(
                java.time.Instant.parse("2026-12-13T01:30:00Z"), true, "daily-20261213.sql", 2048L, 1, "সফল");
        when(scheduler.status()).thenReturn(expected);

        BackupController controller = new BackupController(
                mock(BackupService.class), scheduler);

        BackupScheduler.ScheduledBackupStatus status = controller.scheduledStatus();

        assertTrue(status.success());
        assertEquals("daily-20261213.sql", status.fileName());
        assertEquals(2048L, status.bytes());
    }

    @Test
    void restoreDryRunOnlyValidates() throws Exception {
        DatabaseBackupService dbBackup = mock(DatabaseBackupService.class);
        when(dbBackup.parse(any())).thenReturn(new DatabaseBackupService.ParsedDump(24, 40));
        BackupService service = service(mock(StudentRepository.class), mock(PhotoStorage.class),
                dbBackup, encryptionService());
        BackupController controller = new BackupController(service, mock(BackupScheduler.class));

        MockMultipartFile upload = new MockMultipartFile(
                "file", "sms-full.sql", "application/sql", "CREATE TABLE x (id INT);".getBytes());

        RestoreResponse dry = controller.restore(upload, true);
        assertTrue(dry.valid());
        assertTrue(dry.dryRun());
        assertEquals(24, dry.tableCount());
        assertEquals(40, dry.insertStatements());
        verify(dbBackup, never()).restore(any());

        RestoreResponse empty = controller.restore(
                new MockMultipartFile("file", "empty.sql", "application/sql", new byte[0]), true);
        assertFalse(empty.valid());
    }
}
