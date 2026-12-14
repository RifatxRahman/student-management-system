package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.CertificateDtos.PublicVerificationResponse;
import com.sms.studentmanagement.security.ClientIpResolver;
import com.sms.studentmanagement.security.PublicVerifyRateLimiter;
import com.sms.studentmanagement.service.CertificateService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/verify")
@RequiredArgsConstructor
public class PublicVerificationController {

    private final CertificateService certificateService;
    private final PublicVerifyRateLimiter rateLimiter;
    private final ClientIpResolver clientIpResolver;

    @GetMapping("/{code}")
    public PublicVerificationResponse verify(@PathVariable String code, HttpServletRequest request) {
        // SEC-09: login ছাড়া খোলা endpoint, তাই প্রতি IP ও প্রতি কোডে সীমা।
        // IP টা ClientIpResolver থেকে — spoof করা X-Forwarded-For দিয়ে সীমা ফাঁকি দেওয়া যায় না।
        rateLimiter.check(clientIpResolver.resolve(request), code);
        return certificateService.verifyPublic(code);
    }
}
