package com.sms.studentmanagement.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * QUA-01: প্রতিটি অনুরোধের একটা id — লগ, response header আর error message তিন জায়গায় একই।
 *
 * <p>কেন: error লগে কোন অনুরোধের সমস্যা ছিল তা বোঝার উপায় ছিল না। এখন ব্যবহারকারী যে
 * রেফারেন্স নম্বর দেখেন, ঠিক সেই নম্বর দিয়েই server log-এর লাইন খুঁজে পাওয়া যায়।
 *
 * <p>ক্লায়েন্ট নিজে `X-Request-Id` পাঠালে সেটাই ব্যবহার হয় (proxy/gateway থাকলে কাজে লাগে),
 * তবে শুধু নিরীহ অক্ষর হলে — নাহলে নতুন id বানানো হয়।
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "requestId";

    private static final Pattern SAFE_ID = Pattern.compile("^[A-Za-z0-9-]{8,64}$");

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requestId = resolve(request.getHeader(HEADER));
        MDC.put(MDC_KEY, requestId);
        response.setHeader(HEADER, requestId);
        try {
            chain.doFilter(request, response);
        } finally {
            // thread আবার ব্যবহার হবে, তাই পুরনো id রেখে যাওয়া যাবে না
            MDC.remove(MDC_KEY);
        }
    }

    /** ক্লায়েন্টের id গ্রহণযোগ্য হলে সেটাই, নাহলে নতুন। */
    static String resolve(String incoming) {
        if (incoming != null) {
            String value = incoming.trim();
            if (SAFE_ID.matcher(value).matches()) {
                return value;
            }
        }
        return UUID.randomUUID().toString();
    }
}
