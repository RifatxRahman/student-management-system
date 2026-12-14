package com.sms.studentmanagement.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sms.studentmanagement.config.ProxyProperties;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class SameOriginFilterTest {

    SameOriginFilter filter;

    @BeforeEach
    void setUp() {
        filter = new SameOriginFilter(new ClientIpResolver(new ProxyProperties(List.of("127.0.0.1"))));
    }

    private MockHttpServletRequest request(
            String method, String uri, String host, String origin, String forwardedProto) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.setRemoteAddr("127.0.0.1");
        if (host != null) {
            request.addHeader("Host", host);
        }
        if (origin != null) {
            request.addHeader("Origin", origin);
        }
        if (forwardedProto != null) {
            request.addHeader("X-Forwarded-Proto", forwardedProto);
        }
        return request;
    }

    private MockHttpServletResponse run(MockHttpServletRequest request, MockFilterChain chain) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }

    @Test
    void acceptsSameOriginOnHttpsBehindProxy() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(
                request("POST", "/api/auth/refresh", "localhost", "https://localhost", "https"), chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
    }

    @Test
    void acceptsViteDevProxyOrigin() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(
                request("POST", "/api/auth/login", "localhost:5173", "http://localhost:5173", null), chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
    }

    @Test
    void acceptsCustomHttpsPortViaForwardedHost() throws Exception {
        // nginx `$host` পোর্ট ছাড়া পাঠায়; বাইরের পোর্ট 8443 আসে X-Forwarded-Host-এ।
        MockHttpServletRequest request = request(
                "POST", "/api/auth/login", "localhost", "https://localhost:8443", "https");
        request.addHeader("X-Forwarded-Host", "localhost:8443");

        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(request, chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
    }

    @Test
    void forwardedHostWithPortListUsesFirstEntry() throws Exception {
        MockHttpServletRequest request = request(
                "POST", "/api/auth/refresh", "localhost", "https://localhost:8443", "https");
        request.addHeader("X-Forwarded-Host", "localhost:8443, proxy.internal");

        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(request, chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
    }

    @Test
    void ignoresForwardedHostFromUntrustedPeer() throws Exception {
        MockHttpServletRequest request = request(
                "POST", "/api/auth/login", "localhost", "https://localhost:8443", "https");
        request.setRemoteAddr("203.0.113.5");
        request.addHeader("X-Forwarded-Host", "localhost:8443");

        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(request, chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void blocksHostWithInvalidPort() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(
                request("POST", "/api/auth/login", "localhost:abc", "https://localhost", "https"), chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void blocksNonHttpOriginScheme() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(
                request("POST", "/api/auth/login", "localhost", "file://localhost", "https"), chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void blocksForeignOrigin() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(
                request("POST", "/api/auth/logout", "localhost", "https://evil.example", "https"), chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest());
        String body = response.getContentAsString(StandardCharsets.UTF_8);
        assertTrue(body.contains("যাচাই"));
    }

    @Test
    void blocksPortMismatch() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(
                request("POST", "/api/auth/refresh", "localhost:5174", "http://localhost:5173", null), chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void blocksPortMismatchEvenWhenForwardedHostSaysOtherwise() throws Exception {
        // trusted proxy ভুল/পুরনো পোর্ট পাঠালেও mismatch ব্লক হবে।
        MockHttpServletRequest request = request(
                "POST", "/api/auth/login", "localhost", "https://localhost:9443", "https");
        request.addHeader("X-Forwarded-Host", "localhost:8443");

        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(request, chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void blocksNullOrigin() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(
                request("POST", "/api/auth/refresh", "localhost", "null", "https"), chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void allowsRequestsWithoutOriginHeader() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(
                request("POST", "/api/auth/refresh", "localhost", null, "https"), chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
    }

    @Test
    void ignoresSafeMethods() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(
                request("GET", "/api/auth/me", "localhost", "https://evil.example", "https"), chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
    }

    @Test
    void ignoresOtherPaths() throws Exception {
        MockFilterChain chain = new MockFilterChain();
        MockHttpServletResponse response = run(
                request("POST", "/api/students", "localhost", "https://evil.example", "https"), chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
    }
}
