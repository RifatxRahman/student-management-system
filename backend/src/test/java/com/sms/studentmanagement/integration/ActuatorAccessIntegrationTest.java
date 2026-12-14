package com.sms.studentmanagement.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.sms.studentmanagement.TestMySql;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * SEC-08: Swagger/actuator lockdown আসল HTTP-তে কাজ করে কি না।
 * actuator আলাদা (management) পোর্টে আছে, আর `/actuator/prometheus` শুধু trusted
 * network থেকে পড়া যায় — টেস্টের client loopback, যেটা trusted নয়, তাই 401 আশা করা হয়।
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "JWT_SECRET=TestSecretTestSecretTestSecretTestSecret12345678",
            "management.server.port=0",
            // loopback trusted নয় — তাই এই টেস্টের request বাইরের IP হিসেবে গণ্য হয়।
            "app.proxy.trusted=10.0.0.0/8"
        })
class ActuatorAccessIntegrationTest {

    @Container
    static MySQLContainer mysql = TestMySql.fresh();

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
    }

    private final HttpClient client =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @Value("${local.server.port}")
    int port;

    @LocalManagementPort
    int managementPort;

    private HttpResponse<String> get(int targetPort, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + targetPort + path))
                .timeout(Duration.ofSeconds(20))
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void healthStaysPublicOnManagementPort() throws Exception {
        assertEquals(200, get(managementPort, "/actuator/health").statusCode());
    }

    @Test
    void prometheusIsDeniedForUntrustedClient() throws Exception {
        // X-Forwarded-For দিয়ে নিজেকে trusted দেখানোর চেষ্টা করেও কাজ হবে না।
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + managementPort + "/actuator/prometheus"))
                .header("X-Forwarded-For", "172.28.0.5")
                .timeout(Duration.ofSeconds(20))
                .GET()
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        assertEquals(401, response.statusCode());
    }

    @Test
    void actuatorIsNotServedOnTheApplicationPort() throws Exception {
        assertNotEquals(200, get(port, "/actuator/prometheus").statusCode());
    }
}
