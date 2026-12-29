package com.sms.studentmanagement.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sms.studentmanagement.TestMySql;
import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.repository.UserRepository;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * QUA-02: কোন role কোন endpoint-এ যায় তার table-driven test — আসল MySQL আর আসল HTTP দিয়ে।
 *
 * <p>SEC-05 ও BIZ-01 (এবং DB-03-এর method-level নিয়ম) আগে চুপচাপ ভাঙতে পারত, কারণ
 * role × endpoint matrix test ছিল না। এখন প্রতিটি সারি স্পষ্ট প্রত্যাশা ধরে রাখে।
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678")
class RoleEndpointMatrixIntegrationTest {

    private static final String PASSWORD = "MatrixPass123";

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

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    private final Map<Role, String> tokens = new EnumMap<>(Role.class);

    @BeforeEach
    void createUsersAndLogin() throws Exception {
        for (Role role : Role.values()) {
            String username = username(role);
            if (userRepository.findByUsername(username).isEmpty()) {
                User user = new User();
                user.setUsername(username);
                user.setPasswordHash(passwordEncoder.encode(PASSWORD));
                user.setFullName("Matrix " + role.name());
                user.setRole(role);
                user.setStatus(UserStatus.ACTIVE);
                user.setMustChangePassword(false);
                userRepository.save(user);
            }
        }
        tokens.clear();
        for (Role role : Role.values()) {
            tokens.put(role, login(username(role)));
        }
    }

    @Test
    void dashboardIsForAdminAndTeacherOnly() throws Exception {
        expect("/api/dashboard/summary", Role.ADMIN, 200);
        expect("/api/dashboard/summary", Role.TEACHER, 200);
        expect("/api/dashboard/summary", Role.STAFF, 403);
        expect("/api/dashboard/summary", Role.ACCOUNTANT, 403);
        expect("/api/dashboard/summary", Role.GUARDIAN, 403);
        expect("/api/dashboard/summary", Role.STUDENT, 403);
    }

    @Test
    void studentListFollowsStudentManagePermission() throws Exception {
        expect("/api/students", Role.ADMIN, 200);
        expect("/api/students", Role.STAFF, 200); // STAFF role-এ ডিফল্টে STUDENT_MANAGE আছে
        expect("/api/students", Role.TEACHER, 403);
        expect("/api/students", Role.GUARDIAN, 403);
        expect("/api/students", Role.STUDENT, 403);
    }

    /** নতুন STUDENT রোল শুধু নিজের পোর্টাল ব্যবহার করে; অন্য কোনো রোল পোর্টালে ঢুকতে পারে না। */
    @Test
    void studentPortalIsOnlyForStudentRole() throws Exception {
        expect("/api/student/me", Role.ADMIN, 403);
        expect("/api/student/me", Role.TEACHER, 403);
        expect("/api/student/me", Role.STAFF, 403);
        expect("/api/student/me", Role.ACCOUNTANT, 403);
        expect("/api/student/me", Role.GUARDIAN, 403);
        // STUDENT অনুমোদিত, কিন্তু এই fixture ব্যবহারকারীর সাথে কোনো শিক্ষার্থী প্রোফাইল নেই
        HttpResponse<String> response = get("/api/student/me", tokens.get(Role.STUDENT));
        assertEquals(404, response.statusCode(), response.body());
    }

    @Test
    void examRoutineIsNotForOfficeGuardianOrStudent() throws Exception {
        expect("/api/exam-routine", Role.ADMIN, 200);
        expect("/api/exam-routine", Role.STAFF, 403);
        expect("/api/exam-routine", Role.ACCOUNTANT, 403);
        expect("/api/exam-routine", Role.GUARDIAN, 403);
        expect("/api/exam-routine", Role.STUDENT, 403);
    }

    @Test
    void reportExportsAreAdminAccountantAndStaffOnly() throws Exception {
        expect("/api/reports/export/teachers", Role.ADMIN, 200);
        expect("/api/reports/export/teachers", Role.ACCOUNTANT, 200);
        expect("/api/reports/export/teachers", Role.STAFF, 200);
        expect("/api/reports/export/teachers", Role.TEACHER, 403);
        expect("/api/reports/export/teachers", Role.GUARDIAN, 403);
        expect("/api/reports/export/teachers", Role.STUDENT, 403);
    }

    @Test
    void smsAnalyticsIsAdminOnly() throws Exception {
        expect("/api/admin/notifications/analytics", Role.ADMIN, 200);
        expect("/api/admin/notifications/analytics", Role.TEACHER, 403);
        expect("/api/admin/notifications/analytics", Role.ACCOUNTANT, 403);
        expect("/api/admin/notifications/analytics", Role.STAFF, 403);
        expect("/api/admin/notifications/analytics", Role.GUARDIAN, 403);
        expect("/api/admin/notifications/analytics", Role.STUDENT, 403);
    }

    @Test
    void studentPortalAccountManagementRequiresStudentManage() throws Exception {
        // ADMIN ও STAFF (STUDENT_MANAGE সহ) অনুমোদিত; এই fixture-এ শিক্ষার্থী ১ নেই তাই 404
        expect("/api/students/1/portal-account", Role.ADMIN, 404);
        expect("/api/students/1/portal-account", Role.STAFF, 404);
        expect("/api/students/1/portal-account", Role.TEACHER, 403);
        expect("/api/students/1/portal-account", Role.ACCOUNTANT, 403);
        expect("/api/students/1/portal-account", Role.GUARDIAN, 403);
        expect("/api/students/1/portal-account", Role.STUDENT, 403);
    }

    @Test
    void deletedStudentsAreAdminOnly() throws Exception {
        expect("/api/students/deleted", Role.ADMIN, 200);
        expect("/api/students/deleted", Role.STAFF, 403);
        expect("/api/students/deleted", Role.TEACHER, 403);
        expect("/api/students/deleted", Role.GUARDIAN, 403);
    }

    @Test
    void certificatesAreAdminAndStaffOnly() throws Exception {
        expect("/api/certificates", Role.ADMIN, 200);
        expect("/api/certificates", Role.STAFF, 200);
        expect("/api/certificates", Role.TEACHER, 403);
        expect("/api/certificates", Role.GUARDIAN, 403);
    }

    @Test
    void backupStaysAdminOnly() throws Exception {
        expect("/api/admin/backup/summary", Role.ADMIN, 200);
        expect("/api/admin/backup/summary", Role.TEACHER, 403);
        expect("/api/admin/backup/summary", Role.STAFF, 403);
        expect("/api/admin/backup/summary", Role.GUARDIAN, 403);
    }

    @Test
    void userAdminIsAdminOnly() throws Exception {
        expect("/api/admin/users", Role.ADMIN, 200);
        expect("/api/admin/users", Role.TEACHER, 403);
        expect("/api/admin/users", Role.STAFF, 403);
        expect("/api/admin/users", Role.GUARDIAN, 403);
    }

    @Test
    void institutionProfileIsReadableByEveryLoggedInRole() throws Exception {
        expect("/api/institution", Role.ADMIN, 200);
        expect("/api/institution", Role.TEACHER, 200);
        expect("/api/institution", Role.STAFF, 200);
        expect("/api/institution", Role.GUARDIAN, 200);
    }

    @Test
    void anonymousRequestIsRejected() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri("/api/students")).GET().build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(401, response.statusCode(), response.body());
    }

    /** BIZ-01: ADMIN GUARDIAN ব্যবহারকারী বানাতে পারে (আগে DB CHECK constraint আটকাত)। */
    @Test
    void adminCanCreateGuardianUser() throws Exception {
        String body = mapper.writeValueAsString(Map.of(
                "username", "guardian_created_by_admin",
                "fullName", "নতুন অভিভাবক",
                "role", "GUARDIAN"));

        HttpResponse<String> response = post("/api/admin/users", tokens.get(Role.ADMIN), body);

        assertEquals(201, response.statusCode(), response.body());
    }

    private void expect(String path, Role role, int status) throws Exception {
        HttpResponse<String> response = get(path, tokens.get(role));
        assertEquals(status, response.statusCode(), role + " " + path + " → " + response.body());
    }

    private String username(Role role) {
        return "matrix_" + role.name().toLowerCase();
    }

    private String login(String username) throws Exception {
        String body = mapper.writeValueAsString(Map.of("username", username, "password", PASSWORD));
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

    private HttpResponse<String> get(String path, String token) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String token, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Authorization", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
