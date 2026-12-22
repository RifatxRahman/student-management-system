package com.sms.studentmanagement.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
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
 * Audit Logs পাতার actor, action ও date ফিল্টার আসল MySQL ও আসল HTTP দিয়ে যাচাই করা হয়।
 * audit_logs append-only, তাই প্রতিটি টেস্ট নিজের আলাদা action দিয়ে সারি খুঁজে।
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678")
class AuditLogFilterIntegrationTest {

    private static final String ADMIN_USERNAME = "audit_filter_admin";
    private static final String ADMIN_PASSWORD = "AdminPass123";
    private static final String ADMIN_NAME = "Audit Filter Admin";

    private static final String TARGET_USERNAME = "audit_filter_target";
    private static final String TARGET_NAME = "Audit Filter Karim";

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

    private User admin;
    private User target;
    private String adminToken;

    @BeforeEach
    void setUp() throws Exception {
        admin = findOrCreate(ADMIN_USERNAME, ADMIN_NAME, Role.ADMIN, ADMIN_PASSWORD);
        target = findOrCreate(TARGET_USERNAME, TARGET_NAME, Role.TEACHER, "TeacherPass123");
        adminToken = login(ADMIN_USERNAME, ADMIN_PASSWORD);
    }

    @Test
    void actorFilterMatchesSnapshotNameUsernameNumericIdAndLiveName() throws Exception {
        String action = "FILTER_ACTOR_ROWS";
        insertAudit(admin.getId(), ADMIN_NAME, action, 9301L, Instant.parse("2026-02-01T10:00:00Z"));
        insertAudit(target.getId(), TARGET_NAME, action, 9302L, Instant.parse("2026-02-01T10:01:00Z"));
        insertAudit(999999L, "Former Name Snapshot", action, 9303L, Instant.parse("2026-02-01T10:02:00Z"));

        assertEquals(List.of(9302L), entityIds(search("action=" + action + "&actor=Karim")));
        assertEquals(List.of(9302L), entityIds(search("action=" + action + "&actor=" + TARGET_USERNAME)));
        assertEquals(List.of(9302L), entityIds(search("action=" + action + "&actor=" + target.getId())));
        assertEquals(List.of(9303L), entityIds(search("action=" + action + "&actor=Former+Name")));

        JsonNode karimItem = itemsOf(search("action=" + action + "&actor=Karim")).get(0);
        assertEquals(TARGET_NAME, karimItem.get("actorUsername").asText());
    }

    @Test
    void actionFilterReturnsOnlyThatActionAndActionsEndpointListsIt() throws Exception {
        String alpha = "FILTER_ACTION_ALPHA";
        String beta = "FILTER_ACTION_BETA";
        insertAudit(admin.getId(), ADMIN_NAME, alpha, 9401L, Instant.parse("2026-02-02T10:00:00Z"));
        insertAudit(admin.getId(), ADMIN_NAME, beta, 9402L, Instant.parse("2026-02-02T10:01:00Z"));

        assertEquals(List.of(9401L), entityIds(search("action=" + alpha)));
        assertEquals(List.of(9402L), entityIds(search("action=" + beta)));

        HttpResponse<String> actionsResponse = get("/api/admin/audit-logs/actions");
        assertEquals(200, actionsResponse.statusCode(), actionsResponse.body());
        List<String> actions = new ArrayList<>();
        for (JsonNode node : mapper.readTree(actionsResponse.body())) {
            actions.add(node.asText());
        }
        assertTrue(actions.contains(alpha), "actions endpoint-এ alpha নেই");
        assertTrue(actions.contains(beta), "actions endpoint-এ beta নেই");
    }

    @Test
    void dateRangeIncludesBothBoundariesAndExcludesOutsideRows() throws Exception {
        String action = "FILTER_DATE_ROWS";
        insertAudit(admin.getId(), ADMIN_NAME, action, 9501L, Instant.parse("2026-01-09T23:59:59.999Z"));
        insertAudit(admin.getId(), ADMIN_NAME, action, 9502L, Instant.parse("2026-01-10T00:00:00Z"));
        insertAudit(admin.getId(), ADMIN_NAME, action, 9503L, Instant.parse("2026-01-10T06:30:00Z"));
        insertAudit(admin.getId(), ADMIN_NAME, action, 9504L, Instant.parse("2026-01-10T12:00:00Z"));
        insertAudit(admin.getId(), ADMIN_NAME, action, 9505L, Instant.parse("2026-01-10T12:00:00.001Z"));

        JsonNode range = search("action=" + action
                + "&startDate=2026-01-10T00:00:00Z&endDate=2026-01-10T12:00:00Z");
        assertEquals(List.of(9504L, 9503L, 9502L), entityIds(range));
        assertEquals(3, range.get("totalElements").asInt());

        JsonNode startOnly = search("action=" + action + "&startDate=2026-01-10T00:00:00Z");
        assertEquals(List.of(9505L, 9504L, 9503L, 9502L), entityIds(startOnly));

        JsonNode endOnly = search("action=" + action + "&endDate=2026-01-10T00:00:00Z");
        assertEquals(List.of(9502L, 9501L), entityIds(endOnly));
    }

    @Test
    void combinedActorActionAndDateFiltersNarrowTheResult() throws Exception {
        String action = "FILTER_COMBINED_ROWS";
        insertAudit(target.getId(), TARGET_NAME, action, 9601L, Instant.parse("2026-03-05T08:00:00Z"));
        insertAudit(admin.getId(), ADMIN_NAME, action, 9602L, Instant.parse("2026-03-05T08:05:00Z"));
        insertAudit(target.getId(), TARGET_NAME, action, 9603L, Instant.parse("2026-03-07T08:00:00Z"));
        insertAudit(target.getId(), TARGET_NAME, "FILTER_COMBINED_OTHER", 9604L, Instant.parse("2026-03-05T08:10:00Z"));

        JsonNode result = search("action=" + action
                + "&actor=" + target.getId()
                + "&startDate=2026-03-05T00:00:00Z&endDate=2026-03-05T23:59:59Z");
        assertEquals(List.of(9601L), entityIds(result));
        assertEquals(1, result.get("totalElements").asInt());
    }

    private User findOrCreate(String username, String fullName, Role role, String password) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            User user = new User();
            user.setUsername(username);
            user.setPasswordHash(passwordEncoder.encode(password));
            user.setFullName(fullName);
            user.setRole(role);
            user.setStatus(UserStatus.ACTIVE);
            user.setMustChangePassword(false);
            user.setTokenVersion(0L);
            return userRepository.saveAndFlush(user);
        });
    }

    private void insertAudit(Long actorUserId, String actorName, String action, Long entityId, Instant createdAt) {
        jdbcTemplate.update(
                "INSERT INTO audit_logs (actor_user_id, actor_name, action, entity_type, entity_id, "
                        + "details, status, execution_time_ms, created_at) "
                        + "VALUES (?, ?, ?, 'TEST', ?, ?, 'SUCCESS', 0, ?)",
                actorUserId,
                actorName,
                action,
                entityId,
                "filter test",
                LocalDateTime.ofInstant(createdAt, ZoneOffset.UTC));
    }

    private String login(String username, String password) throws Exception {
        String body = mapper.writeValueAsString(Map.of("username", username, "password", password));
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

    private JsonNode search(String query) throws Exception {
        HttpResponse<String> response = get("/api/admin/audit-logs?size=100&" + query);
        assertEquals(200, response.statusCode(), response.body());
        return mapper.readTree(response.body());
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri(path))
                .header("Authorization", "Bearer " + adminToken)
                .GET()
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private List<Long> entityIds(JsonNode page) {
        List<Long> ids = new ArrayList<>();
        for (JsonNode item : itemsOf(page)) {
            ids.add(item.get("entityId").asLong());
        }
        return ids;
    }

    private JsonNode itemsOf(JsonNode page) {
        return page.get("items");
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
