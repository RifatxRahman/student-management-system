package com.sms.studentmanagement.controller;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sms.studentmanagement.config.ProxyProperties;
import com.sms.studentmanagement.dto.CertificateDtos.PublicVerificationResponse;
import com.sms.studentmanagement.exception.GlobalExceptionHandler;
import com.sms.studentmanagement.security.ClientIpResolver;
import com.sms.studentmanagement.security.PublicVerifyRateLimiter;
import com.sms.studentmanagement.service.CertificateService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * SEC-09 regression guard: পাবলিক verify endpoint-এ প্রতি কোড ও প্রতি IP সীমা
 * সত্যিই কাজ করে, আর ক্লায়েন্টের পাঠানো X-Forwarded-For দিয়ে সীমা ফাঁকি দেওয়া যায় না।
 */
class PublicVerificationControllerTest {

    private CertificateService certificateService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        certificateService = mock(CertificateService.class);
        when(certificateService.verifyPublic(anyString())).thenAnswer(inv ->
                new PublicVerificationResponse(false, false, false, null, null, null, null,
                        null, null, inv.getArgument(0), null, null, null, null));

        mvc = MockMvcBuilders.standaloneSetup(new PublicVerificationController(
                        certificateService,
                        new PublicVerifyRateLimiter(),
                        new ClientIpResolver(new ProxyProperties(List.of("172.28.0.0/16")))))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static MockHttpServletRequestBuilder verifyRequest(String code, String remoteAddr) {
        return get("/api/public/verify/{code}", code)
                .with(request -> {
                    request.setRemoteAddr(remoteAddr);
                    return request;
                });
    }

    @Test
    void repeatedAttemptsOnSameCodeAreBlockedWith429() throws Exception {
        String code = "VER-ABCD1234";

        for (int i = 0; i < PublicVerifyRateLimiter.MAX_REQUESTS_PER_CODE; i++) {
            mvc.perform(verifyRequest(code, "203.0.113.50")).andExpect(status().isOk());
        }

        mvc.perform(verifyRequest(code, "203.0.113.50")).andExpect(status().isTooManyRequests());
        verify(certificateService, times(PublicVerifyRateLimiter.MAX_REQUESTS_PER_CODE))
                .verifyPublic(code);
    }

    @Test
    void spoofedForwardedForHeaderDoesNotBypassTheLimit() throws Exception {
        String code = "VER-EFGH5678";

        for (int i = 0; i < PublicVerifyRateLimiter.MAX_REQUESTS_PER_CODE; i++) {
            mvc.perform(verifyRequest(code, "203.0.113.60")
                            .header("X-Forwarded-For", "9.9.9." + (i + 1)))
                    .andExpect(status().isOk());
        }

        mvc.perform(verifyRequest(code, "203.0.113.60")
                        .header("X-Forwarded-For", "9.9.9.99"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void perIpLimitAppliesAcrossDifferentCodes() throws Exception {
        for (int i = 0; i < PublicVerifyRateLimiter.MAX_REQUESTS_PER_IP; i++) {
            mvc.perform(verifyRequest("VER-" + (100000 + i), "203.0.113.70"))
                    .andExpect(status().isOk());
        }

        mvc.perform(verifyRequest("VER-999999", "203.0.113.70"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void distinctClientsBehindTrustedProxyHaveSeparateIpBudgets() throws Exception {
        // trusted proxy (172.28.x) থেকে আসা আলাদা আলাদা client IP → আলাদা budget।
        for (int i = 0; i < PublicVerifyRateLimiter.MAX_REQUESTS_PER_IP; i++) {
            mvc.perform(verifyRequest("VER-KLMN" + i, "172.28.0.5")
                            .header("X-Forwarded-For", "198.51.100.9"))
                    .andExpect(status().isOk());
        }

        mvc.perform(verifyRequest("VER-KLMN-X", "172.28.0.5")
                        .header("X-Forwarded-For", "198.51.100.9"))
                .andExpect(status().isTooManyRequests());

        mvc.perform(verifyRequest("VER-KLMN-Y", "172.28.0.5")
                        .header("X-Forwarded-For", "198.51.100.10"))
                .andExpect(status().isOk());
    }
}
