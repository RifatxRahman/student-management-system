package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** OPS-02: ব্যাকআপ ফাইল encrypt/decrypt — ভুল key বা নষ্ট ফাইলে খোলা যাবে না। */
class BackupEncryptionServiceTest {

    private static final String KEY = "aa".repeat(32);

    @TempDir
    Path dir;

    @Test
    void roundTripRestoresOriginalBytes() throws IOException {
        BackupEncryptionService service = new BackupEncryptionService(KEY, "", dir.toString());
        String sql = "-- SMS_FULL_BACKUP_V1\nINSERT INTO students (full_name) VALUES ('রফিক');\n";
        Path plain = Files.writeString(dir.resolve("dump.sql"), sql);

        Path encrypted = dir.resolve("dump.sql.enc");
        service.encryptTo(plain, encrypted);

        assertTrue(service.isEncrypted(encrypted));
        assertFalse(new String(Files.readAllBytes(encrypted), StandardCharsets.UTF_8).contains("রফিক"),
                "encrypted ফাইলে আসল ডেটা পড়া যাবে না");

        Path back = dir.resolve("back.sql");
        service.decryptTo(encrypted, back);
        assertEquals(sql, Files.readString(back));

        Path zipEnc = Files.write(dir.resolve("b.zip.enc"), service.encrypt("PK-test".getBytes(StandardCharsets.UTF_8)));
        assertTrue(service.isEncrypted(zipEnc));
    }

    @Test
    void plainFileIsNotMistakenForEncryptedOne() throws IOException {
        BackupEncryptionService service = new BackupEncryptionService(KEY, "", dir.toString());
        Path plain = Files.writeString(dir.resolve("old.sql"), "CREATE TABLE x (id INT);");

        assertFalse(service.isEncrypted(plain));
        assertFalse(service.isEncrypted(dir.resolve("missing.sql")));
    }

    @Test
    void wrongKeyCannotOpenFile() throws IOException {
        Path plain = Files.writeString(dir.resolve("dump.sql"), "গোপন তথ্য");
        Path encrypted = dir.resolve("dump.sql.enc");
        new BackupEncryptionService(KEY, "", dir.toString()).encryptTo(plain, encrypted);

        BackupEncryptionService otherKey =
                new BackupEncryptionService("bb".repeat(32), "", dir.toString());

        assertThrows(IOException.class, () -> otherKey.decryptTo(encrypted, dir.resolve("out.sql")));
    }

    @Test
    void tamperedFileIsRejected() throws IOException {
        Path plain = Files.writeString(dir.resolve("dump.sql"), "গোপন তথ্য");
        Path encrypted = dir.resolve("dump.sql.enc");
        BackupEncryptionService service = new BackupEncryptionService(KEY, "", dir.toString());
        service.encryptTo(plain, encrypted);

        byte[] bytes = Files.readAllBytes(encrypted);
        bytes[bytes.length - 20] ^= 0x01; // ciphertext-এর একটা বাইট বদলে দিলাম
        Files.write(encrypted, bytes);

        assertThrows(IOException.class, () -> service.decryptTo(encrypted, dir.resolve("out.sql")));
    }

    /** env-এ key না দিলে একবার ফাইলে তৈরি হয়, আর পরের start-এও একই key ব্যবহার হয়। */
    @Test
    void keyFileIsReusedAcrossStarts() throws IOException {
        Path keyFile = dir.resolve("backup.key");
        Path plain = Files.writeString(dir.resolve("dump.sql"), "গোপন তথ্য");
        Path encrypted = dir.resolve("dump.sql.enc");

        new BackupEncryptionService("", keyFile.toString(), dir.toString()).encryptTo(plain, encrypted);
        assertTrue(Files.exists(keyFile), "key ফাইল তৈরি হওয়া উচিত");

        BackupEncryptionService restarted =
                new BackupEncryptionService("", keyFile.toString(), dir.toString());
        Path back = dir.resolve("back.sql");
        restarted.decryptTo(encrypted, back);
        assertEquals("গোপন তথ্য", Files.readString(back));
    }

    /** অর্ধেক লেখা ফাইল বৈধ ব্যাকআপের মতো পড়ে থাকা যাবে না। */
    @Test
    void failedEncryptionLeavesNoPartialFile() throws IOException {
        BackupEncryptionService service = new BackupEncryptionService(KEY, "", dir.toString());
        Path target = dir.resolve("broken.sql.enc");

        assertThrows(IOException.class, () -> service.encryptTo(dir.resolve("missing.sql"), target));
        assertFalse(Files.exists(target), "অসম্পূর্ণ encrypted ফাইল তৈরি হওয়া যাবে না");
        assertFalse(Files.exists(dir.resolve("broken.sql.enc.part")), "temp ফাইল পড়ে থাকা যাবে না");
    }

    @Test
    void badKeyTextIsRejectedAtStartup() {
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> new BackupEncryptionService("not-a-hex-key", "", dir.toString()));
        assertTrue(error.getMessage().contains("BACKUP_ENCRYPTION_KEY"));
    }
}
