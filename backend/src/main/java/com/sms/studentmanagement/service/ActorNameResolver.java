package com.sms.studentmanagement.service;

import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.repository.UserRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * রসিদ ও খরচের ভাউচারে আদায়কারী/রেকর্ডকারীর নাম দেখানোর জন্য।
 * JWT-র subject হলো user ID, তাই পুরোনো রেকর্ডে সংখ্যা থাকলে সেটিকে
 * ব্যবহারকারীর পূর্ণ নাম (না থাকলে ইউজারনেম) দিয়ে বদলে দেয়।
 */
@Component
@RequiredArgsConstructor
public class ActorNameResolver {

    private final UserRepository userRepository;

    public String resolve(String actor) {
        if (actor == null) {
            return null;
        }
        String trimmed = actor.trim();
        Long userId = parseId(trimmed);
        if (userId == null) {
            return actor;
        }
        Optional<User> user = userRepository.findById(userId);
        if (user.isEmpty()) {
            return actor;
        }
        String fullName = user.get().getFullName();
        return (fullName != null && !fullName.isBlank()) ? fullName.trim() : user.get().getUsername();
    }

    private Long parseId(String value) {
        if (value.isEmpty()) {
            return null;
        }
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) {
                return null;
            }
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
