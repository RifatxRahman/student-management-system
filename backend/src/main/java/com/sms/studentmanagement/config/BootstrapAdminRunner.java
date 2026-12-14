package com.sms.studentmanagement.config;

import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.repository.UserRepository;
import com.sms.studentmanagement.service.PasswordPolicy;
import java.security.SecureRandom;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
@Slf4j
public class BootstrapAdminRunner implements ApplicationRunner {

    /** SEC-02: ADMIN_PASSWORD খালি হলে এই দৈর্ঘ্যের random password তৈরি হয়। */
    static final int GENERATED_PASSWORD_LENGTH = 20;
    private static final String LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String PASSWORD_CHARS = LETTERS + DIGITS;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties props;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        String username = props.bootstrap().adminUsername();
        if (username == null || username.isBlank()) {
            log.warn("কোনো ব্যবহারকারী নেই এবং ADMIN_USERNAME সেট করা নেই। প্রথম Admin তৈরি হয়নি।");
            return;
        }
        String password = props.bootstrap().adminPassword();
        boolean generated = password == null || password.isBlank();
        if (generated) {
            password = generatePassword();
        } else {
            PasswordPolicy.validate(password, username);
        }

        User admin = new User();
        admin.setUsername(username.trim());
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setFullName("System Admin");
        admin.setRole(Role.ADMIN);
        admin.setStatus(UserStatus.ACTIVE);
        admin.setMustChangePassword(true);
        userRepository.save(admin);
        log.info("প্রথম Admin তৈরি হয়েছে: {}", admin.getUsername());
        if (generated) {
            log.warn("""
                    ============================================================
                     ADMIN_PASSWORD সেট করা ছিল না, তাই random পাসওয়ার্ড তৈরি হয়েছে।
                     ইউজারনেম: {}
                     পাসওয়ার্ড (শুধু এই একবার দেখানো হচ্ছে): {}
                     প্রথম login-এই পাসওয়ার্ড বদলাতে হবে। লগ ফাইল সংরক্ষণ করবেন না।
                    ============================================================""", admin.getUsername(), password);
        }
    }

    private String generatePassword() {
        StringBuilder sb = new StringBuilder(GENERATED_PASSWORD_LENGTH);
        for (int i = 0; i < GENERATED_PASSWORD_LENGTH; i++) {
            sb.append(PASSWORD_CHARS.charAt(RANDOM.nextInt(PASSWORD_CHARS.length())));
        }
        sb.setCharAt(0, LETTERS.charAt(RANDOM.nextInt(LETTERS.length())));
        sb.setCharAt(1, DIGITS.charAt(RANDOM.nextInt(DIGITS.length())));
        return sb.toString();
    }
}
