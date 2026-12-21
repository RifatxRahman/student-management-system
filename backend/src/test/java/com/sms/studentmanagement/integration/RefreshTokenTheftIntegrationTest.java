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
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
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
 * বাতিল হওয়া পুরোনো refresh token আবার পাঠালে চুরির সন্দেহ হিসেবে ধরা হয়।
 * আসল MySQL ও আসল HTTP দিয়ে যাচাই করা হয়: 401, token version বৃদ্ধি,
 * সব সক্রিয় refresh token বাতিল, এবং audit লগে actor-এর নাম।
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678")
class RefreshTokenTheftIntegrationTest {

    private static final String USERNAME = "refresh_theft_test";
    private static final String PASSWORD = "TeacherPass123";
    private static final String FULL_NAME = "Refresh Theft Test";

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

    private Long userId;

    @BeforeEach
    void createUser() {
        User user = new User();
        user.setUsername(USERNAME);
        user.setPasswordHash(passwordEncoder.encode(PASSWORD));
        user.setFullName(FULL_NAME);
        user.setRole(Role.TEACHER);
        user.setStatus(UserStatus.ACTIVE);
        user.setMustChangePassword(false);
        user.setTokenVersion(0L);
        userId = userRepository.saveAndFlush(user).getId();
    }

    @Test
    void reusedRevokedRefreshTokenIsRejectedAndLogsActorName() throws Exception {
        LoginResult first = login();
        LoginResult second = login();
        assertNotNull(first.refreshToken(), "login response-এ refresh cookie নেই");
        assertNotNull(second.refreshToken(), "দ্বিতীয় login response-এ refresh cookie নেই");

        assertEquals(2, activeTokenCount(), "দুটি login-এর পর দুটি সক্রিয় token থাকা উচিত");

        // প্রথম token-টি এক মিনিট আগে বাতিল করা হয়েছে ধরে নিই; দ্বিতীয়টি এখনো সক্রিয়।
        jdbcTemplate.update(
                "UPDATE refresh_tokens SET revoked_at = UTC_TIMESTAMP(6) - INTERVAL 1 MINUTE "
                        + "WHERE user_id = ? AND revoked_at IS NULL ORDER BY id LIMIT 1",
                userId);
        assertEquals(1, activeTokenCount(), "একটি token বাতিল হলে একটি সক্রিয় থাকা উচিত");

        HttpResponse<String> response = refresh(first.refreshToken());

        assertEquals(401, response.statusCode(), response.body());
        assertEquals(1L, userRepository.findById(userId).orElseThrow().getTokenVersion(),
                "চুরির সন্দেহে token version বাড়া উচিত");
        assertEquals(0, activeTokenCount(), "সব সক্রিয় refresh token বাতিল হওয়া উচিত");
        assertEquals(2, revokedTokenCount(), "দুটি refresh token-ই বাতিল হওয়া উচিত");

        assertEquals(FULL_NAME, jdbcTemplate.queryForObject(
                "SELECT actor_name FROM audit_logs WHERE action = ? AND entity_id = ?",
                String.class, "SECURITY_TOKEN_THEFT_DETECTED", userId));
        assertEquals(userId, jdbcTemplate.queryForObject(
                "SELECT actor_user_id FROM audit_logs WHERE action = ? AND entity_id = ?",
                Long.class, "SECURITY_TOKEN_THEFT_DETECTED", userId));
    }

    private LoginResult login() throws Exception {
        String body = mapper.writeValueAsString(Map.of("username", USERNAME, "password", PASSWORD));
        HttpRequest request = HttpRequest.newBuilder(uri("/api/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response.body());

        JsonNode token = mapper.readTree(response.body()).get("accessToken");
        assertNotNull(token, "login response-এ accessToken নেই");
        String refreshToken = response.headers().allValues("Set-Cookie").stream()
                .filter(value -> value.startsWith("refresh_token="))
                .map(value -> value.substring("refresh_token=".length(), value.indexOf(';')))
                .findFirst()
                .orElse(null);
        return new LoginResult(token.asText(), refreshToken);
    }

    private HttpResponse<String> refresh(String refreshToken) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri("/api/auth/refresh"))
                .header("Cookie", "refresh_token=" + refreshToken)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private int activeTokenCount() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NULL",
                Integer.class, userId);
        return count == null ? 0 : count;
    }

    private int revokedTokenCount() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM refresh_tokens WHERE user_id = ? AND revoked_at IS NOT NULL",
                Integer.class, userId);
        return count == null ? 0 : count;
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }

    private record LoginResult(String accessToken, String refreshToken) {
    }
}
