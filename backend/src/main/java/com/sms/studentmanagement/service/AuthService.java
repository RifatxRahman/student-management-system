package com.sms.studentmanagement.service;

import com.sms.studentmanagement.config.AppProperties;
import com.sms.studentmanagement.entity.RefreshToken;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.RefreshTokenRepository;
import com.sms.studentmanagement.repository.UserRepository;
import com.sms.studentmanagement.security.ClientIpResolver;
import com.sms.studentmanagement.security.LoginRateLimiter;
import com.sms.studentmanagement.util.PhoneNumbers;
import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AppProperties props;
    private final AuditService auditService;
    private final LoginRateLimiter loginRateLimiter;
    private final ClientIpResolver clientIpResolver;

    private String dummyHash;

    public record Tokens(String accessToken, String refreshToken, User user) {
    }

    @PostConstruct
    void init() {
        // ভুল ইউজারনেমেও একই সময় লাগানোর জন্য একটা নকল হ্যাশ
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Tokens login(String username, String password) {
        String clientIp = clientIpResolver.currentIp();
        loginRateLimiter.checkRateLimit(clientIp);

        User user = userRepository.findByUsername(username).orElse(null);
        if (user == null) {
            passwordEncoder.matches(password, dummyHash);
            auditService.logForActor(null, attemptedActorName(username), "AUTH_LOGIN_FAILED", "USER", null,
                    "অস্তিত্বহীন ব্যবহারকারী (" + username + ") দিয়ে লগইনের চেষ্টা", "FAILED", 0L);
            throw invalidCredentials();
        }

        String actorName = ActorNameResolver.displayName(user);
        Instant now = Instant.now();
        if (user.getLockedUntil() != null && user.getLockedUntil().isAfter(now)) {
            auditService.logForActor(user.getId(), actorName, "AUTH_ACCOUNT_LOCKED", "USER", user.getId(),
                    "লকড অ্যাকাউন্টে (" + username + ") লগইনের চেষ্টা", "FAILED", 0L);
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "অনেকবার ভুল চেষ্টা হয়েছে। কিছুক্ষণ পরে আবার চেষ্টা করুন।");
        }

        boolean passwordOk = passwordEncoder.matches(password, user.getPasswordHash());
        if (!passwordOk || user.getStatus() != UserStatus.ACTIVE) {
            registerFailure(user, now);
            auditService.logForActor(user.getId(), actorName, "AUTH_LOGIN_FAILED", "USER", user.getId(),
                    "ভুল পাসওয়ার্ড দিয়ে লগইনের চেষ্টা (ব্যর্থতা সংখ্যা: " + user.getFailedLoginAttempts() + ")", "FAILED", 0L);
            throw invalidCredentials();
        }

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        loginRateLimiter.reset(clientIp);
        auditService.logForActor(user.getId(), actorName, "AUTH_LOGIN_SUCCESS", "USER", user.getId(),
                "ব্যবহারকারী (" + username + ") সফলভাবে লগইন করেছেন।", "SUCCESS", 0L);
        return issueTokens(user);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public Tokens refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw invalidSession();
        }
        RefreshToken token = refreshTokenRepository.findByTokenHash(sha256(rawToken))
                .orElseThrow(AuthService::invalidSession);
        Instant now = Instant.now();

        if (token.getRevokedAt() != null) {
            // একসাথে দুবার ডাকা হলে (১০ সেকেন্ডের মধ্যে) শুধু বাতিল করুন
            if (token.getRevokedAt().isBefore(now.minusSeconds(10))) {
                // পুরনো বাতিল চাবি আবার এসেছে: চুরির সন্দেহ, সব চাবি বাতিল
                // revokeAllActive persistence context পরিষ্কার করে, তাই তার আগেই user-এর তথ্য ও token version নিই
                User tokenUser = token.getUser();
                bumpTokenVersion(tokenUser);
                Long tokenUserId = tokenUser.getId();
                String actorName = ActorNameResolver.displayName(tokenUser);
                refreshTokenRepository.revokeAllActive(tokenUserId, now);
                auditService.logForActor(tokenUserId, actorName,
                        "SECURITY_TOKEN_THEFT_DETECTED", "USER", tokenUserId,
                        "বাতিল রিফ্রেশ টোকেন পুনরায় ব্যবহারের চেষ্টা শনাক্ত হয়েছে! সব অ্যাক্টিভ টোকেন রিভোক করা হয়েছে।", "FAILED", 0L);
            }
            throw invalidSession();
        }
        if (token.getExpiresAt().isBefore(now)) {
            throw invalidSession();
        }
        User user = token.getUser();
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw invalidSession();
        }

        token.setRevokedAt(now);
        return issueTokens(user);
    }

    @Transactional
    public void logout(Long userId, String rawToken) {
        // SEC-11: logout করলে পুরনো access token-ও সাথে সাথে বাতিল
        if (userId != null) {
            userRepository.findById(userId).ifPresent(this::bumpTokenVersion);
        }
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        refreshTokenRepository.findByTokenHash(sha256(rawToken)).ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.setRevokedAt(Instant.now());
                User tokenUser = token.getUser();
                auditService.logForActor(tokenUser.getId(), ActorNameResolver.displayName(tokenUser),
                        "AUTH_LOGOUT", "USER", tokenUser.getId(),
                        "ব্যবহারকারী (" + tokenUser.getUsername() + ") সফলভাবে লগআউট করেছেন।", "SUCCESS", 0L);
            }
        });
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User user = getUser(userId);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            auditService.log("AUTH_PASSWORD_CHANGE_FAILED", "USER", userId, "ভুল বর্তমান পাসওয়ার্ড দিয়ে পরিবর্তনের চেষ্টা।", "FAILED", 0L);
            throw new ApiException(HttpStatus.BAD_REQUEST, "বর্তমান পাসওয়ার্ড ভুল");
        }
        PasswordPolicy.validate(newPassword, user.getUsername());
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "নতুন পাসওয়ার্ড আগেরটার মতো হতে পারবে না");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        // SEC-11: পাসওয়ার্ড বদলালে আগের সব access token অচল
        bumpTokenVersion(user);
        refreshTokenRepository.revokeAllActive(userId, Instant.now());
        auditService.log("AUTH_PASSWORD_CHANGED", "USER", userId, "পাসওয়ার্ড সফলভাবে পরিবর্তন করা হয়েছে।");
    }

    /** লগইন করা ব্যবহারকারী নিজেই নিজের মোবাইল নম্বর বসাতে বা বদলাতে পারেন। */
    @Transactional
    public User updateOwnPhone(Long userId, String phone) {
        User user = getUser(userId);
        String normalized = PhoneNumbers.normalize(phone);
        user.setPhone(normalized);
        auditService.logForActor(user.getId(), ActorNameResolver.displayName(user), "USER_PHONE_UPDATED", "USER",
                user.getId(), user.getUsername() + (normalized == null
                        ? " | নিজের নম্বর মুছে ফেলা হয়েছে" : " | নিজের নম্বর বদলানো হয়েছে"),
                "SUCCESS", 0L);
        return user;
    }

    @Transactional(readOnly = true)
    public User getUser(Long userId) {
        return userRepository.findById(userId).orElseThrow(AuthService::invalidSession);
    }

    private void registerFailure(User user, Instant now) {
        int attempts = user.getFailedLoginAttempts() + 1;
        if (attempts >= props.security().maxFailedAttempts()) {
            user.setLockedUntil(now.plus(props.security().lockMinutes(), ChronoUnit.MINUTES));
            user.setFailedLoginAttempts(0);
            auditService.logForActor(user.getId(), ActorNameResolver.displayName(user), "AUTH_ACCOUNT_LOCKED", "USER", user.getId(),
                    "সর্বোচ্চ ব্যর্থ প্রচেষ্টার পর অ্যাকাউন্ট " + props.security().lockMinutes() + " মিনিটের জন্য লক করা হয়েছে।", "FAILED", 0L);
        } else {
            user.setFailedLoginAttempts(attempts);
        }
    }

    private void bumpTokenVersion(User user) {
        user.setTokenVersion(user.getTokenVersion() + 1);
    }

    private Tokens issueTokens(User user) {
        String raw = randomToken();
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(sha256(raw));
        token.setExpiresAt(Instant.now().plus(props.security().refreshTokenDays(), ChronoUnit.DAYS));
        refreshTokenRepository.save(token);
        return new Tokens(jwtService.createAccessToken(user), raw, user);
    }

    private static String attemptedActorName(String username) {
        if (username == null || username.isBlank()) {
            return null;
        }
        String trimmed = username.trim();
        return trimmed.length() <= 100 ? trimmed : trimmed.substring(0, 100);
    }

    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "ইউজারনেম বা পাসওয়ার্ড ভুল");
    }

    private static ApiException invalidSession() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "সেশন শেষ হয়েছে, আবার লগইন করুন");
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
