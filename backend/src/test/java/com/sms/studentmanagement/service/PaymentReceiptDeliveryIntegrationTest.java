package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.sms.studentmanagement.TestMySql;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * PERF-01: রসিদ SMS payment transaction-এর ভেতরে যায় না। commit হওয়ার পরে async থ্রেডে
 * পাঠানো হয়, আর real MySQL-এ row তখন SENT হয়। gateway ডিফল্ট ডেমো (কোনো HTTP নয়)।
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678")
class PaymentReceiptDeliveryIntegrationTest {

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
    ApplicationEventPublisher publisher;

    @Autowired
    PlatformTransactionManager transactionManager;


    @Test
    void queuedReceiptIsDeliveredOnlyAfterCommit() throws Exception {
        String code = "SMS" + System.nanoTime() % 1_000_000_000L;
        String phone = "01700000123";
        long studentId;
        long guardianId;
        long notificationId;

        studentId = insertStudent(code);
        guardianId = insertGuardian(phone);
        notificationId = insertPendingLog(studentId, guardianId, phone);

        try {
            TransactionTemplate transaction = new TransactionTemplate(transactionManager);
            transaction.execute(status -> {
                publisher.publishEvent(new PaymentReceiptQueued(notificationId));
                sleep(400);
                // transaction এখনো খোলা: async listener এখনো কিছু করেনি
                assertEquals("PENDING", statusOf(notificationId),
                        "commit-এর আগেই SMS পাঠানো হয়ে গেছে!");
                return null;
            });

            // commit-এর পরে async থ্রেডে SMS যায়
            String status = statusOf(notificationId);
            for (int i = 0; i < 50 && !"SENT".equals(status); i++) {
                sleep(100);
                status = statusOf(notificationId);
            }
            assertEquals("SENT", status, "commit-এর পরে SMS পাঠানো হয়নি");
            assertEquals(1, jdbcTemplate.queryForObject(
                    "SELECT attempts FROM notification_logs WHERE id = ?", Integer.class, notificationId));
        } finally {
            jdbcTemplate.update("DELETE FROM notification_logs WHERE id = ?", notificationId);
            jdbcTemplate.update("DELETE FROM students WHERE id = ?", studentId);
            jdbcTemplate.update("DELETE FROM guardians WHERE id = ?", guardianId);
        }
    }

    private long insertStudent(String code) {
        jdbcTemplate.update("INSERT INTO students (student_code, full_name, date_of_birth, gender, "
                + "admission_date, created_at, updated_at) "
                + "VALUES (?, 'SMS Test', DATE '2012-01-01', 'MALE', CURDATE(), NOW(6), NOW(6))", code);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM students WHERE student_code = ?", Long.class, code);
    }

    private long insertGuardian(String phone) {
        jdbcTemplate.update("INSERT INTO guardians (full_name, phone, created_at, updated_at) "
                + "VALUES ('SMS Guardian', ?, NOW(6), NOW(6))", phone);
        return jdbcTemplate.queryForObject(
                "SELECT MAX(id) FROM guardians WHERE phone = ?", Long.class, phone);
    }

    private long insertPendingLog(long studentId, long guardianId, String phone) {
        jdbcTemplate.update("INSERT INTO notification_logs (student_id, guardian_id, notification_type, "
                + "event_date, phone, message, language, sms_parts, status, attempts, created_at, updated_at) "
                + "VALUES (?, ?, 'PAYMENT_RECEIPT', CURDATE(), ?, 'test receipt', 'BN', 1, 'PENDING', 0, "
                + "NOW(6), NOW(6))", studentId, guardianId, phone);
        return jdbcTemplate.queryForObject(
                "SELECT id FROM notification_logs WHERE student_id = ? ORDER BY id DESC LIMIT 1",
                Long.class, studentId);
    }

    private String statusOf(long id) {
        return jdbcTemplate.queryForObject(
                "SELECT status FROM notification_logs WHERE id = ?", String.class, id);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
