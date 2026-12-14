package com.sms.studentmanagement.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * SEC-06: এখানে আর কোনো IP হেডার পড়া হয় না। Client IP-র একমাত্র ঠিকানা
 * {@link ClientIpResolver}, যা শুধু trusted proxy-এর হেডার বিশ্বাস করে।
 */
public final class HttpRequestContext {

    private HttpRequestContext() {
    }

    public static HttpServletRequest getCurrentRequest() {
        ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attrs != null ? attrs.getRequest() : null;
    }

    public static String getUserAgent() {
        HttpServletRequest request = getCurrentRequest();
        if (request == null) {
            return "Internal/Server";
        }
        return getUserAgent(request);
    }

    public static String getUserAgent(HttpServletRequest request) {
        if (request == null) {
            return "Internal/Server";
        }
        String agent = request.getHeader("User-Agent");
        if (agent == null || agent.isBlank()) {
            return "Unknown";
        }
        return agent.length() > 255 ? agent.substring(0, 255) : agent;
    }
}
