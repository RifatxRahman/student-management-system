package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.config.AppProperties;
import com.sms.studentmanagement.entity.RefreshToken;
import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.RefreshTokenRepository;
import com.sms.studentmanagement.repository.UserRepository;
import com.sms.studentmanagement.config.ProxyProperties;
import com.sms.studentmanagement.security.ClientIpResolver;
import com.sms.studentmanagement.security.LoginRateLimiter;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    UserRepository userRepository;

    @Mock
    RefreshTokenRepository refreshTokenRepository;

    @Mock
    JwtService jwtService;

    @Mock
    AuditService auditService;

    @Mock
    LoginRateLimiter loginRateLimiter;

    PasswordEncoder encoder = new BCryptPasswordEncoder();
    AuthService service;
    User user;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties(
                new AppProperties.Security("x".repeat(40), 15, 7, false, 3, 15),
                new AppProperties.Bootstrap("", ""));
        service = new AuthService(
                userRepository,
                refreshTokenRepository,
                encoder,
                jwtService,
                props,
                auditService,
                loginRateLimiter,
                new ClientIpResolver(new ProxyProperties(List.of("127.0.0.1")))
        );
        service.init();

        user = new User();
        user.setUsername("teacher1");
        user.setPasswordHash(encoder.encode("Correct123"));
        user.setRole(Role.TEACHER);
        user.setStatus(UserStatus.ACTIVE);
    }

    @Test
    void locksAccountAfterTooManyWrongPasswords() {
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));

        for (int i = 0; i < 3; i++) {
            assertThrows(ApiException.class, () -> service.login("teacher1", "wrong"));
        }
        ApiException locked = assertThrows(ApiException.class,
                () -> service.login("teacher1", "Correct123"));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, locked.getStatus());
    }

    @Test
    void loginAuditStoresActorIdAndName() {
        user.setId(9L);
        user.setFullName("Teacher One");
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));

        service.login("teacher1", "Correct123");

        verify(auditService).logForActor(eq(9L), eq("Teacher One"), eq("AUTH_LOGIN_SUCCESS"),
                eq("USER"), eq(9L), anyString(), eq("SUCCESS"), eq(0L));
    }

    @Test
    void failedLoginWithKnownUserStoresActorIdAndName() {
        user.setId(9L);
        user.setFullName("Teacher One");
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));

        assertThrows(ApiException.class, () -> service.login("teacher1", "wrong"));

        verify(auditService).logForActor(eq(9L), eq("Teacher One"), eq("AUTH_LOGIN_FAILED"),
                eq("USER"), eq(9L), anyString(), eq("FAILED"), eq(0L));
    }

    @Test
    void failedLoginWithUnknownUsernameStoresAttemptedUsername() {
        when(userRepository.findByUsername("nobody")).thenReturn(Optional.empty());

        assertThrows(ApiException.class, () -> service.login("nobody", "wrong"));

        verify(auditService).logForActor(isNull(), eq("nobody"), eq("AUTH_LOGIN_FAILED"),
                eq("USER"), isNull(), anyString(), eq("FAILED"), eq(0L));
    }

    @Test
    void wrongUsernameAndWrongPasswordGiveSameMessage() {
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));
        when(userRepository.findByUsername("nobody")).thenReturn(Optional.empty());

        ApiException wrongPassword = assertThrows(ApiException.class,
                () -> service.login("teacher1", "wrong"));
        ApiException wrongUser = assertThrows(ApiException.class,
                () -> service.login("nobody", "wrong"));

        assertEquals(wrongPassword.getMessage(), wrongUser.getMessage());
        assertEquals(HttpStatus.UNAUTHORIZED, wrongUser.getStatus());
    }

    @Test
    void changePasswordInvalidatesOldAccessTokens() {
        user.setId(9L);
        user.setTokenVersion(1L);
        when(userRepository.findById(9L)).thenReturn(Optional.of(user));

        service.changePassword(9L, "Correct123", "NewPass1234");

        assertEquals(2L, user.getTokenVersion());
    }

    @Test
    void logoutInvalidatesOldAccessTokens() {
        user.setId(9L);
        user.setTokenVersion(4L);
        when(userRepository.findById(9L)).thenReturn(Optional.of(user));

        service.logout(9L, null);

        assertEquals(5L, user.getTokenVersion());
    }

    @Test
    void logoutAuditStoresActorIdAndName() {
        user.setId(9L);
        user.setFullName("Teacher One");
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setExpiresAt(Instant.now().plusSeconds(60));
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(token));

        service.logout(null, "raw-token");

        verify(auditService).logForActor(eq(9L), eq("Teacher One"), eq("AUTH_LOGOUT"),
                eq("USER"), eq(9L), anyString(), eq("SUCCESS"), eq(0L));
    }

    @Test
    void reusedRefreshTokenAuditStoresActorIdAndName() {
        user.setId(9L);
        user.setFullName("Teacher One");
        user.setTokenVersion(0L);
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setExpiresAt(Instant.now().plusSeconds(60));
        token.setRevokedAt(Instant.now().minusSeconds(60));
        when(refreshTokenRepository.findByTokenHash(anyString())).thenReturn(Optional.of(token));

        assertThrows(ApiException.class, () -> service.refresh("raw-token"));

        verify(auditService).logForActor(eq(9L), eq("Teacher One"), eq("SECURITY_TOKEN_THEFT_DETECTED"),
                eq("USER"), eq(9L), anyString(), eq("FAILED"), eq(0L));
    }

    @Test
    void updateOwnPhoneNormalizesAndAudits() {
        user.setId(9L);
        user.setFullName("Teacher One");
        when(userRepository.findById(9L)).thenReturn(Optional.of(user));

        service.updateOwnPhone(9L, " 01712345678 ");

        assertEquals("01712345678", user.getPhone());
        verify(auditService).logForActor(eq(9L), eq("Teacher One"), eq("USER_PHONE_UPDATED"),
                eq("USER"), eq(9L), anyString(), eq("SUCCESS"), eq(0L));
    }

    @Test
    void updateOwnPhoneRejectsShortNumber() {
        user.setId(9L);
        when(userRepository.findById(9L)).thenReturn(Optional.of(user));

        ApiException ex = assertThrows(ApiException.class, () -> service.updateOwnPhone(9L, "123"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertNull(user.getPhone());
    }

    @Test
    void deactivatedUserCannotLoginEvenWithCorrectPassword() {
        user.setStatus(UserStatus.DEACTIVATED);
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.login("teacher1", "Correct123"));

        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatus());
    }
}
