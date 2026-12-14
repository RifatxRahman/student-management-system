package com.sms.studentmanagement.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * OPS-02: ব্যাকআপ ফাইল AES-256-GCM দিয়ে encrypt/decrypt করে।
 *
 * <p>ফাইলের গঠন: ৮ বাইট magic ({@code SMSENC01}) + ১২ বাইট random IV + ciphertext + ১৬ বাইট tag।
 * magic দেখেই বোঝা যায় ফাইলটা encrypted, তাই পুরনো plain ব্যাকআপও আগের মতোই কাজ করে।
 *
 * <p>key কোথা থেকে: `BACKUP_ENCRYPTION_KEY` (৬৪ অক্ষরের hex)। না থাকলে প্রথম start-এ
 * `backup.key` ফাইলে random key তৈরি করে রাখে, যাতে installer-এ কিছু বদলাতে না হয়।
 */
@Slf4j
@Component
public class BackupEncryptionService {

    private static final byte[] MAGIC = "SMSENC01".getBytes(StandardCharsets.US_ASCII);
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int KEY_BYTES = 32;
    private static final int CHUNK = 64 * 1024;

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public BackupEncryptionService(
            @Value("${app.backup.encryption-key:}") String configuredKey,
            @Value("${app.backup.key-file:}") String configuredKeyFile,
            @Value("${app.backup.dir:./backups}") String backupDirectory) {
        Path keyFile = (configuredKeyFile == null || configuredKeyFile.isBlank())
                ? Path.of(backupDirectory).resolve("backup.key")
                : Path.of(configuredKeyFile.trim());
        this.key = new SecretKeySpec(resolveKey(configuredKey, keyFile), "AES");
    }

    /** ফাইলটা এই service-এর encrypted backup কি না। */
    public boolean isEncrypted(Path file) throws IOException {
        if (!Files.isRegularFile(file) || Files.size(file) <= MAGIC.length) {
            return false;
        }
        byte[] head = new byte[MAGIC.length];
        try (InputStream in = Files.newInputStream(file)) {
            if (in.readNBytes(head, 0, head.length) != head.length) {
                return false;
            }
        }
        return Arrays.equals(head, MAGIC);
    }

    /** plain ফাইল encrypt করে target-এ লেখে। অর্ধেক লেখা ফাইল যেন থেকে না যায়, তাই আগে temp-এ লিখি। */
    public void encryptTo(Path source, Path target) throws IOException {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        Path temp = target.resolveSibling(target.getFileName() + ".part");

        try (OutputStream raw = Files.newOutputStream(temp);
                InputStream in = Files.newInputStream(source)) {
            writeHeader(raw, iv);
            Cipher encryptor = cipher(Cipher.ENCRYPT_MODE, iv);
            byte[] buffer = new byte[CHUNK];
            int read;
            while ((read = in.read(buffer)) != -1) {
                byte[] chunk = encryptor.update(buffer, 0, read);
                if (chunk != null) {
                    raw.write(chunk);
                }
            }
            byte[] tail = encryptor.doFinal();
            if (tail != null) {
                raw.write(tail);
            }
        } catch (GeneralSecurityException ex) {
            Files.deleteIfExists(temp);
            throw new IOException("ব্যাকআপ encrypt করা যায়নি: " + ex.getMessage(), ex);
        } catch (IOException ex) {
            Files.deleteIfExists(temp);
            throw ex;
        }

        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    /** ছোট data (যেমন ZIP) একবারে encrypt করে; ফাইল ফরম্যাট একই। */
    public byte[] encrypt(byte[] plain) {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        try {
            byte[] cipherText = cipher(Cipher.ENCRYPT_MODE, iv).doFinal(plain);
            ByteArrayOutputStream out = new ByteArrayOutputStream(MAGIC.length + IV_BYTES + cipherText.length);
            out.writeBytes(MAGIC);
            out.writeBytes(iv);
            out.writeBytes(cipherText);
            return out.toByteArray();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("ব্যাকআপ encrypt করা যায়নি: " + e.getMessage(), e);
        }
    }

    private static void writeHeader(OutputStream out, byte[] iv) throws IOException {
        out.write(MAGIC);
        out.write(iv);
    }

    /** `source` encrypted হলে target-এ plain লেখে। ভুল key বা নষ্ট ফাইলে স্পষ্ট error। */
    public void decryptTo(Path source, Path target) throws IOException {
        byte[] iv = new byte[IV_BYTES];
        try (InputStream in = Files.newInputStream(source)) {
            byte[] magic = in.readNBytes(MAGIC.length);
            if (!Arrays.equals(magic, MAGIC)) {
                throw new IOException("এই ফাইল encrypted ব্যাকআপ নয়");
            }
            if (in.readNBytes(iv, 0, IV_BYTES) != IV_BYTES) {
                throw new IOException("ব্যাকআপ ফাইল অসম্পূর্ণ — IV পাওয়া যায়নি");
            }

            Cipher decryptor = cipher(Cipher.DECRYPT_MODE, iv);
            try (OutputStream out = Files.newOutputStream(target)) {
                byte[] buffer = new byte[CHUNK];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    byte[] chunk = decryptor.update(buffer, 0, read);
                    if (chunk != null) {
                        out.write(chunk);
                    }
                }
                byte[] tail = decryptor.doFinal();
                if (tail != null) {
                    out.write(tail);
                }
            }
        } catch (GeneralSecurityException e) {
            throw new IOException("ব্যাকআপ খোলা যায়নি — ভুল key অথবা ফাইল নষ্ট হয়েছে", e);
        }
    }

    private Cipher cipher(int mode, byte[] iv) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, iv));
        return cipher;
    }

    private static byte[] resolveKey(String configuredKey, Path keyFile) {
        if (configuredKey != null && !configuredKey.isBlank()) {
            return parseHex("BACKUP_ENCRYPTION_KEY", configuredKey);
        }

        try {
            if (Files.isRegularFile(keyFile)) {
                return parseHex(keyFile.toString(), Files.readString(keyFile, StandardCharsets.US_ASCII));
            }

            byte[] generated = new byte[KEY_BYTES];
            new SecureRandom().nextBytes(generated);
            Files.createDirectories(keyFile.toAbsolutePath().getParent());
            try {
                Files.writeString(keyFile, HexFormat.of().formatHex(generated), StandardCharsets.US_ASCII,
                        StandardOpenOption.CREATE_NEW);
            } catch (FileAlreadyExistsException race) {
                // অন্য instance একই সময়ে বানিয়ে ফেলেছে — যা আছে সেটাই ব্যবহার করি
                return parseHex(keyFile.toString(), Files.readString(keyFile, StandardCharsets.US_ASCII));
            }
            lockDown(keyFile);
            log.warn("OPS-02: BACKUP_ENCRYPTION_KEY দেওয়া নেই, তাই {} ফাইলে নতুন key তৈরি হলো। "
                    + "এই ফাইল হারালে পুরনো ব্যাকআপ আর খোলা যাবে না — এর কপি আলাদা জায়গায় রাখুন।", keyFile);
            return generated;
        } catch (IOException e) {
            throw new IllegalStateException(
                    "backup encryption key পড়া বা লেখা যায়নি (" + keyFile + "): " + e.getMessage(), e);
        }
    }

    private static byte[] parseHex(String source, String text) {
        String value = text == null ? "" : text.trim();
        try {
            byte[] bytes = HexFormat.of().parseHex(value);
            if (bytes.length != KEY_BYTES) {
                throw new IllegalArgumentException("length " + bytes.length);
            }
            return bytes;
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(source + "-এ ৬৪ অক্ষরের hex (৩২ বাইট) key দিতে হবে", e);
        }
    }

    /** key ফাইল শুধু মালিক পড়তে পারবে (Windows-এ POSIX নেই, চুপচাপ বাদ)। */
    private static void lockDown(Path keyFile) {
        try {
            Files.setPosixFilePermissions(keyFile, PosixFilePermissions.fromString("rw-------"));
        } catch (IOException | UnsupportedOperationException ignored) {
            // Windows বা POSIX নয় এমন ফাইলসিস্টেম
        }
    }
}
