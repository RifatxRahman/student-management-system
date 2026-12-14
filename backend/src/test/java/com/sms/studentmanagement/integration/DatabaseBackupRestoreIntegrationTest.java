package com.sms.studentmanagement.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;


import com.sms.studentmanagement.TestMySql;
import com.sms.studentmanagement.service.BackupEncryptionService;
import com.sms.studentmanagement.service.DatabaseBackupService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/** OPS-01: আসল MySQL-এ পূর্ণ ডাম্প নিয়ে আবার রিস্টোর করে ডেটা ফিরে আসে কি না। */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
        "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678",
        "app.backup.dir=./target/test-backups"
})
class DatabaseBackupRestoreIntegrationTest {

    @Container
    static MySQLContainer mysql = TestMySql.fresh();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    DatabaseBackupService backupService;

    @Autowired
    BackupEncryptionService encryptionService;

    @Test
    void dumpAndRestoreBringDataBack() throws IOException {
        jdbcTemplate.execute("CREATE TABLE ops01_probe ("
                + "id INT PRIMARY KEY, note VARCHAR(200), amount DECIMAL(10,2), raw VARBINARY(8))");
        String trickyNote = "রফিকের \"বিশেষ\" নোট\nদ্বিতীয় লাইন";
        jdbcTemplate.update("INSERT INTO ops01_probe (id, note, amount, raw) VALUES (?, ?, ?, ?)",
                1, trickyNote, 1250.50, new byte[] {0x00, (byte) 0xFF});
        jdbcTemplate.update("INSERT INTO ops01_probe (id, note, amount, raw) VALUES (?, ?, ?, ?)",
                2, null, 0.00, null);

        Path dump = Files.createTempFile("ops01-", ".sql");
        DatabaseBackupService.DumpResult result = backupService.dumpTo(dump);

        assertTrue(result.tableCount() > 10, "সব table ডাম্পে থাকা উচিত");
        String sql = Files.readString(dump, StandardCharsets.UTF_8);
        assertTrue(sql.startsWith("-- " + DatabaseBackupService.FORMAT_MARKER));
        assertTrue(sql.contains("INSERT INTO `ops01_probe`"));
        assertTrue(sql.contains("CREATE TABLE `students`"));
        assertTrue(sql.contains("CREATE TABLE `attendance`") || sql.contains("CREATE TABLE `marks`"));

        jdbcTemplate.update("DELETE FROM ops01_probe");
        jdbcTemplate.update("INSERT INTO ops01_probe (id, note) VALUES (99, 'মুছে ফেলা হবে')");
        assertEquals(1, countProbeRows());

        DatabaseBackupService.ParsedDump restored = backupService.restore(dump);

        assertTrue(restored.tableCount() > 10);
        assertEquals(2, countProbeRows());
        assertEquals(trickyNote, jdbcTemplate.queryForObject(
                "SELECT note FROM ops01_probe WHERE id = 1", String.class));
        byte[] raw = jdbcTemplate.queryForObject(
                "SELECT raw FROM ops01_probe WHERE id = 1", byte[].class);
        assertEquals(2, raw.length);
        assertEquals((byte) 0xFF, raw[1]);

        // DB-01: restore-এ table নতুন করে তৈরি হয়, তাই append-only trigger-ও আবার বসা উচিত।
        jdbcTemplate.update("INSERT INTO audit_logs (action, entity_type, created_at)"
                + " VALUES ('DB01_RESTORE_CHECK', 'TEST', NOW(6))");
        Long auditId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM audit_logs", Long.class);
        assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                "DELETE FROM audit_logs WHERE id = ?", auditId));

        Files.deleteIfExists(dump);
    }

    @Test
    void dryRunParseDoesNotChangeData() throws IOException {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS ops01_dry (id INT PRIMARY KEY, note VARCHAR(50))");
        jdbcTemplate.update("DELETE FROM ops01_dry");
        jdbcTemplate.update("INSERT INTO ops01_dry (id, note) VALUES (1, 'আগে')");

        Path dump = Files.createTempFile("ops01-dry-", ".sql");
        backupService.dumpTo(dump);

        jdbcTemplate.update("UPDATE ops01_dry SET note = 'পরে' WHERE id = 1");

        DatabaseBackupService.ParsedDump parsed = backupService.parse(dump);
        assertTrue(parsed.tableCount() > 0);
        assertTrue(parsed.insertStatements() > 0);
        assertEquals("পরে", jdbcTemplate.queryForObject(
                "SELECT note FROM ops01_dry WHERE id = 1", String.class));

        Files.deleteIfExists(dump);
    }

    @Test
    void rejectsUnsafeStatements() throws IOException {
        Path bad = Files.createTempFile("ops01-bad-", ".sql");
        Files.writeString(bad, "-- " + DatabaseBackupService.FORMAT_MARKER + "\n"
                + "CREATE TABLE x (id INT);\n"
                + "DROP DATABASE sms_db;\n", StandardCharsets.UTF_8);

        DatabaseBackupService.RestoreException ex = assertThrows(
                DatabaseBackupService.RestoreException.class, () -> backupService.parse(bad));
        assertTrue(ex.getMessage().contains("অনুমোদিত নয়"));
        assertFalse(ex.getMessage().isEmpty());

        Files.deleteIfExists(bad);
    }

    /** OPS-02: encrypted ডাম্পে plain ডেটা পড়া যায় না, তবু decrypt করে restore করা যায়। */
    @Test
    void encryptedDumpHidesDataAndCanBeRestored() throws IOException {
        jdbcTemplate.execute("CREATE TABLE IF NOT EXISTS ops02_probe (id INT PRIMARY KEY, note VARCHAR(50))");
        jdbcTemplate.update("DELETE FROM ops02_probe");
        jdbcTemplate.update("INSERT INTO ops02_probe (id, note) VALUES (1, 'গোপন')");

        Path plain = Files.createTempFile("ops02-", ".sql");
        Path encrypted = Files.createTempFile("ops02-", ".sql.enc");
        try {
            backupService.dumpTo(plain);
            encryptionService.encryptTo(plain, encrypted);

            assertFalse(new String(Files.readAllBytes(encrypted), StandardCharsets.ISO_8859_1)
                            .contains("ops02_probe"),
                    "encrypted ডাম্পে plain SQL পড়া যাওয়া উচিত নয়");

            jdbcTemplate.update("DELETE FROM ops02_probe");

            Path back = Files.createTempFile("ops02-", ".sql.dec");
            try {
                encryptionService.decryptTo(encrypted, back);
                backupService.restore(back);
            } finally {
                Files.deleteIfExists(back);
            }

            assertEquals("গোপন", jdbcTemplate.queryForObject(
                    "SELECT note FROM ops02_probe WHERE id = 1", String.class));
        } finally {
            Files.deleteIfExists(plain);
            Files.deleteIfExists(encrypted);
        }
    }

    private int countProbeRows() {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ops01_probe", Integer.class);
        return count == null ? 0 : count;
    }
}
