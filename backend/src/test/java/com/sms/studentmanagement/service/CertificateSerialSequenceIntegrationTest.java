package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;


import com.sms.studentmanagement.TestMySql;
import com.sms.studentmanagement.entity.CertificateType;
import com.sms.studentmanagement.repository.IssuedCertificateRepository;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * BIZ-03: আসল MySQL-এ সার্টিফিকেট সিরিয়াল নম্বর নেওয়া। আগে নম্বর আসত
 * "prefix-এ কতটি সার্টিফিকেট আছে গুনে + ১", তাই সমান্তরাল ইস্যুতে একই সিরিয়াল আসত
 * এবং UNIQUE constraint-এ একজন ৪০৯ পেত।
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678")
class CertificateSerialSequenceIntegrationTest {

    @Container
    static MySQLContainer mysql = TestMySql.fresh();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired
    CertificateService certificateService;

    @Autowired
    IssuedCertificateRepository certificateRepository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    PlatformTransactionManager transactionManager;

    @Test
    void twentyParallelCallsGetTwentyDistinctSerials() throws Exception {
        int threads = 20;
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);

        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                go.await(); // সবাই তৈরি হলে একসাথে ছুটবে
                return transaction.execute(status -> certificateService.nextSerialNumber(CertificateType.TESTIMONIAL));
            }));
        }
        ready.await();
        go.countDown();

        Set<String> serials = new HashSet<>();
        for (int i = 0; i < futures.size(); i++) {
            serials.add(futures.get(i).get(30, TimeUnit.SECONDS));
        }
        pool.shutdown();

        assertEquals(threads, serials.size(), "একই সিরিয়াল নম্বর দুবার দেওয়া হয়েছে!");
        String prefix = "TM-" + LocalDate.now().getYear() + "-";
        for (int i = 1; i <= threads; i++) {
            assertTrue(serials.contains(prefix + String.format("%04d", i)),
                    prefix + i + " নম্বরটি নেই");
        }
    }

    /** নম্বর গোনা হয় না, সংরক্ষিত counter বাড়ে — তাই মুছে ফেলা সার্টিফিকেটের নম্বর ফিরে আসে না। */
    @Test
    void storedCounterIsUsedInsteadOfRowCount() {
        String periodKey = "BF-" + LocalDate.now().getYear();
        jdbcTemplate.update("INSERT IGNORE INTO certificate_sequences (period_key, sequence_value) VALUES (?, 7)",
                periodKey);

        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        assertEquals(periodKey + "-0008",
                transaction.execute(status -> certificateService.nextSerialNumber(CertificateType.BONAFIDE_CERTIFICATE)));
        assertEquals(periodKey + "-0009",
                transaction.execute(status -> certificateService.nextSerialNumber(CertificateType.BONAFIDE_CERTIFICATE)));
    }

    /** ম্যানুয়াল সিরিয়াল অটো ফরম্যাটে হলে counter ওটার নিচে থাকে না — তাই পরে সংঘর্ষ হয় না। */
    @Test
    void manualSerialInAutoFormatMovesCounterForward() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.execute(status -> {
            certificateRepository.adoptCertificateSequence("TM-2031", 7);
            certificateRepository.adoptCertificateSequence("TM-2031", 42);
            certificateRepository.adoptCertificateSequence("TM-2031", 3); // counter পিছিয়ে যায় না
            return null;
        });
        assertEquals(42, jdbcTemplate.queryForObject(
                "SELECT sequence_value FROM certificate_sequences WHERE period_key = 'TM-2031'",
                Integer.class));
        long afterManual = transaction.execute(status -> {
            certificateRepository.incrementCertificateSequence("TM-2031");
            return certificateRepository.lastIssuedSequenceValue();
        });
        assertEquals(43L, afterManual, "ম্যানুয়াল নম্বরের পরের অটো নম্বর তার পরে আসা উচিত");
    }

    /** V41-এর seed অংশটি হুবহু scratch টেবিলে চালিয়ে পুরনো সিরিয়ালে যাচাই। */
    @Test
    void seedStartsWithHighestExistingSerialPerPrefixAndYear() throws Exception {
        jdbcTemplate.execute("DROP TABLE IF EXISTS v41_seed_certificates");
        jdbcTemplate.execute("DROP TABLE IF EXISTS v41_seed_sequences");
        jdbcTemplate.execute("CREATE TABLE v41_seed_certificates (serial_number VARCHAR(50) NOT NULL)");
        jdbcTemplate.execute("CREATE TABLE v41_seed_sequences LIKE certificate_sequences");

        try {
            jdbcTemplate.update("INSERT INTO v41_seed_certificates (serial_number) VALUES "
                    + "('TM-2018-0003'), ('TM-2018-0007'), ('TM-2018-000009'), "
                    + "('TC-2018-0002'), ('TC-CUSTOM-9'), ('TM-19-1')");

            jdbcTemplate.execute(seedStatement());

            assertEquals(9L, jdbcTemplate.queryForObject(
                    "SELECT sequence_value FROM v41_seed_sequences WHERE period_key = 'TM-2018'",
                    Long.class).longValue(), "ছয় ডিজিটের পুরনো সিরিয়ালও seed-এ ধরা পড়া উচিত");
            assertEquals(2L, jdbcTemplate.queryForObject(
                    "SELECT sequence_value FROM v41_seed_sequences WHERE period_key = 'TC-2018'",
                    Long.class).longValue());
            assertEquals(2, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM v41_seed_sequences", Integer.class), "ভুল ফরম্যাটের সিরিয়াল বাদ পড়া উচিত");
        } finally {
            jdbcTemplate.execute("DROP TABLE IF EXISTS v41_seed_certificates");
            jdbcTemplate.execute("DROP TABLE IF EXISTS v41_seed_sequences");
        }
    }

    @Test
    void incrementWithoutTransactionIsRejected() {
        assertThrows(org.springframework.transaction.IllegalTransactionStateException.class,
                () -> certificateRepository.incrementCertificateSequence("TM-1999"));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM certificate_sequences WHERE period_key = 'TM-1999'", Integer.class));
    }

    @Test
    void certificateSequenceTableAndSeedMigrationExist() {
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                        + "AND table_name = 'certificate_sequences'", Integer.class));
        assertEquals(1, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '41' AND success = 1", Integer.class));
    }

    private String seedStatement() throws Exception {
        String sql;
        try (InputStream in = getClass().getResourceAsStream("/db/migration/V41__certificate_serial_sequence.sql")) {
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        StringBuilder statement = new StringBuilder();
        for (String line : sql.split("\n")) {
            if (line.trim().startsWith("--")) {
                continue;
            }
            statement.append(line).append('\n');
            if (line.trim().endsWith(";")) {
                if (statement.indexOf("INSERT INTO certificate_sequences") >= 0) {
                    return statement.toString()
                            .replace("issued_certificates", "v41_seed_certificates")
                            .replace("certificate_sequences", "v41_seed_sequences")
                            .replace(";", "");
                }
                statement.setLength(0);
            }
        }
        throw new IllegalStateException("V41-এর seed statement পাওয়া যায়নি");
    }
}
