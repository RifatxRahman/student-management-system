package com.sms.studentmanagement.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * OPS-03: প্রতিদিন স্বয়ংক্রিয়ভাবে পূর্ণ SQL ব্যাকআপ (OPS-01-এর ডাম্প) নেয় এবং
 * পুরনো ফাইল মুছে ফেলে। শেষ run-এর ফল status-এ রাখা হয়, যাতে UI/অ্যাডমিন দেখতে পারে।
 */
@Component
public class BackupScheduler {

    private static final Logger log = LoggerFactory.getLogger(BackupScheduler.class);

    /** এই prefix-এর ফাইলই retention-এ মোছে; `pre-restore-*.sql` কখনো মোছে না। */
    private static final String DAILY_PREFIX = "daily-";

    private static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");
    private static final DateTimeFormatter FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final DatabaseBackupService backupService;
    private final AuditService auditService;
    private final BackupEncryptionService encryptionService;
    private final int keepDays;

    private volatile ScheduledBackupStatus status = ScheduledBackupStatus.never();

    public BackupScheduler(
            DatabaseBackupService backupService,
            AuditService auditService,
            BackupEncryptionService encryptionService,
            @Value("${app.backup.keep-days:14}") int keepDays) {
        this.backupService = backupService;
        this.auditService = auditService;
        this.encryptionService = encryptionService;
        this.keepDays = keepDays < 1 ? 1 : keepDays;
    }

    /** শেষ scheduled run-এর ফল। */
    public record ScheduledBackupStatus(
            Instant lastRunAt,
            boolean success,
            String fileName,
            long bytes,
            int removedFiles,
            String message) {

        static ScheduledBackupStatus never() {
            return new ScheduledBackupStatus(null, false, null, 0L, 0, "স্বয়ংক্রিয় ব্যাকআপ এখনো চালানো হয়নি");
        }
    }

    /** প্রতিদিন রাত ১:৩০-এ (ঢাকা সময়) — SMTP/server load কম থাকার সময়। */
    @Scheduled(cron = "${app.backup.cron:0 30 1 * * *}", zone = "Asia/Dhaka")
    public void runDailyBackup() {
        backupNow();
    }

    /** হাতে চালানোর বা test-এর জন্য; ব্যর্থ হলেও exception ছোড়ে না, status-এ লেখে। */
    public ScheduledBackupStatus backupNow() {
        Instant startedAt = Instant.now();
        Path directory = backupService.backupDirectory();
        String baseName = DAILY_PREFIX + FILE_STAMP.format(LocalDate.now(DHAKA)) + ".sql";
        Path plain = directory.resolve(baseName + ".tmp");
        Path encrypted = directory.resolve(baseName + ".enc");

        try {
            backupService.dumpTo(plain);
            // OPS-02: ব্যাকআপে PII থাকে, তাই ডিস্কে শুধু encrypted ফাইল রাখি।
            encryptionService.encryptTo(plain, encrypted);
            long bytes = Files.size(encrypted);
            int removed = deleteExpiredDailies(directory);
            status = new ScheduledBackupStatus(
                    startedAt, true, encrypted.getFileName().toString(), bytes, removed, "সফল (encrypted)");
            audit("BACKUP_SCHEDULED",
                    "file=" + encrypted.getFileName() + ", bytes=" + bytes + ", removed=" + removed);
            log.info("scheduled backup তৈরি হয়েছে: {} ({} bytes), পুরনো মোছা হয়েছে {}",
                    encrypted.getFileName(), bytes, removed);
        } catch (IOException | RuntimeException e) {
            String reason = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            status = new ScheduledBackupStatus(
                    startedAt, false, null, 0L, 0, "ব্যাকআপ ব্যর্থ: " + reason);
            audit("BACKUP_FAILED", "file=" + baseName + ", error=" + reason);
            log.error("scheduled backup ব্যর্থ হয়েছে", e);
        } finally {
            try {
                Files.deleteIfExists(plain);
            } catch (IOException ignored) {
                log.warn("backup temp ফাইল মোছা যায়নি: {}", plain);
            }
        }
        return status;
    }

    public ScheduledBackupStatus status() {
        ScheduledBackupStatus current = status;
        if (current.lastRunAt() != null) {
            return current;
        }
        // সার্ভার চালু হওয়ার পর এখনো scheduled run না হলে ডিস্কে থাকা সর্বশেষ ব্যাকআপ দেখাই
        return latestDailyOnDisk();
    }

    /** backup directory-তে থাকা সবচেয়ে নতুন daily ব্যাকআপ ফাইলের তথ্য; না থাকলে আগের status। */
    private ScheduledBackupStatus latestDailyOnDisk() {
        Path directory = backupService.backupDirectory();
        if (directory == null || !Files.isDirectory(directory)) {
            return status;
        }
        Path newest = null;
        Instant newestTime = null;
        try (Stream<Path> stream = Files.list(directory)) {
            List<Path> files = stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().startsWith(DAILY_PREFIX))
                    .filter(path -> !path.getFileName().toString().endsWith(".tmp"))
                    .toList();
            for (int i = 0; i < files.size(); i++) {
                Path file = files.get(i);
                Instant modified = Files.getLastModifiedTime(file).toInstant();
                if (newestTime == null || modified.isAfter(newestTime)) {
                    newest = file;
                    newestTime = modified;
                }
            }
            if (newest == null) {
                return status;
            }
            return new ScheduledBackupStatus(
                    newestTime, true, newest.getFileName().toString(), Files.size(newest), 0,
                    "ডিস্কে থাকা সর্বশেষ ব্যাকআপ (এই সার্ভার চালুর পর নতুন scheduled run হয়নি)");
        } catch (IOException e) {
            return status;
        }
    }

    /** DB বন্ধ থাকলে audit লেখাও ব্যর্থ হতে পারে — backup-এর ফল যেন তাতে না বদলায়। */
    private void audit(String action, String details) {
        try {
            auditService.log(action, "SYSTEM", 0L, details);
        } catch (RuntimeException e) {
            log.warn("audit log লেখা যায়নি ({}): {}", action, e.getMessage());
        }
    }

    /** keepDays-এর চেয়ে পুরনো `daily-*.sql` মুছে ফেলে; মোছা ফাইলের সংখ্যা ফেরায়। */
    private int deleteExpiredDailies(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            return 0;
        }
        Instant cutoff = Instant.now().minus(Duration.ofDays(keepDays));
        List<Path> expired = new ArrayList<>();
        try (Stream<Path> stream = Files.list(directory)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().startsWith(DAILY_PREFIX))
                    .filter(path -> isOlderThan(path, cutoff))
                    .forEach(expired::add);
        }

        int removed = 0;
        for (int i = 0; i < expired.size(); i++) {
            if (Files.deleteIfExists(expired.get(i))) {
                removed++;
            }
        }
        return removed;
    }

    private static boolean isOlderThan(Path path, Instant cutoff) {
        try {
            return Files.getLastModifiedTime(path).toInstant().isBefore(cutoff);
        } catch (IOException e) {
            return false;
        }
    }
}
