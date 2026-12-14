package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sms.studentmanagement.TestMySql;
import com.sms.studentmanagement.dto.PageResponse;
import com.sms.studentmanagement.dto.PeopleDtos.StudentSummary;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * DB-02: search index ও search আচরণ আসল MySQL-এ।
 *
 * <p>ফোনে মাঝের অংশ দিয়ে খোঁজা চালু রাখা হয়েছে (LIKE '%q%'), তাই ফোনে index ব্যবহার হয় না।
 * student_code ও certificate serial prefix দিয়ে খোঁজা হয়, তাই ওখানে index লাগে।
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678")
class StudentSearchIndexIntegrationTest {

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
    StudentService studentService;

    @BeforeEach
    void seedStudents() {
        jdbcTemplate.update("DELETE FROM students WHERE student_code LIKE 'D02%'");
        insertStudent("D02STU0001", "Rahim Uddin", "01711223344");
        insertStudent("D02STU0002", "Karim Mia", "01999887766");
    }

    @Test
    void v43IndexesExistInDatabase() {
        Integer indexes = jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics "
                        + "WHERE table_schema = DATABASE() AND index_name IN "
                        + "('idx_students_phone', 'idx_students_father_phone')",
                Integer.class);
        assertEquals(2, indexes);

        Integer migration = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM flyway_schema_history WHERE version = '43' AND success = 1", Integer.class);
        assertEquals(1, migration);
    }

    @Test
    void studentCodePrefixSearchUsesTheUniqueIndex() {
        Map<String, Object> plan = explain(
                "SELECT id FROM students WHERE deleted_at IS NULL AND student_code LIKE 'D02STU%'");

        assertEquals("range", plan.get("type"), "student_code prefix search range scan হওয়া উচিত");
        assertEquals("uk_students_code", plan.get("key"));
    }

    @Test
    void certificateSerialPrefixSearchUsesTheNewIndex() {
        Map<String, Object> plan = explain(
                "SELECT id FROM issued_certificates WHERE serial_number LIKE 'TM-2026%'");

        // serial_number-এ আগেই UNIQUE index ছিল, তাই নতুন index লাগেনি।
        assertEquals("uk_cert_serial", plan.get("key"));
    }

    /** ফোনে মাঝের অংশ দিয়ে খোঁজার সুবিধা রাখা হয়েছে; এতে index ব্যবহার হয় না — এটা জানা সীমা। */
    @Test
    void phoneContainsSearchStillScansTheTable() {
        Map<String, Object> plan = explain(
                "SELECT id FROM students WHERE deleted_at IS NULL AND phone LIKE '%112233%'");

        assertEquals("ALL", plan.get("type"));
    }

    @Test
    void middleDigitsOfPhoneStillFindTheStudent() {
        PageResponse<StudentSummary> result = studentService.search(
                "112233", null, null, null, null, null, 0, 20);

        assertEquals(1, result.totalElements());
        assertEquals("D02STU0001", result.items().get(0).studentCode());
    }

    @Test
    void percentSignIsNoLongerAWildcard() {
        assertEquals(0, studentService.search("0171%9", null, null, null, null, null, 0, 20).totalElements());
        assertEquals(2, studentService.search("D02STU%", null, null, null, null, null, 0, 20).totalElements(),
                "% বাদ যাওয়ায় বাকি থাকে D02STU, যা দুটি কোডেরই prefix");
    }

    private void insertStudent(String code, String name, String phone) {
        jdbcTemplate.update(
                "INSERT INTO students (student_code, full_name, date_of_birth, gender, phone, admission_date, "
                        + "status, created_at, updated_at) VALUES (?, ?, '2012-05-15', 'MALE', ?, "
                        + "'2026-01-05', 'ACTIVE', NOW(6), NOW(6))",
                code, name, phone);
    }

    private Map<String, Object> explain(String sql) {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList("EXPLAIN " + sql);
        assertTrue(rows.size() >= 1, "EXPLAIN কোনো সারি দেয়নি");
        return rows.get(0);
    }
}
