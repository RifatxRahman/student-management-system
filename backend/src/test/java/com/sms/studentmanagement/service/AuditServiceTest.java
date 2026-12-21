package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.PageResponse;
import com.sms.studentmanagement.dto.PeopleDtos.AuditLogResponse;
import com.sms.studentmanagement.entity.AuditLog;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.repository.AuditLogRepository;
import com.sms.studentmanagement.repository.UserRepository;
import com.sms.studentmanagement.security.ClientIpResolver;
import com.sms.studentmanagement.config.ProxyProperties;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    AuditLogRepository auditLogRepository;

    @Mock
    UserRepository userRepository;

    @Mock
    AuditLogWriter auditLogWriter;

    ClientIpResolver clientIpResolver = new ClientIpResolver(new ProxyProperties(List.of("127.0.0.1")));

    AuditService service;

    @BeforeEach
    void setUp() {
        service = new AuditService(auditLogRepository, auditLogWriter, userRepository, clientIpResolver);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(long userId) {
        Jwt jwt = Jwt.withTokenValue("test-token")
                .header("alg", "none")
                .subject(String.valueOf(userId))
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }

    @Test
    void log_capturesActionAndMasksDetails() {
        String details = "পাসওয়ার্ড পরিবর্তন password: mysecret123 এবং Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.abc";
        service.log("AUTH_PASSWORD_CHANGED", "USER", 5L, details, "SUCCESS", 45L);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogWriter).write(captor.capture());

        AuditLog saved = captor.getValue();
        assertEquals("AUTH_PASSWORD_CHANGED", saved.getAction());
        assertEquals("USER", saved.getEntityType());
        assertEquals(5L, saved.getEntityId());
        assertEquals("SUCCESS", saved.getStatus());
        assertEquals(45L, saved.getExecutionTimeMs());
        // Verify sensitive data masked
        assertNotNull(saved.getDetails());
        org.junit.jupiter.api.Assertions.assertFalse(saved.getDetails().contains("mysecret123"));
        org.junit.jupiter.api.Assertions.assertTrue(saved.getDetails().contains("***PROTECTED***"));
        assertNull(saved.getActorName());
    }

    @Test
    void log_storesActorNameSnapshot() {
        authenticateAs(82L);
        User user = new User();
        user.setId(82L);
        user.setUsername("verify_admin");
        user.setFullName("Verify Admin");
        when(userRepository.findById(82L)).thenReturn(Optional.of(user));

        service.log("FEES_COLLECTED", "FEE_PAYMENT", 7L, "টাকা জমা");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogWriter).write(captor.capture());
        assertEquals(82L, captor.getValue().getActorUserId());
        assertEquals("Verify Admin", captor.getValue().getActorName());
    }

    @Test
    void logForActor_storesExplicitActorWithoutSecurityContext() {
        service.logForActor(82L, "Verify Admin", "AUTH_LOGIN_SUCCESS", "USER", 82L, "লগইন", "SUCCESS", 0L);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogWriter).write(captor.capture());
        assertEquals(82L, captor.getValue().getActorUserId());
        assertEquals("Verify Admin", captor.getValue().getActorName());
    }

    @Test
    void log_storesUnknownActorWhenUserNoLongerExists() {
        authenticateAs(83L);
        when(userRepository.findById(83L)).thenReturn(Optional.empty());

        service.log("FEES_COLLECTED", "FEE_PAYMENT", 7L, "টাকা জমা");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(auditLogWriter).write(captor.capture());
        assertEquals(ActorNameResolver.UNKNOWN_ACTOR, captor.getValue().getActorName());
    }

    @Test
    void search_returnsPaginatedResponseWithUsernames() {
        AuditLog log1 = new AuditLog();
        log1.setId(101L);
        log1.setActorUserId(1L);
        log1.setAction("STUDENT_CREATED");
        log1.setEntityType("STUDENT");
        log1.setEntityId(10L);
        log1.setStatus("SUCCESS");
        log1.setDetails("নতুন শিক্ষার্থী ভর্তি");

        List<AuditLog> logList = new ArrayList<>();
        logList.add(log1);
        PageImpl<AuditLog> page = new PageImpl<>(logList, PageRequest.of(0, 10), 1);

        when(auditLogRepository.searchAdvanced(
                eq("STUDENT"), eq(10L), eq("STUDENT_CREATED"), eq("SUCCESS"),
                eq(null), eq(null), eq(null), eq(null), any(PageRequest.class)
        )).thenReturn(page);

        User user = new User();
        user.setId(1L);
        user.setUsername("admin");
        List<User> users = new ArrayList<>();
        users.add(user);
        when(userRepository.findAllById(any())).thenReturn(users);

        PageResponse<AuditLogResponse> response = service.search(
                "STUDENT", 10L, "STUDENT_CREATED", "SUCCESS", null, null, null, 0, 10
        );

        assertNotNull(response);
        assertEquals(1, response.items().size());
        assertEquals("admin", response.items().get(0).actorUsername());
        assertEquals("SUCCESS", response.items().get(0).status());
    }

    @Test
    void search_prefersFullNameForActor() {
        AuditLog log1 = new AuditLog();
        log1.setId(102L);
        log1.setActorUserId(81L);
        log1.setAction("FEES_COLLECTED");
        log1.setEntityType("FEE_PAYMENT");
        log1.setStatus("SUCCESS");

        when(auditLogRepository.searchAdvanced(
                eq(null), eq(null), eq(null), eq(null),
                eq(null), eq(null), eq(null), eq(null), any(PageRequest.class)
        )).thenReturn(new PageImpl<>(List.of(log1), PageRequest.of(0, 10), 1));

        User user = new User();
        user.setId(81L);
        user.setUsername("verify_staff");
        user.setFullName("Verify Staff");
        when(userRepository.findAllById(any())).thenReturn(List.of(user));

        PageResponse<AuditLogResponse> response = service.search(null, null, null, null, null, null, null, 0, 10);

        assertEquals("Verify Staff", response.items().get(0).actorUsername());
    }

    @Test
    void actions_returnsDistinctActionsFromRepository() {
        when(auditLogRepository.findDistinctActions())
                .thenReturn(List.of("AUTH_LOGIN_FAILED", "AUTH_LOGIN_SUCCESS"));

        assertEquals(List.of("AUTH_LOGIN_FAILED", "AUTH_LOGIN_SUCCESS"), service.actions());
    }

    @Test
    void search_passesTrimmedActorFilterToRepository() {
        AuditLog log1 = new AuditLog();
        log1.setId(106L);
        log1.setActorUserId(81L);
        log1.setActorName("Verify Staff");
        log1.setAction("FEES_COLLECTED");
        log1.setEntityType("FEE_PAYMENT");
        log1.setStatus("SUCCESS");

        when(auditLogRepository.searchAdvanced(
                eq(null), eq(null), eq(null), eq(null),
                eq(null), eq("Verify Staff"), eq(null), eq(null), any(PageRequest.class)
        )).thenReturn(new PageImpl<>(List.of(log1), PageRequest.of(0, 10), 1));
        when(userRepository.findAllById(any())).thenReturn(List.of());

        PageResponse<AuditLogResponse> response = service.search(
                null, null, null, null, null, "  Verify Staff  ", null, null, 0, 10);

        assertEquals("Verify Staff", response.items().get(0).actorUsername());
    }

    @Test
    void search_keepsStoredActorNameAfterUserIsDeleted() {
        AuditLog log1 = new AuditLog();
        log1.setId(103L);
        log1.setActorUserId(999L);
        log1.setActorName("Old Admin");
        log1.setAction("FEES_COLLECTED");
        log1.setEntityType("FEE_PAYMENT");
        log1.setStatus("SUCCESS");

        when(auditLogRepository.searchAdvanced(
                eq(null), eq(null), eq(null), eq(null),
                eq(null), eq(null), eq(null), eq(null), any(PageRequest.class)
        )).thenReturn(new PageImpl<>(List.of(log1), PageRequest.of(0, 10), 1));
        when(userRepository.findAllById(any())).thenReturn(List.of());

        PageResponse<AuditLogResponse> response = service.search(null, null, null, null, null, null, null, 0, 10);

        assertEquals("Old Admin", response.items().get(0).actorUsername());
    }

    @Test
    void search_usesUnknownActorWhenLegacyLogActorIsMissing() {
        AuditLog log1 = new AuditLog();
        log1.setId(104L);
        log1.setActorUserId(998L);
        log1.setAction("FEES_COLLECTED");
        log1.setEntityType("FEE_PAYMENT");
        log1.setStatus("SUCCESS");

        when(auditLogRepository.searchAdvanced(
                eq(null), eq(null), eq(null), eq(null),
                eq(null), eq(null), eq(null), eq(null), any(PageRequest.class)
        )).thenReturn(new PageImpl<>(List.of(log1), PageRequest.of(0, 10), 1));
        when(userRepository.findAllById(any())).thenReturn(List.of());

        PageResponse<AuditLogResponse> response = service.search(null, null, null, null, null, null, null, 0, 10);

        assertEquals(ActorNameResolver.UNKNOWN_ACTOR, response.items().get(0).actorUsername());
    }

    @Test
    void search_keepsNullActorForRealSystemActions() {
        AuditLog log1 = new AuditLog();
        log1.setId(105L);
        log1.setAction("SYSTEM_JOB");
        log1.setEntityType("SYSTEM");
        log1.setStatus("SUCCESS");

        when(auditLogRepository.searchAdvanced(
                eq(null), eq(null), eq(null), eq(null),
                eq(null), eq(null), eq(null), eq(null), any(PageRequest.class)
        )).thenReturn(new PageImpl<>(List.of(log1), PageRequest.of(0, 10), 1));
        when(userRepository.findAllById(any())).thenReturn(List.of());

        PageResponse<AuditLogResponse> response = service.search(null, null, null, null, null, null, null, 0, 10);

        assertNull(response.items().get(0).actorUsername());
    }
}
