package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.AdminUserDtos.CreatedUserResponse;
import com.sms.studentmanagement.dto.AdminUserDtos.TemporaryPasswordResponse;
import com.sms.studentmanagement.dto.UserResponse;
import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.AuditLogRepository;
import com.sms.studentmanagement.repository.RefreshTokenRepository;
import com.sms.studentmanagement.repository.UserRepository;
import com.sms.studentmanagement.security.TemporaryPasswordStore;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminUserService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final TemporaryPasswordStore temporaryPasswordStore;
    private final AuditService auditService;
    private final AuditLogRepository auditLogRepository;

    @Transactional(readOnly = true)
    public List<UserResponse> list() {
        List<User> users = userRepository.findAll(Sort.by("username"));
        // শেষ লগইন audit_logs থেকে আসে (আলাদা কলাম লাগে না); একটাই query-তে সব ইউজারের জন্য
        Map<Long, Instant> lastLogins = new HashMap<>();
        if (!users.isEmpty()) {
            List<Long> ids = users.stream().map(User::getId).toList();
            for (AuditLogRepository.ActorLastLogin row : auditLogRepository.findLastLogins(ids)) {
                lastLogins.put(row.getActorUserId(), row.getLastLoginAt());
            }
        }
        return users.stream()
                .map(user -> UserResponse.from(user, lastLogins.get(user.getId())))
                .toList();
    }

    @Transactional
    public CreatedUserResponse create(String username, String fullName, Role role) {
        return create(username, fullName, role, null);
    }

    @Transactional
    public CreatedUserResponse create(String username, String fullName, Role role, String phone) {
        String normalized = username.trim();
        if (userRepository.existsByUsername(normalized)) {
            throw new ApiException(HttpStatus.CONFLICT, "এই ইউজারনেম আগে থেকেই আছে");
        }
        String temporaryPassword = TemporaryPasswordGenerator.generate();

        User user = new User();
        user.setUsername(normalized);
        user.setFullName(fullName.trim());
        user.setPhone(normalizePhone(phone));
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        user.setMustChangePassword(true);
        userRepository.saveAndFlush(user);

        auditService.log("USER_CREATED", "USER", user.getId(), normalized + " | " + role.name());
        // SEC-10: password response-এ নয়, একবার দেখার token
        String revealToken = temporaryPasswordStore.issue(temporaryPassword);
        return new CreatedUserResponse(
                UserResponse.from(user), revealToken, TemporaryPasswordStore.ttlSeconds());
    }

    @Transactional
    public TemporaryPasswordResponse resetPassword(Long targetId) {
        User user = find(targetId);
        String temporaryPassword = TemporaryPasswordGenerator.generate();

        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        user.setMustChangePassword(true);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        // SEC-11: পুরনো access token-ও অচল করে দাও
        user.setTokenVersion(user.getTokenVersion() + 1);
        // পরিবর্তনগুলো আগে সেভ হবে, তারপর সব পুরনো লগইন বাতিল
        refreshTokenRepository.revokeAllActive(user.getId(), Instant.now());

        // SEC-10: audit-এ শুধু username, password কখনো নয়
        auditService.log("USER_PASSWORD_RESET", "USER", user.getId(), user.getUsername());
        String revealToken = temporaryPasswordStore.issue(temporaryPassword);
        return new TemporaryPasswordResponse(
                user.getUsername(), revealToken, TemporaryPasswordStore.ttlSeconds());
    }

    /** নিজে পাসওয়ার্ড রিসেটের জন্য অ্যাকাউন্টের মোবাইল নম্বর বসানো বা মুছে ফেলা (খালি দিলে মুছে যায়)। */
    @Transactional
    public UserResponse updatePhone(Long targetId, String phone) {
        User user = find(targetId);
        String normalized = normalizePhone(phone);
        user.setPhone(normalized);
        auditService.log("USER_PHONE_UPDATED", "USER", user.getId(),
                user.getUsername() + (normalized == null ? " | নম্বর মুছে ফেলা হয়েছে" : " | নম্বর বদলানো হয়েছে"));
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse deactivate(Long targetId, Long actingAdminId) {
        User user = find(targetId);
        if (user.getId().equals(actingAdminId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "নিজের অ্যাকাউন্ট নিষ্ক্রিয় করা যাবে না");
        }
        if (user.getRole() == Role.ADMIN
                && user.getStatus() == UserStatus.ACTIVE
                && userRepository.countByRoleAndStatus(Role.ADMIN, UserStatus.ACTIVE) <= 1) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "শেষ সক্রিয় Admin নিষ্ক্রিয় করা যাবে না");
        }
        user.setStatus(UserStatus.DEACTIVATED);
        user.setTokenVersion(user.getTokenVersion() + 1);
        refreshTokenRepository.revokeAllActive(user.getId(), Instant.now());
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse activate(Long targetId) {
        User user = find(targetId);
        user.setStatus(UserStatus.ACTIVE);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        return UserResponse.from(user);
    }

    private static String normalizePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        String trimmed = phone.trim();
        String digits = trimmed.replaceAll("[^0-9]", "");
        if (digits.length() < 10 || digits.length() > 15) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "সঠিক মোবাইল নম্বর দিন");
        }
        return trimmed;
    }

    private User find(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("ব্যবহারকারী পাওয়া যায়নি"));
    }
}
