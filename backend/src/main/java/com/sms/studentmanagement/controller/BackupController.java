package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.BackupDtos.BackupSummaryResponse;
import com.sms.studentmanagement.dto.BackupDtos.BackupVerifyResponse;
import com.sms.studentmanagement.dto.BackupDtos.RestoreResponse;
import com.sms.studentmanagement.service.BackupScheduler;
import com.sms.studentmanagement.service.BackupService;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/**
 * ARC-02: ব্যাকআপের ব্যবসায়িক কাজ BackupService-এ সরানো হয়েছে; এখানে শুধু HTTP।
 */
@RestController
@RequestMapping("/api/admin/backup")
@RequiredArgsConstructor
public class BackupController {

    private final BackupService backupService;
    private final BackupScheduler backupScheduler;

    @GetMapping("/summary")
    public BackupSummaryResponse summary() {
        return backupService.summary();
    }

    @GetMapping(value = "/export", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<byte[]> exportZip() {
        byte[] encrypted = backupService.exportEncryptedZip();
        String filename = "sms-backup-" + LocalDate.now() + ".zip.enc";
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        return ResponseEntity.ok().headers(headers).body(encrypted);
    }

    @PostMapping("/verify")
    public BackupVerifyResponse verify(@RequestParam("file") MultipartFile file) {
        return backupService.verify(file);
    }

    /** OPS-03: শেষ স্বয়ংক্রিয় (scheduled) ব্যাকআপের ফল। */
    @GetMapping("/status")
    public BackupScheduler.ScheduledBackupStatus scheduledStatus() {
        return backupScheduler.status();
    }

    /** OPS-01: সব table-এর পূর্ণ SQL ডাম্প — restore এই ফাইল দিয়েই হয়। */
    @GetMapping(value = "/full", produces = "application/sql")
    public ResponseEntity<StreamingResponseBody> fullDump() throws IOException {
        BackupService.EncryptedDump dump = backupService.dumpFullEncrypted();
        StreamingResponseBody body = outputStream -> {
            try (InputStream in = Files.newInputStream(dump.path())) {
                in.transferTo(outputStream);
            } finally {
                Files.deleteIfExists(dump.path());
            }
        };

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("sms-full-" + LocalDate.now() + ".sql.enc").build());
        headers.setContentLength(dump.bytes());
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
        return backupService.restore(file, dryRun);
    }
}
