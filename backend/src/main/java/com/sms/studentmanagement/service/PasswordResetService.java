package com.sms.studentmanagement.service;

import com.sms.studentmanagement.config.InstitutionProperties;
import com.sms.studentmanagement.dto.PasswordResetDtos.ForgotPasswordResponse;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.entity.PasswordResetOtp;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.GuardianRepository;
import com.sms.studentmanagement.repository.PasswordResetOtpRepository;
import com.sms.studentmanagement.repository.RefreshTokenRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import com.sms.studentmanagement.repository.UserRepository;
import com.sms.studentmanagement.security.ClientIpResolver;
import com.sms.studentmanagement.security.LoginRateLimiter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * নিজে পাসওয়ার্ড রিসেট (SMS OTP)।
 * ফ্লো: ইউজারনেম দিন → অ্যাকাউন্টে নিবন্ধিত মোবাইলে ৬ সংখ্যার কোড যায় → কোড + নতুন পাসওয়ার্ড দিলে রিসেট হয়।
 * নিরাপত্তা: কোড DB-তে hash হিসেবে থাকে, ১০ মিনিটে মেয়াদ শেষ, ৫ বার ভুল হলে কোড বাতিল,
 * ইউজারনেম থাকুক বা না থাকুক একই উত্তর যায় (অ্যাকাউন্ট ফাঁস হয় না), IP-ভিত্তিক রেট লিমিট আছে।
 */
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);

    static final int OTP_TTL_MINUTES = 10;
    private static final int RESEND_COOLDOWN_SECONDS = 60;
    private static final int MAX_OTP_PER_HOUR = 5;
    private static final int MAX_VERIFY_ATTEMPTS = 5;

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final String GENERIC_MESSAGE =
            "যদি এই ইউজারনেমের সক্রিয় অ্যাকাউন্ট ও নিবন্ধিত মোবাইল নম্বর থাকে, ৬ সংখ্যার কোড পাঠানো হয়েছে। ";
    private static final String CONTACT_OFFICE_HINT =
            "কোড না পেলে অফিসে মোবাইল নম্বর নিবন্ধন করিয়ে নিন।";

    private final UserRepository userRepository;
    private final PasswordResetOtpRepository otpRepository;
    private final TeacherRepository teacherRepository;
    private final GuardianRepository guardianRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final SmsSender smsSender;
    private final AuditService auditService;
    private final InstitutionProperties institutionProperties;
    private final LoginRateLimiter loginRateLimiter;
    private final ClientIpResolver clientIpResolver;

    @Transactional
    public ForgotPasswordResponse requestOtp(String rawUsername) {
        loginRateLimiter.checkRateLimit(clientIpResolver.currentIp());
        String username = rawUsername == null ? "" : rawUsername.trim();
        Instant now = Instant.now();

        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) {
            auditService.logForActor(null, truncate(username), "AUTH_PASSWORD_RESET_REQUESTED", "USER", null,
                    "অস্তিত্বহীন ব্যবহারকারীর জন্য পাসওয়ার্ড রিসেট কোডের অনুরোধ", "FAILED", 0L);
            return genericResponse();
        }

        String actorName = ActorNameResolver.displayName(user);
        if (user.getStatus() != UserStatus.ACTIVE) {
            auditService.logForActor(user.getId(), actorName, "AUTH_PASSWORD_RESET_REQUESTED", "USER", user.getId(),
                    "নিষ্ক্রিয় অ্যাকাউন্টের জন্য পাসওয়ার্ড রিসেট কোডের অনুরোধ", "FAILED", 0L);
            return genericResponse();
        }

        String phone = resolvePhone(user);
        if (phone == null) {
            auditService.logForActor(user.getId(), actorName, "AUTH_PASSWORD_RESET_REQUESTED", "USER", user.getId(),
                    "অ্যাকাউন্টে নিবন্ধিত মোবাইল নম্বর নেই", "FAILED", 0L);
            return genericResponse();
        }

        // বারবার কোড চাওয়া আটকাই: ঘণ্টায় সর্বোচ্চ ৫টি, আর দুইবারের মাঝে ৬০ সেকেন্ড বিরতি।
        // সীমা পেরোলেও একই উত্তর দেওয়া হয়, যাতে অ্যাকাউন্ট আছে কি না বোঝা না যায়।
        long lastHour = otpRepository.countByUserIdAndCreatedAtAfter(user.getId(), now.minusSeconds(3600));
        Optional<PasswordResetOtp> latest = otpRepository.findTopByUserIdOrderByCreatedAtDesc(user.getId());
        boolean tooSoon = latest.isPresent() && latest.get().getCreatedAt() != null
                && latest.get().getCreatedAt().isAfter(now.minusSeconds(RESEND_COOLDOWN_SECONDS));
        if (lastHour >= MAX_OTP_PER_HOUR || tooSoon) {
            auditService.logForActor(user.getId(), actorName, "AUTH_PASSWORD_RESET_REQUESTED", "USER", user.getId(),
                    "কোড অনুরোধের সীমা পেরিয়েছে (ঘণ্টায় " + lastHour + "টি)", "FAILED", 0L);
            return genericResponse();
        }

        // আগের অচল করা হয়নি এমন কোড বাতিল করে নতুন কোড
        List<PasswordResetOtp> active = otpRepository.findByUserIdAndConsumedAtIsNull(user.getId());
        for (int i = 0; i < active.size(); i++) {
            active.get(i).setConsumedAt(now);
        }

        String otp = generateOtp();
        PasswordResetOtp row = new PasswordResetOtp();
        row.setUserId(user.getId());
        row.setOtpHash(hashOtp(user.getId(), otp));
        row.setExpiresAt(now.plusSeconds(OTP_TTL_MINUTES * 60L));
        row.setAttempts(0);
        otpRepository.save(row);

        String message = "[" + institutionProperties.getName() + "] আপনার পাসওয়ার্ড রিসেট কোড: "
                + otp + "। " + OTP_TTL_MINUTES + " মিনিটের মধ্যে ব্যবহার করুন। কাউকে দেবেন না।";
        boolean demo = smsSender.isDemo();
        try {
            smsSender.send(phone, message);
        } catch (RuntimeException ex) {
            log.warn("পাসওয়ার্ড রিসেট SMS পাঠানো যায়নি (user={}): {}", user.getUsername(), ex.getMessage());
            auditService.logForActor(user.getId(), actorName, "AUTH_PASSWORD_RESET_REQUESTED", "USER", user.getId(),
                    "পাসওয়ার্ড রিসেট কোডের SMS পাঠানো যায়নি (" + maskPhone(phone) + ")", "FAILED", 0L);
            return genericResponse();
        }
        if (demo) {
            // ডেমো মোডে আসল SMS যায় না (শুধু লগে মোটা কথা ওঠে), তাই যাচাইয়ের জন্য কোড লগে লেখা হয়।
            // আসল SMS চালু থাকলে এই লাইন কখনো চলে না।
            log.info("[DEMO] পাসওয়ার্ড রিসেট কোড — username={} otp={} (আসল SMS যায়নি)",
                    user.getUsername(), otp);
        }
        auditService.logForActor(user.getId(), actorName, "AUTH_PASSWORD_RESET_REQUESTED", "USER", user.getId(),
                "পাসওয়ার্ড রিসেট কোড পাঠানো হয়েছে (" + maskPhone(phone) + ")", "SUCCESS", 0L);
        return new ForgotPasswordResponse(GENERIC_MESSAGE + CONTACT_OFFICE_HINT, demo);
    }

    /** ভুল কোডেও attempts বাড়ে, তাই ApiException-এ rollback করা হয় না। */
    @Transactional(noRollbackFor = ApiException.class)
    public void resetPassword(String rawUsername, String rawOtp, String newPassword) {
        loginRateLimiter.checkRateLimit(clientIpResolver.currentIp());
        String username = rawUsername == null ? "" : rawUsername.trim();
        Instant now = Instant.now();

        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null || user.getStatus() != UserStatus.ACTIVE) {
            auditService.logForActor(user == null ? null : user.getId(),
                    user == null ? truncate(username) : ActorNameResolver.displayName(user),
                    "AUTH_PASSWORD_RESET_FAILED", "USER", user == null ? null : user.getId(),
                    "পাসওয়ার্ড রিসেটের ব্যর্থ চেষ্টা (অজানা বা নিষ্ক্রিয় অ্যাকাউন্ট)", "FAILED", 0L);
            throw invalidCode();
        }

        String actorName = ActorNameResolver.displayName(user);
        PasswordResetOtp otpRow = otpRepository
                .findTopByUserIdAndConsumedAtIsNullOrderByCreatedAtDesc(user.getId()).orElse(null);
        if (otpRow == null) {
            auditService.logForActor(user.getId(), actorName, "AUTH_PASSWORD_RESET_FAILED", "USER", user.getId(),
                    "সক্রিয় রিসেট কোড নেই", "FAILED", 0L);
            throw invalidCode();
        }
        if (otpRow.getExpiresAt().isBefore(now)) {
            otpRow.setConsumedAt(now);
            auditService.logForActor(user.getId(), actorName, "AUTH_PASSWORD_RESET_FAILED", "USER", user.getId(),
                    "মেয়াদোত্তীর্ণ কোড দিয়ে পাসওয়ার্ড রিসেটের চেষ্টা", "FAILED", 0L);
            throw new ApiException(HttpStatus.BAD_REQUEST, "কোডের মেয়াদ শেষ হয়েছে। আবার কোড নিন।");
        }
        if (otpRow.getAttempts() >= MAX_VERIFY_ATTEMPTS) {
            otpRow.setConsumedAt(now);
            auditService.logForActor(user.getId(), actorName, "AUTH_PASSWORD_RESET_FAILED", "USER", user.getId(),
                    "অনেকবার ভুল কোড — কোড বাতিল করা হয়েছে", "FAILED", 0L);
            throw new ApiException(HttpStatus.BAD_REQUEST, "অনেকবার ভুল কোড দেওয়া হয়েছে। আবার কোড নিন।");
        }

        String otp = rawOtp == null ? "" : rawOtp.trim();
        if (!MessageDigest.isEqual(
                otpRow.getOtpHash().getBytes(StandardCharsets.UTF_8),
                hashOtp(user.getId(), otp).getBytes(StandardCharsets.UTF_8))) {
            otpRow.setAttempts(otpRow.getAttempts() + 1);
            auditService.logForActor(user.getId(), actorName, "AUTH_PASSWORD_RESET_FAILED", "USER", user.getId(),
                    "ভুল কোড দিয়ে পাসওয়ার্ড রিসেটের চেষ্টা (চেষ্টা: " + otpRow.getAttempts() + ")", "FAILED", 0L);
            throw new ApiException(HttpStatus.BAD_REQUEST, "কোড ভুল হয়েছে। আবার দেখে লিখুন।");
        }

        PasswordPolicy.validate(newPassword, user.getUsername());
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "নতুন পাসওয়ার্ড আগেরটার মতো হতে পারবে না");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        // SEC-11-এর মতোই: পাসওয়ার্ড রিসেটে আগের সব লগইন অচল
        user.setTokenVersion(user.getTokenVersion() + 1);
        refreshTokenRepository.revokeAllActive(user.getId(), now);

        List<PasswordResetOtp> active = otpRepository.findByUserIdAndConsumedAtIsNull(user.getId());
        for (int i = 0; i < active.size(); i++) {
            active.get(i).setConsumedAt(now);
        }

        auditService.logForActor(user.getId(), actorName, "AUTH_PASSWORD_RESET_SUCCESS", "USER", user.getId(),
                "SMS OTP দিয়ে পাসওয়ার্ড রিসেট করা হয়েছে", "SUCCESS", 0L);
    }

    /** মোবাইল নম্বর: আগে অ্যাকাউন্টের নিজের নম্বর, তারপর যুক্ত শিক্ষক, তারপর যুক্ত অভিভাবক। */
    private String resolvePhone(User user) {
        String own = normalizePhone(user.getPhone());
        if (own != null) {
            return own;
        }
        Teacher teacher = teacherRepository.findByUserId(user.getId()).orElse(null);
        if (teacher != null) {
            String teacherPhone = normalizePhone(teacher.getPhone());
            if (teacherPhone != null) {
                return teacherPhone;
            }
        }
        Guardian guardian = guardianRepository.findByUserId(user.getId()).orElse(null);
        if (guardian != null) {
            return normalizePhone(guardian.getPhone());
        }
        return null;
    }

    private static String normalizePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        String trimmed = phone.trim();
        String digits = trimmed.replaceAll("[^0-9]", "");
        if (digits.length() < 10 || digits.length() > 15) {
            return null;
        }
        return trimmed;
    }

    private ForgotPasswordResponse genericResponse() {
        return new ForgotPasswordResponse(GENERIC_MESSAGE + CONTACT_OFFICE_HINT, smsSender.isDemo());
    }

    private static ApiException invalidCode() {
        return new ApiException(HttpStatus.BAD_REQUEST, "কোড ভুল বা মেয়াদ শেষ হয়েছে। আবার কোড নিন।");
    }

    private static String generateOtp() {
        return String.valueOf(100000 + RANDOM.nextInt(900000));
    }

    private static String hashOtp(Long userId, String otp) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest((userId + ":" + otp).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String maskPhone(String phone) {
        String digits = phone == null ? "" : phone.replaceAll("[^0-9]", "");
        if (digits.length() < 6) {
            return "***";
        }
        return digits.substring(0, 3) + "****" + digits.substring(digits.length() - 3);
    }

    private static String truncate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= 100 ? trimmed : trimmed.substring(0, 100);
    }
}
