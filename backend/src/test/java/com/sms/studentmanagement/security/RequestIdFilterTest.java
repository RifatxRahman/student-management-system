package com.sms.studentmanagement.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** QUA-01: request id তৈরি, গ্রহণ আর পরিষ্কার করা। */
class RequestIdFilterTest {

    @Test
    void generatesIdWhenHeaderMissing() throws Exception {
        RequestIdFilter filter = new RequestIdFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/students");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        String id = response.getHeader(RequestIdFilter.HEADER);
        assertNotNull(id);
        assertEquals(36, id.length(), "UUID প্রত্যাশিত");
        assertNull(MDC.get(RequestIdFilter.MDC_KEY), "অনুরোধ শেষে MDC পরিষ্কার থাকতে হবে");
    }

    @Test
    void reusesClientIdInsideMdcWhileRunning() throws Exception {
        RequestIdFilter filter = new RequestIdFilter();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/students");
        request.addHeader(RequestIdFilter.HEADER, "school-request-1234");
        MockHttpServletResponse response = new MockHttpServletResponse();
        String[] seen = new String[1];

        filter.doFilter(request, response, new MockFilterChain(
                new jakarta.servlet.http.HttpServlet() {
                    @Override
                    protected void service(jakarta.servlet.http.HttpServletRequest req,
                            jakarta.servlet.http.HttpServletResponse res) {
                        seen[0] = MDC.get(RequestIdFilter.MDC_KEY);
                    }
                }));

        assertEquals("school-request-1234", response.getHeader(RequestIdFilter.HEADER));
        assertEquals("school-request-1234", seen[0], "চলার সময় MDC-তে id থাকতে হবে");
        assertNull(MDC.get(RequestIdFilter.MDC_KEY));
    }

    @Test
    void unsafeClientIdIsReplaced() {
        assertTrue(RequestIdFilter.resolve("bad id with spaces").length() == 36);
        assertTrue(RequestIdFilter.resolve("short").length() == 36);
        assertTrue(RequestIdFilter.resolve("x".repeat(100)).length() == 36);
        assertEquals("abc-123-xyz", RequestIdFilter.resolve("abc-123-xyz"));
    }
}
