package com.sms.studentmanagement.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.repository.UserRepository;
import com.sms.studentmanagement.service.PasswordPolicy;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

/** SEC-02: default admin password সরানোর পরের আচরণ। */
class BootstrapAdminRunnerTest {

    private final UserRepository userRepository = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);

    private BootstrapAdminRunner runner(String username, String password) {
        return new BootstrapAdminRunner(userRepository, passwordEncoder,
                new AppProperties(null, new AppProperties.Bootstrap(username, password)));
    }

    private String runAndCaptureRawPassword(String configuredPassword) {
        when(userRepository.count()).thenReturn(0L);
        when(passwordEncoder.encode(any())).thenReturn("encoded");
        runner("admin", configuredPassword).run(null);

        ArgumentCaptor<String> raw = ArgumentCaptor.forClass(String.class);
        verify(passwordEncoder).encode(raw.capture());
        return raw.getValue();
    }

    private User captureSavedAdmin() {
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        return saved.getValue();
    }

    @Test
    void blankPasswordGeneratesRandomPolicyCompliantPassword() {
        String raw = runAndCaptureRawPassword("");

        assertThat(raw).hasSize(BootstrapAdminRunner.GENERATED_PASSWORD_LENGTH);
        assertThatCode(() -> PasswordPolicy.validate(raw, "admin")).doesNotThrowAnyException();
    }

    @Test
    void generatedPasswordIsDifferentOnEachRun() {
        String first = runAndCaptureRawPassword(null);

        UserRepository secondRepo = mock(UserRepository.class);
        PasswordEncoder secondEncoder = mock(PasswordEncoder.class);
        when(secondRepo.count()).thenReturn(0L);
        when(secondEncoder.encode(any())).thenReturn("encoded");
        new BootstrapAdminRunner(secondRepo, secondEncoder,
                new AppProperties(null, new AppProperties.Bootstrap("admin", null))).run(null);
        ArgumentCaptor<String> raw = ArgumentCaptor.forClass(String.class);
        verify(secondEncoder).encode(raw.capture());

        assertThat(raw.getValue()).isNotEqualTo(first);
    }

    @Test
    void adminIsSavedActiveAndMustChangePassword() {
        runAndCaptureRawPassword("");

        User admin = captureSavedAdmin();
        assertThat(admin.getUsername()).isEqualTo("admin");
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(admin.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(admin.isMustChangePassword()).isTrue();
        assertThat(admin.getPasswordHash()).isEqualTo("encoded");
    }

    @Test
    void configuredPasswordIsUsedAsIs() {
        String raw = runAndCaptureRawPassword("StrongPass2026");

        assertThat(raw).isEqualTo("StrongPass2026");
    }

    @Test
    void existingUsersAreLeftAlone() {
        when(userRepository.count()).thenReturn(3L);

        runner("admin", "").run(null);

        verifyNoInteractions(passwordEncoder);
        verify(userRepository, never()).save(any());
    }

    @Test
    void missingUsernameCreatesNoAdmin() {
        when(userRepository.count()).thenReturn(0L);

        runner("", "").run(null);

        verify(userRepository, never()).save(any());
    }
}
