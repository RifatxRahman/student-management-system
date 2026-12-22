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
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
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
 * Audit Logs CSV export আসল MySQL ও আসল HTTP দিয়ে যাচাই করা হয়: ফিল্টার, BOM, বাংলা header,
 * ঢাকার সময়, CSV escaping ও auth। প্রতিটি টেস্ট নিজের আলাদা action দিয়ে সারি খুঁজে।
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678")
class AuditLogCsvExportIntegrationTest {

    private static final String ADMIN_USERNAME = "audit_csv_admin";
    private static final String ADMIN_PASSWORD = "AdminPass123";
    private static final String ADMIN_NAME = "Audit CSV Admin";

    private static final String TARGET_USERNAME = "audit_csv_target";
    private static final String TARGET_NAME = "Audit CSV Karim";

    private static final String CSV_HEADER =
            "সময় (ঢাকা),ব্যবহারকারী,ব্যবহারকারী ID,কাজের কোড,কাজের নাম,বিষয়ের ধরন,বিষয়ের নম্বর,অবস্থা,"
                    + "আইপি ঠিকানা,ক্লায়েন্ট (User-Agent),বিবরণ,সময় (ms)";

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
    void exportMatchesListForSameFiltersAndFormatsCsv() throws Exception {
        String action = "EXPORT_FILTER_ROWS";
        insertAudit(target.getId(), TARGET_NAME, action, 9701L, "csv export test",
                Instant.parse("2026-03-10T06:30:15Z"));
        insertAudit(target.getId(), TARGET_NAME, action, 9702L, "csv export test",
                Instant.parse("2026-03-10T18:30:15Z"));
        insertAudit(admin.getId(), ADMIN_NAME, action, 9703L, "csv export test",
                Instant.parse("2026-03-10T06:40:00Z"));
        insertAudit(target.getId(), TARGET_NAME, action, 9704L, "csv export test",
                Instant.parse("2026-03-11T06:00:00Z"));
        insertAudit(target.getId(), TARGET_NAME, "EXPORT_FILTER_OTHER", 9705L, "csv export test",
                Instant.parse("2026-03-10T06:50:00Z"));

        String query = "action=" + action
                + "&actor=" + target.getId()
                + "&startDate=2026-03-10T00:00:00Z&endDate=2026-03-10T23:59:59Z";

        JsonNode page = search(query);
        List<Long> listIds = entityIds(page);
        assertEquals(List.of(9702L, 9701L), listIds);

        HttpResponse<byte[]> response = export(query);
        assertEquals(200, response.statusCode());

        String contentType = response.headers().firstValue("Content-Type").orElse("");
        assertTrue(contentType.startsWith("text/csv"), "Content-Type: " + contentType);
        assertTrue(contentType.toUpperCase().contains("CHARSET=UTF-8"), "Content-Type: " + contentType);

        String today = LocalDate.now(ZoneId.of("Asia/Dhaka")).toString();
        String disposition = response.headers().firstValue("Content-Disposition").orElse("");
        assertTrue(disposition.contains("attachment"), "Content-Disposition: " + disposition);
        assertTrue(disposition.contains("audit-logs-" + today + ".csv"),
                "Content-Disposition: " + disposition);

        byte[] body = response.body();
        assertTrue(body.length >= 3, "response body খালি");
        assertEquals((byte) 0xEF, body[0], "UTF-8 BOM নেই");
        assertEquals((byte) 0xBB, body[1], "UTF-8 BOM নেই");
        assertEquals((byte) 0xBF, body[2], "UTF-8 BOM নেই");

        String text = new String(body, 3, body.length - 3, StandardCharsets.UTF_8);
        assertTrue(text.endsWith("\r\n"), "শেষ লাইনে CRLF নেই");
        String[] lines = text.split("\r\n", -1);
        assertEquals(lines.length - 1, listIds.size() + 1, "CSV লাইনের সংখ্যা");

        assertEquals(CSV_HEADER, lines[0]);
        List<Long> csvIds = new ArrayList<>();
        for (int i = 1; i < lines.length - 1; i++) {
            String line = lines[i];
            String[] fields = line.split(",", -1);
            assertEquals(12, fields.length, "কলাম সংখ্যা ভুল: " + line);
            assertEquals(action, fields[3]);
            // অজানা action-এর বাংলা নাম নেই, তাই কোডটাই বসে
            assertEquals(action, fields[4]);
            assertEquals("TEST", fields[5]);
            assertEquals(TARGET_NAME, fields[1]);
            csvIds.add(Long.valueOf(fields[6]));
        }
        assertEquals(listIds, csvIds, "তালিকা ও CSV-র সারি মেলেনি");

        // পরিচিত action-এর জন্য বাংলা নামের কলামও ভরে
        insertAudit(admin.getId(), ADMIN_NAME, "STUDENT_CREATED", 9799L, "label check",
                Instant.parse("2026-03-10T07:00:00Z"));
        HttpResponse<byte[]> labeled = export("action=STUDENT_CREATED&entityId=9799");
        assertEquals(200, labeled.statusCode());
        byte[] labeledBody = labeled.body();
        String labeledText = new String(labeledBody, 3, labeledBody.length - 3, StandardCharsets.UTF_8);
        assertTrue(lineContaining(labeledText.split("\r\n", -1), ",9799,")
                        .contains(",STUDENT_CREATED,শিক্ষার্থী তৈরি,TEST,9799,"),
                "বাংলা নামের কলাম ভরেনি: " + labeledText);

        String firstDataLine = lines[1];
        String secondDataLine = lines[2];
        assertTrue(firstDataLine.startsWith("2026-03-11 00:30:15,"),
                "ঢাকার সময় ভুল: " + firstDataLine);
        assertTrue(secondDataLine.startsWith("2026-03-10 12:30:15,"),
                "ঢাকার সময় ভুল: " + secondDataLine);
    }

    @Test
    void exportNeutralizesFormulaPrefixesAndEscapesQuotes() throws Exception {
        String action = "EXPORT_ESCAPE_ROWS";
        insertAudit(admin.getId(), ADMIN_NAME, action, 9801L, "=SUM(A1:A2)",
                Instant.parse("2026-03-12T06:00:00Z"));
        insertAudit(admin.getId(), ADMIN_NAME, action, 9802L, "hello, \"world\"",
                Instant.parse("2026-03-12T06:01:00Z"));
        insertAudit(null, "+Bad, Actor", action, 9803L, "normal",
                Instant.parse("2026-03-12T06:02:00Z"));
        insertAudit(null, null, action, 9804L, "system row",
                Instant.parse("2026-03-12T06:03:00Z"));

        HttpResponse<byte[]> response = export("action=" + action);
        assertEquals(200, response.statusCode());

        byte[] body = response.body();
        String text = new String(body, 3, body.length - 3, StandardCharsets.UTF_8);
        String[] lines = text.split("\r\n", -1);
        assertEquals(6, lines.length, "header + 4 data + শেষ খালি অংশ");

        String formulaLine = lineContaining(lines, ",9801,");
        assertTrue(formulaLine.contains(",'=SUM(A1:A2),0"), "formula prefix ঠেকানো হয়নি: " + formulaLine);

        String quoteLine = lineContaining(lines, ",9802,");
        assertTrue(quoteLine.contains(",\"hello, \"\"world\"\"\",0"),
                "উদ্ধৃতি escaping ভুল: " + quoteLine);

        String badActorLine = lineContaining(lines, ",9803,");
        assertTrue(badActorLine.contains("\"'+Bad, Actor\",," + action + "," + action + ",TEST,9803,"),
                "actor escaping ভুল: " + badActorLine);

        String systemLine = lineContaining(lines, ",9804,");
        assertTrue(systemLine.contains(",সিস্টেম,," + action + "," + action + ",TEST,9804,"),
                "সিস্টেম actor দেখানো হয়নি: " + systemLine);
    }

    @Test
    void exportRequiresAuthentication() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri("/api/admin/audit-logs/export"))
                .GET()
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(401, response.statusCode(), response.body());
    }

    private String lineContaining(String[] lines, String needle) {
        for (String line : Arrays.copyOfRange(lines, 1, lines.length)) {
            if (line.contains(needle)) {
                return line;
            }
        }
        throw new AssertionError("CSV-তে '" + needle + "' পাওয়া যায়নি: " + String.join(" | ", lines));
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

    private void insertAudit(
            Long actorUserId,
            String actorName,
            String action,
            Long entityId,
            String details,
            Instant createdAt) {
        jdbcTemplate.update(
                "INSERT INTO audit_logs (actor_user_id, actor_name, action, entity_type, entity_id, "
                        + "details, status, execution_time_ms, created_at) "
                        + "VALUES (?, ?, ?, 'TEST', ?, ?, 'SUCCESS', 0, ?)",
                ps -> {
                    if (actorUserId == null) {
                        ps.setNull(1, Types.BIGINT);
                    } else {
                        ps.setLong(1, actorUserId);
                    }
                    if (actorName == null) {
                        ps.setNull(2, Types.VARCHAR);
                    } else {
                        ps.setString(2, actorName);
                    }
                    ps.setString(3, action);
                    ps.setLong(4, entityId);
                    ps.setString(5, details);
                    ps.setTimestamp(6, Timestamp.valueOf(
                            LocalDateTime.ofInstant(createdAt, ZoneOffset.UTC)));
                });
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
        HttpRequest request = HttpRequest.newBuilder(
                        uri("/api/admin/audit-logs?size=100&" + query))
                .header("Authorization", "Bearer " + adminToken)
                .GET()
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response.body());
        return mapper.readTree(response.body());
    }

    private HttpResponse<byte[]> export(String query) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(
                        uri("/api/admin/audit-logs/export?" + query))
                .header("Authorization", "Bearer " + adminToken)
                .GET()
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofByteArray());
    }

    private List<Long> entityIds(JsonNode page) {
        List<Long> ids = new ArrayList<>();
        for (JsonNode item : page.get("items")) {
            ids.add(item.get("entityId").asLong());
        }
        return ids;
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
