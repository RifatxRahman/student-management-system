package com.sms.studentmanagement.security;

import com.sms.studentmanagement.exception.ApiException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * SEC-10: temporary password কখনো response body-তে সরাসরি যায় না।
 * reset/create একটা one-time token দেয়, আর আসল password মেলে শুধু একবার —
 * এই store থেকে token consume করে। মেয়াদ ২ মিনিট, একবার ব্যবহার হলেই মুছে যায়।
 */
@Component
public class TemporaryPasswordStore {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long TTL_SECONDS = 120;
    private static final int MAX_ENTRIES = 500;

    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();

    /** নতুন password রাখে এবং একবার ব্যবহারযোগ্য token ফেরত দেয়। */
    public String issue(String temporaryPassword) {
        purgeExpired();
        if (entries.size() >= MAX_ENTRIES) {
            purgeOldest();
        }

        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        entries.put(token, new Entry(temporaryPassword, Instant.now().plusSeconds(TTL_SECONDS)));
        return token;
    }

    /** Token-এর password ফেরত দেয়; দ্বিতীয়বার বা মেয়াদ শেষে আর পাওয়া যায় না। */
    public String consume(String token) {
        if (token == null || token.isBlank()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "পাসওয়ার্ড টোকেন পাওয়া যায়নি");
        }

        Entry entry = entries.remove(token.trim());
        if (entry == null) {
            throw new ApiException(HttpStatus.NOT_FOUND,
                    "পাসওয়ার্ড টোকেন পাওয়া যায়নি বা আগেই ব্যবহার হয়েছে। আবার রিসেট করুন।");
        }
        if (Instant.now().isAfter(entry.expiresAt())) {
            throw new ApiException(HttpStatus.GONE,
                    "পাসওয়ার্ড দেখানোর সময় শেষ হয়েছে। আবার রিসেট করুন।");
        }
        return entry.password();
    }

    public static long ttlSeconds() {
        return TTL_SECONDS;
    }

    public void clear() {
        entries.clear();
    }

    private void purgeExpired() {
        Instant now = Instant.now();
        List<String> keys = new ArrayList<>(entries.keySet());
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            Entry entry = entries.get(key);
            if (entry != null && now.isAfter(entry.expiresAt())) {
                entries.remove(key, entry);
            }
        }
    }

    /** সর্বোচ্চ সীমা ছাড়ালে সবচেয়ে পুরনো entry বাদ যায় (কেউ পরে দেখতে পারবে না, password আবার reset করতে হবে)। */
    private void purgeOldest() {
        String oldestKey = null;
        Instant oldest = null;
        for (String key : entries.keySet()) {
            Entry entry = entries.get(key);
            if (entry == null) {
                continue;
            }
            if (oldest == null || entry.expiresAt().isBefore(oldest)) {
                oldest = entry.expiresAt();
                oldestKey = key;
            }
        }
        if (oldestKey != null) {
            entries.remove(oldestKey);
        }
    }

    private record Entry(String password, Instant expiresAt) {
    }
}
