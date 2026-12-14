package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sms.studentmanagement.TestMySql;
import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.repository.InvoiceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * PERF-02: get /api/invoices-এর পেজড কুয়েরি আর তার count কুয়েরি আসল MySQL-এ চলে কি না।
 *
 * <p>খালি ডেটাবেসেও JPQL আর countQuery দুইটাই execute হয় — তাই syntax বা parameter
 * বাঁধার ভুল থাকলে এখানেই ধরা পড়বে।
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678")
class InvoicePagingIntegrationTest {

    @Container
    static MySQLContainer mysql = TestMySql.fresh();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired
    InvoiceRepository invoiceRepository;

    @Test
    void pagedQueryAndCountRunOnMySql() {
        Page<Invoice> page = invoiceRepository.searchInvoicePage(
                null, null, null, null, null, null, PageRequest.of(0, 10));

        assertEquals(0, page.getTotalElements());
        assertTrue(page.getContent().isEmpty());
        assertEquals(10, page.getSize());
        assertEquals(0, page.getNumber());
    }
}
