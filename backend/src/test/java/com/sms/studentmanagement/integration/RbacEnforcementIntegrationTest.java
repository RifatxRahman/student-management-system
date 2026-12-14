package com.sms.studentmanagement.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.sms.studentmanagement.TestMySql;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.repository.UserRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * SEC-05: URL rule সত্যিই DB-র permission matrix মানে কি না, আসল MySQL ও আসল HTTP দিয়ে যাচাই।
 * STAFF role-এর ডিফল্টে STUDENT_MANAGE আছে, EXPENSE_MANAGE নেই — দুটোই এখানে প্রমাণ করা হয়।
 */
@Testcontainers(disabledWithoutDocker = true)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678")
class RbacEnforcementIntegrationTest {

    private static final String USERNAME = "staff_rbac_test";
    private static final String PASSWORD = "StaffPass123";

    @Container
    static MySQLContainer mysql = TestMySql.fresh();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    @Value("${local.server.port}")
    int port;

    @Autowired
    UserRepository userRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    JdbcTemplate jdbcTemplate;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach
    void createStaffUser() {
        if (userRepository.findByUsername(USERNAME).isPresent()) {
            return;
        }
        User user = new User();
        user.setUsername(USERNAME);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setFullName("RBAC Test Staff");
        user.setRole(Role.STAFF);
        user.setStatus(UserStatus.ACTIVE);
        user.setMustChangePassword(false);
        userRepository.save(user);
    }

    @Test
    @Order(1)
    void staffCanListStudentsBecauseRoleHasStudentManagePermission() throws Exception {
        HttpResponse<String> response = get("/api/students", accessToken());

        assertEquals(200, response.statusCode(), response.body());
    }

    @Test
    @Order(2)
    void staffCannotCreateExpenseWithoutExpenseManagePermission() throws Exception {
        HttpResponse<String> response = post("/api/expenses", accessToken(), "{}");

        assertEquals(403, response.statusCode(), response.body());
    }

    @Test
    @Order(3)
    void removingStudentManagePermissionFromRoleBlocksStudents() throws Exception {
        jdbcTemplate.update(
                "DELETE rp FROM role_permissions rp JOIN permissions p ON p.id = rp.permission_id"
                        + " WHERE rp.role = 'STAFF' AND p.code = 'STUDENT_MANAGE'");

        HttpResponse<String> response = get("/api/students", accessToken());

        assertEquals(403, response.statusCode(), response.body());
    }

    @Test
    @Order(4)
    void backupEndpointsStayAdminOnlyEvenWithUserManagePermission() throws Exception {
        int granted = jdbcTemplate.update(
                "INSERT INTO role_permissions (role, permission_id, created_at, updated_at)"
                        + " SELECT 'STAFF', id, NOW(6), NOW(6) FROM permissions WHERE code = 'USER_MANAGE'");
        assertEquals(1, granted, "USER_MANAGE STAFF-কে দেওয়া যায়নি, তাই পরীক্ষাটা অর্থহীন");

        String token = accessToken();

        // OPS-01: ডেটাবেস ডাম্প/রিস্টোর USER_MANAGE নয়, শুধু ADMIN role পায়।
        assertEquals(403, get("/api/admin/backup/summary", token).statusCode());
        assertEquals(403, get("/api/admin/backup/full", token).statusCode());
    }

    private String accessToken() throws Exception {
        String body = mapper.writeValueAsString(Map.of("username", USERNAME, "password", PASSWORD));
        HttpRequest request = HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response.body());

        JsonNode token = mapper.readTree(response.body()).get("accessToken");
        assertNotNull(token, "login response-এ accessToken নেই");
        return token.asText();
    }

    private HttpResponse<String> post(String path, String token, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
