package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.config.InstitutionProperties;
import com.sms.studentmanagement.config.ProxyProperties;
import com.sms.studentmanagement.dto.PasswordResetDtos.ForgotPasswordResponse;
import com.sms.studentmanagement.entity.PasswordResetOtp;
import com.sms.studentmanagement.entity.Role;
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
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock
    UserRepository userRepository;

    @Mock
    PasswordResetOtpRepository otpRepository;

    @Mock
    TeacherRepository teacherRepository;

    @Mock
    GuardianRepository guardianRepository;

    @Mock
    RefreshTokenRepository refreshTokenRepository;

    @Mock
    SmsSender smsSender;

    @Mock
    AuditService auditService;

    @Mock
    LoginRateLimiter loginRateLimiter;

    PasswordEncoder encoder = new BCryptPasswordEncoder();
    PasswordResetService service;
    User user;
    List<PasswordResetOtp> savedRows;
    List<String> sentMessages;

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(
                userRepository,
                otpRepository,
                teacherRepository,
                guardianRepository,
                refreshTokenRepository,
                encoder,
                smsSender,
                auditService,
                new InstitutionProperties(),
                loginRateLimiter,
                new ClientIpResolver(new ProxyProperties(List.of("127.0.0.1"))));

        user = new User();
        user.setId(9L);
        user.setUsername("teacher1");
        user.setFullName("Teacher One");
        user.setPasswordHash(encoder.encode("Correct123"));
        user.setRole(Role.TEACHER);
        user.setStatus(UserStatus.ACTIVE);
        user.setPhone("01712345678");

        savedRows = new ArrayList<>();
        sentMessages = new ArrayList<>();
    }

    /** SMS-এ যাওয়া ৬ সংখ্যার কোড বের করে, যাতে টেস্টে সেটা দিয়ে রিসেট করা যায়। */
    private String captureOtp() {
        when(otpRepository.save(any(PasswordResetOtp.class))).thenAnswer(inv -> {
            PasswordResetOtp row = inv.getArgument(0);
            savedRows.add(row);
            return row;
        });
        org.mockito.Mockito.doAnswer(inv -> {
            sentMessages.add(inv.getArgument(1));
            return null;
        }).when(smsSender).send(anyString(), anyString());

        ForgotPasswordResponse res = service.requestOtp("teacher1");
        assertNotNull(res);
        String message = sentMessages.get(0);
        Matcher matcher = Pattern.compile("(\\d{6})").matcher(message);
        assertTrue(matcher.find(), "SMS-এ ৬ সংখ্যার কোড থাকা উচিত");
        return matcher.group(1);
    }

    private void stubRequestableUser() {
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));
        when(otpRepository.countByUserIdAndCreatedAtAfter(eq(9L), any(Instant.class))).thenReturn(0L);
        when(otpRepository.findTopByUserIdOrderByCreatedAtDesc(9L)).thenReturn(Optional.empty());
        when(otpRepository.findByUserIdAndConsumedAtIsNull(9L)).thenReturn(new ArrayList<>());
        when(smsSender.isDemo()).thenReturn(false);
    }

    @Test
    void requestOtpSendsSixDigitCodeAndStoresOnlyHash() {
        stubRequestableUser();
        String otp = captureOtp();

        assertEquals(6, otp.length());
        assertEquals(1, savedRows.size());
        PasswordResetOtp row = savedRows.get(0);
        assertNull(row.getConsumedAt());
        assertTrue(row.getExpiresAt().isAfter(Instant.now().plusSeconds(8 * 60)));
        assertTrue(!row.getOtpHash().contains(otp), "কোড plaintext-এ রাখা যাবে না");
        verify(auditService).logForActor(eq(9L), eq("Teacher One"), eq("AUTH_PASSWORD_RESET_REQUESTED"),
                eq("USER"), eq(9L), anyString(), eq("SUCCESS"), eq(0L));
    }

    @Test
    void unknownUsernameGetsGenericResponseWithoutSending() {
        when(userRepository.findByUsername("nobody")).thenReturn(Optional.empty());
        when(smsSender.isDemo()).thenReturn(false);

        ForgotPasswordResponse res = service.requestOtp("nobody");

        assertNotNull(res.message());
        verify(smsSender, never()).send(anyString(), anyString());
        verify(otpRepository, never()).save(any());
    }

    @Test
    void userWithoutAnyPhoneGetsGenericResponseWithoutSending() {
        user.setPhone(null);
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));
        when(teacherRepository.findByUserId(9L)).thenReturn(Optional.empty());
        when(guardianRepository.findByUserId(9L)).thenReturn(Optional.empty());
        when(smsSender.isDemo()).thenReturn(false);

        ForgotPasswordResponse res = service.requestOtp("teacher1");

        assertNotNull(res.message());
        verify(smsSender, never()).send(anyString(), anyString());
        verify(otpRepository, never()).save(any());
    }

    @Test
    void teacherPhoneIsUsedWhenUserPhoneIsEmpty() {
        user.setPhone(null);
        Teacher teacher = new Teacher();
        teacher.setPhone("01812345678");
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));
        when(teacherRepository.findByUserId(9L)).thenReturn(Optional.of(teacher));
        when(otpRepository.countByUserIdAndCreatedAtAfter(eq(9L), any(Instant.class))).thenReturn(0L);
        when(otpRepository.findTopByUserIdOrderByCreatedAtDesc(9L)).thenReturn(Optional.empty());
        when(otpRepository.findByUserIdAndConsumedAtIsNull(9L)).thenReturn(new ArrayList<>());
        when(smsSender.isDemo()).thenReturn(false);
        when(otpRepository.save(any(PasswordResetOtp.class))).thenAnswer(inv -> inv.getArgument(0));

        service.requestOtp("teacher1");

        verify(smsSender).send(eq("01812345678"), anyString());
    }

    @Test
    void resendWithinCooldownIsSilentlyIgnored() {
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));
        when(otpRepository.countByUserIdAndCreatedAtAfter(eq(9L), any(Instant.class))).thenReturn(1L);
        PasswordResetOtp recent = new PasswordResetOtp();
        recent.setCreatedAt(Instant.now().minusSeconds(10));
        when(otpRepository.findTopByUserIdOrderByCreatedAtDesc(9L)).thenReturn(Optional.of(recent));
        when(smsSender.isDemo()).thenReturn(false);

        service.requestOtp("teacher1");

        verify(smsSender, never()).send(anyString(), anyString());
        verify(otpRepository, never()).save(any());
    }

    @Test
    void resetWithCorrectOtpChangesPasswordAndRevokesSessions() {
        stubRequestableUser();
        String otp = captureOtp();
        PasswordResetOtp row = savedRows.get(0);
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));
        when(otpRepository.findTopByUserIdAndConsumedAtIsNullOrderByCreatedAtDesc(9L))
                .thenReturn(Optional.of(row));
        when(otpRepository.findByUserIdAndConsumedAtIsNull(9L)).thenReturn(new ArrayList<>(List.of(row)));

        service.resetPassword("teacher1", otp, "NewPass12345");

        assertTrue(encoder.matches("NewPass12345", user.getPasswordHash()));
        assertEquals(1L, user.getTokenVersion());
        assertNull(user.getLockedUntil());
        assertNotNull(row.getConsumedAt());
        verify(refreshTokenRepository).revokeAllActive(eq(9L), any(Instant.class));
        verify(auditService).logForActor(eq(9L), eq("Teacher One"), eq("AUTH_PASSWORD_RESET_SUCCESS"),
                eq("USER"), eq(9L), anyString(), eq("SUCCESS"), eq(0L));
    }

    @Test
    void wrongOtpIncrementsAttemptsAndDoesNotChangePassword() {
        stubRequestableUser();
        String otp = captureOtp();
        String wrong = otp.equals("123456") ? "654321" : "123456";
        PasswordResetOtp row = savedRows.get(0);
        row.setId(1L);
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));
        when(otpRepository.findTopByUserIdAndConsumedAtIsNullOrderByCreatedAtDesc(9L))
                .thenReturn(Optional.of(row));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.resetPassword("teacher1", wrong, "NewPass12345"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals(1, row.getAttempts());
        assertTrue(encoder.matches("Correct123", user.getPasswordHash()));
        assertNull(row.getConsumedAt());
    }

    @Test
    void expiredOtpIsRejectedAndConsumed() {
        PasswordResetOtp row = new PasswordResetOtp();
        row.setUserId(9L);
        row.setExpiresAt(Instant.now().minusSeconds(5));
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));
        when(otpRepository.findTopByUserIdAndConsumedAtIsNullOrderByCreatedAtDesc(9L))
                .thenReturn(Optional.of(row));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.resetPassword("teacher1", "123456", "NewPass12345"));

        assertTrue(ex.getMessage().contains("মেয়াদ"));
        assertNotNull(row.getConsumedAt());
        assertTrue(encoder.matches("Correct123", user.getPasswordHash()));
    }

    @Test
    void weakNewPasswordIsRejectedEvenWithCorrectOtp() {
        stubRequestableUser();
        String otp = captureOtp();
        PasswordResetOtp row = savedRows.get(0);
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));
        when(otpRepository.findTopByUserIdAndConsumedAtIsNullOrderByCreatedAtDesc(9L))
                .thenReturn(Optional.of(row));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.resetPassword("teacher1", otp, "short"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertNull(row.getConsumedAt());
        assertTrue(encoder.matches("Correct123", user.getPasswordHash()));
    }

    @Test
    void deactivatedAccountCannotRequestOrReset() {
        user.setStatus(UserStatus.DEACTIVATED);
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));
        when(smsSender.isDemo()).thenReturn(false);

        service.requestOtp("teacher1");
        verify(smsSender, never()).send(anyString(), anyString());

        assertThrows(ApiException.class, () -> service.resetPassword("teacher1", "123456", "NewPass12345"));
        assertTrue(encoder.matches("Correct123", user.getPasswordHash()));
    }

    @Test
    void resetWithNoActiveOtpFails() {
        when(userRepository.findByUsername("teacher1")).thenReturn(Optional.of(user));
        when(otpRepository.findTopByUserIdAndConsumedAtIsNullOrderByCreatedAtDesc(9L))
                .thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class,
                () -> service.resetPassword("teacher1", "123456", "NewPass12345"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertEquals("কোড ভুল বা মেয়াদ শেষ হয়েছে। আবার কোড নিন।", ex.getMessage());
    }
}
