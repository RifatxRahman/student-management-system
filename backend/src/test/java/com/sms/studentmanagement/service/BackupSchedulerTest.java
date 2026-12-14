package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.service.DatabaseBackupService.DumpResult;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** OPS-03: দৈনিক backup, retention (শুধু daily-*) আর ব্যর্থতার status। */
class BackupSchedulerTest {

    @TempDir
    Path backupDir;

    private DatabaseBackupService backupService;
    private AuditService auditService;
    private BackupScheduler scheduler;

    @BeforeEach
    void setUp() {
        backupService = mock(DatabaseBackupService.class);
        auditService = mock(AuditService.class);
        when(backupService.backupDirectory()).thenReturn(backupDir);
        BackupEncryptionService encryption = new BackupEncryptionService("00".repeat(32), "", backupDir.toString());
        scheduler = new BackupScheduler(backupService, auditService, encryption, 14);
    }

    @Test
    void writesDailyFileAndAudits() throws IOException {
        when(backupService.dumpTo(any())).thenAnswer(invocation -> {
            Path target = invocation.getArgument(0);
            Files.writeString(target, "-- test dump");
            return new DumpResult(target, 13L, 24);
        });

        BackupScheduler.ScheduledBackupStatus status = scheduler.backupNow();

        assertTrue(status.success());
        assertTrue(status.fileName().startsWith("daily-"));
        assertTrue(status.fileName().endsWith(".sql.enc"), "ডিস্কে encrypted ফাইল থাকতে হবে");
        assertEquals(Files.size(backupDir.resolve(status.fileName())), status.bytes());
        assertTrue(Files.exists(backupDir.resolve(status.fileName())));
        assertEquals("সফল (encrypted)", status.message());
        verify(auditService).log(eq("BACKUP_SCHEDULED"), eq("SYSTEM"), eq(0L), contains("daily-"));
    }

    @Test
    void deletesOnlyExpiredDailyFiles() throws IOException {
        when(backupService.dumpTo(any())).thenAnswer(invocation -> {
            Path target = invocation.getArgument(0);
            Files.writeString(target, "-- test dump");
            return new DumpResult(target, 13L, 24);
        });

        Path oldDaily = Files.writeString(backupDir.resolve("daily-20251101.sql"), "old");
        Path recentDaily = Files.writeString(backupDir.resolve("daily-20251210.sql"), "recent");
        Path oldSafetyCopy = Files.writeString(backupDir.resolve("pre-restore-20251101-013000.sql"), "safety");
        Path unrelated = Files.writeString(backupDir.resolve("notes.txt"), "x");

        FileTime monthAgo = FileTime.from(Instant.now().minus(Duration.ofDays(30)));
        Files.setLastModifiedTime(oldDaily, monthAgo);
        Files.setLastModifiedTime(oldSafetyCopy, monthAgo);
        FileTime threeDaysAgo = FileTime.from(Instant.now().minus(Duration.ofDays(3)));
        Files.setLastModifiedTime(recentDaily, threeDaysAgo);

        BackupScheduler.ScheduledBackupStatus status = scheduler.backupNow();

        assertEquals(1, status.removedFiles());
        assertFalse(Files.exists(oldDaily), "৩০ দিনের পুরনো daily ফাইল মোছা হয়নি");
        assertTrue(Files.exists(recentDaily), "৩ দিনের পুরনো daily ফাইল মোছা যাবে না");
        assertTrue(Files.exists(oldSafetyCopy), "pre-restore safety copy কখনো মোছা যাবে না");
        assertTrue(Files.exists(unrelated));
    }

    @Test
    void auditFailureDoesNotChangeBackupResult() throws IOException {
        when(backupService.dumpTo(any())).thenAnswer(invocation -> {
            Path target = invocation.getArgument(0);
            Files.writeString(target, "-- test dump");
            return new DumpResult(target, 13L, 24);
        });
        doThrow(new RuntimeException("db down"))
                .when(auditService).log(anyString(), anyString(), anyLong(), anyString());

        BackupScheduler.ScheduledBackupStatus status = scheduler.backupNow();

        assertTrue(status.success(), "audit ব্যর্থ হলেও backup সফলই থাকবে");
        assertTrue(Files.exists(backupDir.resolve(status.fileName())));
    }

    @Test
    void recordsFailureWithoutThrowing() throws IOException {
        when(backupService.dumpTo(any())).thenThrow(new IOException("disk full"));

        BackupScheduler.ScheduledBackupStatus status = scheduler.backupNow();

        assertFalse(status.success());
        assertTrue(status.message().contains("disk full"));
        assertEquals(null, status.fileName());
        verify(auditService).log(eq("BACKUP_FAILED"), eq("SYSTEM"), eq(0L), contains("disk full"));
        verify(auditService, never()).log(eq("BACKUP_SCHEDULED"), any(), any(), any());
    }
}
