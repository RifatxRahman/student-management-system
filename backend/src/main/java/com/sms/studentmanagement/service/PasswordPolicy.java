package com.sms.studentmanagement.service;

import com.sms.studentmanagement.exception.ApiException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;

public final class PasswordPolicy {

    /** QUA-03: পাসওয়ার্ডের সর্বনিম্ন দৈর্ঘ্য। */
    private static final int MIN_LENGTH = 10;

    /**
     * QUA-03: সবচেয়ে বেশি ব্যবহৃত দুর্বল পাসওয়ার্ডের তালিকা।
     * `common-passwords.txt` ফাইল না পাওয়া গেলে তালিকা খালি থাকে (বাকি নিয়ম আগের মতোই চলে)।
     */
    private static final Set<String> COMMON = loadCommon();

    private static Set<String> loadCommon() {
        try (InputStream in = PasswordPolicy.class.getResourceAsStream("/common-passwords.txt")) {
            if (in == null) {
                return Set.of();
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                return reader.lines()
                        .map(String::trim)
                        .filter(line -> !line.isEmpty() && !line.startsWith("#"))
                        .map(line -> line.toLowerCase(Locale.ROOT))
                        .collect(Collectors.toUnmodifiableSet());
            }
        } catch (IOException ex) {
            return Set.of();
        }
    }

    private PasswordPolicy() {
    }

    public static void validate(String password, String username) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw bad("পাসওয়ার্ড কমপক্ষে " + MIN_LENGTH + " অক্ষরের হতে হবে");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw bad("পাসওয়ার্ড খুব বড় (সর্বোচ্চ ৭২ বাইট)");
        }
        boolean hasLetter = password.chars().anyMatch(Character::isLetter);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasLetter || !hasDigit) {
            throw bad("পাসওয়ার্ডে অন্তত একটি অক্ষর ও একটি সংখ্যা থাকতে হবে");
        }
        if (username != null && password.equalsIgnoreCase(username)) {
            throw bad("পাসওয়ার্ড ইউজারনেমের মতো হতে পারবে না");
        }
        if (COMMON.contains(password.toLowerCase(Locale.ROOT))) {
            throw bad("এই পাসওয়ার্ডটি খুবই সাধারণ — অন্য পাসওয়ার্ড বেছে নিন");
        }
    }

    private static ApiException bad(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }
}
