package com.sms.studentmanagement.security;

import com.sms.studentmanagement.exception.ApiException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * SEC-09: পাবলিক সার্টিফিকেট ভেরিফাই এন্ডপয়েন্টের জন্য স্লাইডিং-উইন্ডো রেট লিমিটার।
 * প্রতি IP এবং প্রতি ভেরিফিকেশন কোড — দুই ভাবেই সীমা আছে, তাই এক কোডে brute force
 * বা এক IP থেকে bulk scraping দুটোই আটকায়।
 */
@Slf4j
@Component
public class PublicVerifyRateLimiter {

    public static final int MAX_REQUESTS_PER_IP = 20;
    public static final int MAX_REQUESTS_PER_CODE = 10;
    static final long WINDOW_SECONDS = 60;

    /** কতটি check পরে পুরনো IP-এর খালি entry পরিষ্কার করা হবে। */
    private static final long CLEANUP_EVERY = 512;

    private final ConcurrentHashMap<String, Deque<Long>> hits = new ConcurrentHashMap<>();
    private final AtomicLong checkCount = new AtomicLong();

    public void check(String clientIp, String code) {
        String ipKey = "ip:" + normalizeIp(clientIp);
        enforce(ipKey, MAX_REQUESTS_PER_IP, clientIp, code);

        String normalizedCode = normalizeCode(code);
        if (!normalizedCode.isEmpty()) {
            enforce("code:" + normalizedCode, MAX_REQUESTS_PER_CODE, clientIp, code);
        }

        if (checkCount.incrementAndGet() % CLEANUP_EVERY == 0) {
            cleanupOldEntries();
        }
    }

    public void reset() {
        hits.clear();
    }

    public void cleanupOldEntries() {
        long windowStart = Instant.now().getEpochSecond() - WINDOW_SECONDS;
        List<String> keys = new ArrayList<>(hits.keySet());
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            Deque<Long> times = hits.get(key);
            if (times == null) {
                continue;
            }
            synchronized (times) {
                while (!times.isEmpty() && times.peekFirst() < windowStart) {
                    times.pollFirst();
                }
                if (times.isEmpty()) {
                    hits.remove(key);
                }
            }
        }
    }

    private void enforce(String key, int max, String clientIp, String code) {
        long now = Instant.now().getEpochSecond();
        long windowStart = now - WINDOW_SECONDS;

        hits.compute(key, (k, times) -> {
            Deque<Long> window = times == null ? new ArrayDeque<>() : times;
            synchronized (window) {
                while (!window.isEmpty() && window.peekFirst() < windowStart) {
                    window.pollFirst();
                }
                if (window.size() >= max) {
                    log.warn("SEC-09: public verify rate limit সীমা ছাড়িয়েছে (ip={}, code={}, window={}s)",
                            normalizeIp(clientIp), maskCode(code), key);
                    throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                            "অনেকবার যাচাইয়ের অনুরোধ পাঠানো হয়েছে। অনুগ্রহ করে ১ মিনিট পর আবার চেষ্টা করুন।");
                }
                window.addLast(now);
            }
            return window;
        });
    }

    private static String normalizeIp(String clientIp) {
        return clientIp == null || clientIp.isBlank() ? "unknown" : clientIp.trim();
    }

    private static String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    /** লগে পুরো কোড লেখা হয় না — শুধু প্রথম ৩ অক্ষর ও দৈর্ঘ্য। */
    private static String maskCode(String code) {
        String normalized = normalizeCode(code);
        if (normalized.isEmpty()) {
            return "-";
        }
        if (normalized.length() <= 6) {
            return "***";
        }
        return normalized.substring(0, 3) + "***" + normalized.length();
    }
}
