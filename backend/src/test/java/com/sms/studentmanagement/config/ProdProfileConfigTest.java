package com.sms.studentmanagement.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.PropertySourcesPlaceholdersResolver;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.origin.OriginTrackedValue;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

/**
 * SEC-03 regression guard: prod profile-এ refresh cookie ডিফল্টভাবে Secure থাকবে,
 * আর dev (base) profile-এ ঠিক আগের মতোই false থাকবে, যাতে লোকাল HTTP-তে login ভাঙে না।
 * আসল YAML ফাইল দুটোই পড়া হয়, তাই ফাইল বদলালে এই test ফেল করবে।
 */
class ProdProfileConfigTest {

    @Test
    void prodProfileMakesCookieSecureByDefault() throws IOException {
        assertEquals("true", resolveCookieSecure("application-prod.yml", new MockEnvironment()));
    }

    @Test
    void prodProfileStillAllowsExplicitDisable() throws IOException {
        MockEnvironment env = new MockEnvironment().withProperty("COOKIE_SECURE", "false");

        assertEquals("false", resolveCookieSecure("application-prod.yml", env));
    }

    @Test
    void baseProfileKeepsCookieInsecureForLocalDev() throws IOException {
        assertEquals("false", resolveCookieSecure("application.yml", new MockEnvironment()));
    }

    @Test
    void prodProfileDisablesApiDocsAndMovesActuatorToInternalPort() throws IOException {
        Map<String, Object> prod = loadYaml("application-prod.yml");

        assertEquals("false", value(prod, "springdoc.api-docs.enabled"));
        assertEquals("false", value(prod, "springdoc.swagger-ui.enabled"));
        // MANAGEMENT_PORT সেট না থাকলে 8081 (placeholder resolver দিয়ে ডিফল্ট দেখা হয়)।
        assertEquals("8081", resolvedValue(prod, "management.server.port"));
    }

    @Test
    void baseProfileKeepsApiDocsOnApplicationPort() throws IOException {
        Map<String, Object> base = loadYaml("application.yml");

        assertNull(base.get("springdoc.api-docs.enabled"));
        assertNull(base.get("management.server.port"));
    }

    private String resolvedValue(Map<String, Object> yaml, String key) {
        return String.valueOf(new PropertySourcesPlaceholdersResolver(new MockEnvironment())
                .resolvePlaceholders(value(yaml, key)));
    }

    private String value(Map<String, Object> yaml, String key) {
        Object raw = yaml.get(key);
        assertNotNull(raw, key + " নেই");
        if (raw instanceof OriginTrackedValue tracked) {
            raw = tracked.getValue();
        }

        return String.valueOf(raw);
    }

    private String resolveCookieSecure(String yamlFile, MockEnvironment env) throws IOException {
        MapPropertySource source = new MapPropertySource("test", loadYaml(yamlFile));
        Object raw = source.getProperty("app.security.cookie-secure");
        assertNotNull(raw, yamlFile + "-এ app.security.cookie-secure নেই");
        if (raw instanceof OriginTrackedValue tracked) {
            raw = tracked.getValue();
        }

        return String.valueOf(new PropertySourcesPlaceholdersResolver(env).resolvePlaceholders(raw));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadYaml(String yamlFile) throws IOException {
        PropertySource<?> source =
                new YamlPropertySourceLoader().load(yamlFile, new ClassPathResource(yamlFile)).get(0);

        return (Map<String, Object>) source.getSource();
    }
}
