package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.AdminUserDtos.CreatedUserResponse;
import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.repository.RefreshTokenRepository;
import com.sms.studentmanagement.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * BIZ-01 regression guard: অভিভাবক portal account বানানোর সময় service
 * সত্যিই GUARDIAN role পাঠায় কি না (database constraint আলাদা টেস্টে যাচাই হয়)।
 */
class AdminUserServiceGuardianRoleTest {

    @Test
    void createKeepsGuardianRoleAndForcesPasswordChange() {
        UserRepository userRepository = mock(UserRepository.class);
        RefreshTokenRepository refreshTokenRepository = mock(RefreshTokenRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

        when(userRepository.existsByUsername("01712345678")).thenReturn(false);
        when(passwordEncoder.encode(any())).thenReturn("$2a$hash");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(99L);
            return saved;
        });

        AdminUserService service = new AdminUserService(
                userRepository, refreshTokenRepository, passwordEncoder,
                new com.sms.studentmanagement.security.TemporaryPasswordStore(),
                mock(AuditService.class),
                mock(com.sms.studentmanagement.repository.AuditLogRepository.class));

        CreatedUserResponse created = service.create("01712345678", "Md. Rahim", Role.GUARDIAN);

        assertEquals(Role.GUARDIAN, created.user().role());
        assertTrue(created.user().mustChangePassword());
        assertEquals("01712345678", created.user().username());
    }
}
