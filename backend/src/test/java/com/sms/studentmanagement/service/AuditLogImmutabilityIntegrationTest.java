package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sms.studentmanagement.TestMySql;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * DB-01: আসল MySQL-এ প্রমাণ।
 *
 * <p>আগে audit write caller-এর transaction-এ যোগ হতো, তাই ব্যবসার কাজ rollback হলে
 * audit entry-ও হারিয়ে যেত। আর audit_logs-এ UPDATE/DELETE খোলা ছিল।
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678")
class AuditLogImmutabilityIntegrationTest {

    @Container
    static MySQLContainer mysql = TestMySql.fresh();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired
    AuditService auditService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    PlatformTransactionManager transactionManager;

    /** ব্যবসার transaction rollback করলেও audit row টিকে থাকতে হবে। */
    @Test
    void auditRowSurvivesBusinessRollback() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        assertThrows(IllegalStateException.class, () -> transaction.execute(status -> {
            auditService.log("DB01_ROLLED_BACK_SHORT", "TEST", 1L, "ছোট overload");
            auditService.log("DB01_ROLLED_BACK_FULL", "TEST", 1L, "বড় overload", "FAILED", 12L);
            throw new IllegalStateException("ব্যবসার কাজ ব্যর্থ");
        }));

        assertEquals(1, countRows("DB01_ROLLED_BACK_SHORT"), "rollback-এ audit entry হারিয়ে গেছে");
        assertEquals(1, countRows("DB01_ROLLED_BACK_FULL"), "rollback-এ audit entry হারিয়ে গেছে");
    }

    /** audit লেখা ব্যর্থ হলে (এখানে action ৫০ অক্ষরের বেশি) ব্যবসার কাজ ভাঙবে না। */
    @Test
    void failedAuditWriteDoesNotBreakCaller() {
        String tooLongAction = "DB01_ACTION_" + "X".repeat(60);

        assertDoesNotThrow(() -> auditService.log(tooLongAction, "TEST", 2L, "খুব লম্বা action"));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = ?", Integer.class, tooLongAction));
    }

    /** UPDATE আর DELETE দুটোই DB-তে আটকাতে হবে, আর পুরনো row অপরিবর্তিত থাকতে হবে। */
    @Test
    void updateAndDeleteAreBlocked() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status ->
                auditService.log("DB01_IMMUTABLE", "TEST", 3L, "মূল row"));

        Long id = jdbcTemplate.queryForObject(
                "SELECT MAX(id) FROM audit_logs WHERE action = 'DB01_IMMUTABLE'", Long.class);

        assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                "UPDATE audit_logs SET action = 'HACKED' WHERE id = ?", id));
        assertThrows(DataAccessException.class, () -> jdbcTemplate.update(
                "DELETE FROM audit_logs WHERE id = ?", id));

        assertEquals("DB01_IMMUTABLE", jdbcTemplate.queryForObject(
                "SELECT action FROM audit_logs WHERE id = ?", String.class, id));
    }

    private int countRows(String action) {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM audit_logs WHERE action = ?", Integer.class, action);
        return count == null ? 0 : count;
    }
}
