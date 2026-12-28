package com.sms.studentmanagement.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * SEC-07: কুকি-ভিত্তিক auth endpoint-গুলোতে CSRF token নেই, তাই Origin header যাচাই করা হয়।
 * অন্য সাইট থেকে পাঠানো POST-এ Origin ভিন্ন হবে → 403। Browser সব cross-site POST-এ
 * Origin পাঠায়; Origin না থাকলে (curl, script) request ছেড়ে দেওয়া হয়, আর
 * SameSite=Strict cookie আগের মতোই সুরক্ষা দেয়।
 */
public class SameOriginFilter extends OncePerRequestFilter {

    private static final Set<String> PROTECTED_PATHS = Set.of(
            "/api/auth/login", "/api/auth/refresh", "/api/auth/logout",
            "/api/auth/forgot-password", "/api/auth/reset-password");
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    private static final String FORBIDDEN_BODY =
            "{\"status\":403,\"error\":\"Forbidden\","
                    + "\"message\":\"অনুরোধের উৎস যাচাই করা যায়নি। পাতা রিফ্রেশ করে আবার চেষ্টা করুন।\"}";

    private final ClientIpResolver clientIpResolver;

    public SameOriginFilter(ClientIpResolver clientIpResolver) {
        this.clientIpResolver = clientIpResolver;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        if (isSafe(request.getMethod()) || !isProtected(request.getRequestURI())) {
            chain.doFilter(request, response);
            return;
        }

        String origin = request.getHeader("Origin");
        if (origin == null || origin.isBlank()) {
            // Non-browser client: Origin পাঠায় না। SameSite=Strict cookie এখানে ঝুঁকি কমায়।
            chain.doFilter(request, response);
            return;
        }

        if (!matchesRequestHost(request, origin)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write(FORBIDDEN_BODY);
            return;
        }

        chain.doFilter(request, response);
    }

    private static boolean isSafe(String method) {
        return method == null || SAFE_METHODS.contains(method.toUpperCase(Locale.ROOT));
    }

    private static boolean isProtected(String uri) {
        return uri != null && PROTECTED_PATHS.contains(uri);
    }

    private boolean matchesRequestHost(HttpServletRequest request, String rawOrigin) {
        URI origin = parseUri(rawOrigin);
        if (origin == null || origin.getHost() == null) {
            // "null" (sandboxed iframe) বা ভাঙা মান — বিশ্বাস করা হয় না।
            return false;
        }

        int originPort = origin.getPort() != -1
                ? origin.getPort()
                : defaultPort(origin.getScheme());
        if (originPort == -1) {
            // http/https ছাড়া অন্য scheme এই endpoint-এ অর্থহীন।
            return false;
        }

        boolean trustedProxy = clientIpResolver.isTrustedPeer(request);
        String hostHeader = hostHeader(request, trustedProxy);
        HostAndPort target = parseHostAndPort(hostHeader);
        if (target == null) {
            return false;
        }

        int targetPort = target.port() != -1
                ? target.port()
                : defaultPort(scheme(request, trustedProxy));
        if (targetPort == -1) {
            return false;
        }

        return target.host().equalsIgnoreCase(origin.getHost()) && targetPort == originPort;
    }

    /**
     * nginx `$host` পাঠালে পোর্ট হারিয়ে যায়, তাই custom HTTPS port-এর জন্য
     * trusted proxy-র `X-Forwarded-Host` (host:port) আগে দেখা হয়।
     */
    private static String hostHeader(HttpServletRequest request, boolean trustedProxy) {
        if (trustedProxy) {
            String forwarded = firstEntry(request.getHeader("X-Forwarded-Host"));
            if (forwarded != null) {
                return forwarded;
            }
        }
        return request.getHeader("Host");
    }

    /** শুধু trusted proxy-র পাঠানো X-Forwarded-Proto বিশ্বাস করা হয় (SEC-06/SEC-08-এর মতোই)। */
    private static String scheme(HttpServletRequest request, boolean trustedProxy) {
        if (trustedProxy) {
            String forwarded = firstEntry(request.getHeader("X-Forwarded-Proto"));
            if (forwarded != null) {
                return forwarded;
            }
        }
        return request.isSecure() ? "https" : "http";
    }

    /** একাধিক proxy থাকলে প্রথম entry-ই আসল মান; খালি হলে null। */
    private static String firstEntry(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        int comma = raw.indexOf(',');
        String first = (comma == -1 ? raw : raw.substring(0, comma)).trim();
        return first.isEmpty() ? null : first;
    }

    private static URI parseUri(String raw) {
        try {
            return new URI(raw.trim());
        } catch (URISyntaxException ex) {
            return null;
        }
    }

    /** host বা [ipv6] ফরম্যাট পড়ে; পোর্ট না থাকলে -1, পোর্ট ভাঙা হলে null। */
    private static HostAndPort parseHostAndPort(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }

        String host = raw.trim();
        int port = -1;
        int colon = host.startsWith("[") ? host.indexOf(':', host.indexOf(']')) : host.indexOf(':');
        if (colon != -1) {
            try {
                port = Integer.parseInt(host.substring(colon + 1).trim());
            } catch (NumberFormatException ex) {
                return null;
            }
            if (port < 1 || port > 65535) {
                return null;
            }
            host = host.substring(0, colon);
        }

        return host.isEmpty() ? null : new HostAndPort(host, port);
    }

    private static int defaultPort(String scheme) {
        if (scheme == null) {
            return -1;
        }
        return switch (scheme.toLowerCase(Locale.ROOT)) {
            case "https" -> 443;
            case "http" -> 80;
            default -> -1;
        };
    }

    private record HostAndPort(String host, int port) {
    }
}
