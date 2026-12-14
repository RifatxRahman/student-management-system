package com.sms.studentmanagement.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sms.studentmanagement.TestMySql;
import com.sms.studentmanagement.security.RequestIdFilter;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/** QUA-01: আসল সার্ভারে প্রতিটি উত্তর একটা request id বহন করে। */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678")
class RequestIdIntegrationTest {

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

    @Test
    void responseAlwaysCarriesRequestId() throws Exception {
        HttpResponse<String> response = get(null);

        assertEquals(401, response.statusCode());
        String id = response.headers().firstValue(RequestIdFilter.HEADER).orElse(null);
        assertTrue(id != null && id.length() == 36, "response-এ UUID থাকা উচিত, পাওয়া গেছে: " + id);
        assertFalse(response.body().contains(id), "security তথ্য body-তে ফেরত যাওয়া উচিত নয়");
    }

    @Test
    void clientSuppliedRequestIdIsKept() throws Exception {
        HttpResponse<String> response = get("school-support-2026");

        assertEquals(401, response.statusCode());
        assertEquals("school-support-2026",
                response.headers().firstValue(RequestIdFilter.HEADER).orElse(null));
    }

    private HttpResponse<String> get(String requestId) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + port + "/api/students"))
                .GET();
        if (requestId != null) {
            builder.header(RequestIdFilter.HEADER, requestId);
        }
        return HttpClient.newHttpClient().send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}
