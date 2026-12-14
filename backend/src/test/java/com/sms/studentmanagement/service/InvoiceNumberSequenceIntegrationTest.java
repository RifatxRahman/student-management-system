package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sms.studentmanagement.TestMySql;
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
 * BIZ-02: আসল MySQL-এ invoice নম্বর নেওয়া। আগে নম্বর আসত "কতটি invoice আছে গুনে + ১",
 * তাই সমান্তরাল bulk invoice-এ একই নম্বর দুবার আসত এবং UNIQUE constraint-এ batch ভাঙত।
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678")
class InvoiceNumberSequenceIntegrationTest {

    @Container
    static MySQLContainer mysql = TestMySql.fresh();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired
    FeeCollectionService feeService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    PlatformTransactionManager transactionManager;

    @Autowired
    com.sms.studentmanagement.repository.InvoiceRepository invoiceRepository;

    /** LAST_INSERT_ID() connection-ভিত্তিক, তাই transaction ছাড়া increment ডাকা যাবে না। */
    @Test
    void incrementWithoutTransactionIsRejected() {
        assertThrows(org.springframework.transaction.IllegalTransactionStateException.class,
                () -> invoiceRepository.incrementInvoiceSequence("209810"));
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoice_sequences WHERE period_key = '209810'", Integer.class));
    }

    @Test
    void twentyParallelCallsGetTwentyDistinctNumbers() throws Exception {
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
                return transaction.execute(status -> feeService.nextInvoiceNumber("209811"));
            }));
        }
        ready.await();
        go.countDown();

        Set<String> numbers = new HashSet<>();
        for (int i = 0; i < futures.size(); i++) {
            numbers.add(futures.get(i).get(30, TimeUnit.SECONDS));
        }
        pool.shutdown();

        assertEquals(threads, numbers.size(), "একই invoice নম্বর দুবার দেওয়া হয়েছে!");
        for (int i = 1; i <= threads; i++) {
            assertTrue(numbers.contains(String.format("INV-209811-%05d", i)),
                    "INV-209811-" + i + " নম্বরটি নেই");
        }
    }

    /**
     * নম্বর গোনা হয় না, সংরক্ষিত counter বাড়ে। তাই মুছে ফেলা invoice-এর নম্বর
     * পরের invoice-এ ফিরে আসে না এবং পুরনো ডেটার পরে নতুন নম্বর শুরু হয়।
     */
    @Test
    void storedCounterIsUsedInsteadOfRowCount() {
        jdbcTemplate.update("INSERT IGNORE INTO invoice_sequences (period_key, sequence_value) VALUES ('209912', 41)");
        jdbcTemplate.update("UPDATE invoice_sequences SET sequence_value = 41 WHERE period_key = '209912'");

        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        String first = transaction.execute(status -> feeService.nextInvoiceNumber("209912"));
        String second = transaction.execute(status -> feeService.nextInvoiceNumber("209912"));

        assertEquals("INV-209912-00042", first);
        assertEquals("INV-209912-00043", second);
        assertEquals(43L, jdbcTemplate.queryForObject(
                "SELECT sequence_value FROM invoice_sequences WHERE period_key = '209912'", Long.class).longValue());
        assertEquals(0, jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM invoices WHERE invoice_number LIKE 'INV-209912-%'", Integer.class),
                "counter বাড়লেও কোনো invoice তৈরি হয়নি, তাই শুরুটা গোনার উপর নির্ভর করছে না");
    }

    /**
     * V40-এর seed অংশটি এখানে হুবহু চালানো হয় (শুধু টেবিলের নাম scratch টেবিলে বদলে),
     * যাতে পুরনো ডেটা থাকলে প্রতি মাসের সবচেয়ে বড় নম্বর থেকেই শুরু হয়।
     */
    @Test
    void seedStartsWithHighestExistingNumberPerMonth() throws Exception {
        jdbcTemplate.execute("DROP TABLE IF EXISTS v40_seed_invoices");
        jdbcTemplate.execute("DROP TABLE IF EXISTS v40_seed_sequences");
        jdbcTemplate.execute("CREATE TABLE v40_seed_invoices (invoice_number VARCHAR(50) NOT NULL)");
        jdbcTemplate.execute("CREATE TABLE v40_seed_sequences LIKE invoice_sequences");

        try {
            jdbcTemplate.update("INSERT INTO v40_seed_invoices (invoice_number) VALUES "
                    + "('INV-209701-00007'), ('INV-209701-00003'), ('INV-209701-123456'), "
                    + "('INV-2026-001'), ('INV-209702-00009')");

            jdbcTemplate.execute(seedStatement());

            assertEquals(123456L, jdbcTemplate.queryForObject(
                    "SELECT sequence_value FROM v40_seed_sequences WHERE period_key = '209701'",
                    Long.class).longValue(), "ছয় ডিজিটের পুরনো নম্বরও seed-এ ধরা পড়া উচিত");
            assertEquals(9L, jdbcTemplate.queryForObject(
                    "SELECT sequence_value FROM v40_seed_sequences WHERE period_key = '209702'",
                    Long.class).longValue());
            assertEquals(2, jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM v40_seed_sequences", Integer.class), "ভুল ফরম্যাটের নম্বর বাদ পড়া উচিত");
        } finally {
            jdbcTemplate.execute("DROP TABLE IF EXISTS v40_seed_invoices");
            jdbcTemplate.execute("DROP TABLE IF EXISTS v40_seed_sequences");
        }
    }

    private String seedStatement() throws Exception {
        String sql;
        try (java.io.InputStream in = getClass().getResourceAsStream("/db/migration/V40__invoice_number_sequence.sql")) {
            sql = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        }
        StringBuilder statement = new StringBuilder();
        for (String line : sql.split("\n")) {
            if (line.trim().startsWith("--")) {
                continue;
            }
            statement.append(line).append('\n');
            if (line.trim().endsWith(";")) {
                if (statement.indexOf("INSERT INTO invoice_sequences") >= 0) {
                    return statement.toString()
                            .replace("invoices", "v40_seed_invoices")
                            .replace("invoice_sequences", "v40_seed_sequences")
                            .replace(";", "");
                }
                statement.setLength(0);
            }
        }
        throw new IllegalStateException("V40-এর seed statement পাওয়া যায়নি");
    }

    @Test
    void invoiceSequenceTableAndSeedMigrationExist() {
        Integer tables = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() "
                        + "AND table_name = 'invoice_sequences'", Integer.class);
        assertEquals(1, tables);

        Integer applied = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '40' AND success = 1", Integer.class);
        assertEquals(1, applied);
    }
}
