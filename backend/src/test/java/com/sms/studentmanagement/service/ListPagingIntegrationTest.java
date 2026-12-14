package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sms.studentmanagement.TestMySql;
import com.sms.studentmanagement.entity.IssuedCertificate;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentWaiver;
import com.sms.studentmanagement.repository.IssuedCertificateRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.StudentWaiverRepository;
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
 * PERF-02: ওয়েভার, সনদ আর মোছা শিক্ষার্থীর তালিকার পেজড কুয়েরি (আর তাদের count) আসল MySQL-এ চলে কি না।
 *
 * <p>খালি ডেটাবেসেও প্রতিটি কুয়েরি execute হয় — তাই ভুল JPQL, ভুল countQuery বা
 * ভুল parameter বাঁধা থাকলে এখানেই ধরা পড়বে।
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678")
class ListPagingIntegrationTest {

    @Container
    static MySQLContainer mysql = TestMySql.fresh();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Autowired
    StudentWaiverRepository waiverRepository;

    @Autowired
    IssuedCertificateRepository certificateRepository;

    @Autowired
    StudentRepository studentRepository;

    @Test
    void waiverPageQueryRunsOnMySql() {
        Page<StudentWaiver> page = waiverRepository.searchPage(null, null, false, PageRequest.of(0, 10));

        assertEquals(0, page.getTotalElements());
        assertTrue(page.getContent().isEmpty());
    }

    @Test
    void certificatePageQueryRunsOnMySql() {
        Page<IssuedCertificate> page = certificateRepository.searchPage(null, null, null, PageRequest.of(0, 10));

        assertEquals(0, page.getTotalElements());
        assertTrue(page.getContent().isEmpty());
    }

    @Test
    void deletedStudentPageQueryRunsOnMySql() {
        Page<Student> page = studentRepository.findDeletedPageForAdmin(PageRequest.of(0, 10));

        assertEquals(0, page.getTotalElements());
        assertTrue(page.getContent().isEmpty());
    }
}
