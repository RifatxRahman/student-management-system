package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.PageResponse;
import com.sms.studentmanagement.dto.PeopleDtos.AuditLogResponse;
import com.sms.studentmanagement.entity.AuditLog;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.repository.AuditLogRepository;
import com.sms.studentmanagement.repository.UserRepository;
import com.sms.studentmanagement.security.ClientIpResolver;
import com.sms.studentmanagement.security.HttpRequestContext;
import com.sms.studentmanagement.util.AuditMasker;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuditService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuditService.class);

    private final AuditLogRepository auditLogRepository;
    private final AuditLogWriter auditLogWriter;
    private final UserRepository userRepository;
    private final ClientIpResolver clientIpResolver;

    public void log(String action, String entityType, Long entityId, String details) {
        log(action, entityType, entityId, details, "SUCCESS", 0L);
    }

    /**
     * DB-01: audit row আলাদা transaction-এ লেখা হয় ({@link AuditLogWriter}), তাই ব্যবসার কাজ
     * rollback হলেও প্রমাণ থেকে যায়। আর লেখা ব্যর্থ হলে শুধু warn — caller-এর কাজ ভাঙে না।
     */
    public void log(String action, String entityType, Long entityId, String details, String status, long executionTimeMs) {
        Long actorUserId = currentUserId();
        logForActor(actorUserId, actorNameFor(actorUserId), action, entityType, entityId, details, status, executionTimeMs);
    }

    /**
     * Login-এর সময় SecurityContext-এ ব্যবহারকারী থাকে না, তাই actor সরাসরি দেওয়া হয়।
     * actorUserId না থাকলে actorName (যেমন ব্যর্থ লগইনে চেষ্টা করা username) সংরক্ষিত হয়।
     */
    public void logForActor(
            Long actorUserId,
            String actorName,
            String action,
            String entityType,
            Long entityId,
            String details,
            String status,
            long executionTimeMs) {
        AuditLog entry = new AuditLog();
        entry.setActorUserId(actorUserId);
        entry.setActorName(actorName == null || actorName.isBlank() ? null : truncate(actorName.trim(), 100));
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDetails(details == null ? null : truncate(AuditMasker.mask(details), 1000));
        entry.setIpAddress(clientIpResolver.currentIp());
        entry.setUserAgent(HttpRequestContext.getUserAgent());
        entry.setStatus(status != null ? status : "SUCCESS");
        entry.setExecutionTimeMs(executionTimeMs);
        try {
            auditLogWriter.write(entry);
        } catch (RuntimeException ex) {
            LOGGER.warn("audit write failed: action={} entity={}#{}", action, entityType, entityId, ex);
        }
    }

    @Transactional(readOnly = true)
    public List<String> actions() {
        return auditLogRepository.findDistinctActions();
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(String entityType, Long entityId, int page, int size) {
        return search(entityType, entityId, null, null, null, null, null, null, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(
            String entityType,
            Long entityId,
            String action,
            String status,
            Long actorUserId,
            Instant startDate,
            Instant endDate,
            int page,
            int size) {
        return search(entityType, entityId, action, status, actorUserId, null, startDate, endDate, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(
            String entityType,
            Long entityId,
            String action,
            String status,
            Long actorUserId,
            String actor,
            Instant startDate,
            Instant endDate,
            int page,
            int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<AuditLog> result = auditLogRepository.searchAdvanced(
                blankToNull(entityType),
                entityId,
                blankToNull(action),
                blankToNull(status),
                actorUserId,
                blankToNull(actor),
                startDate,
                endDate,
                PageRequest.of(Math.max(page, 0), safeSize));

        List<AuditLog> content = result.getContent();
        Set<Long> actorIds = new HashSet<>();
        for (int i = 0; i < content.size(); i++) {
            Long actorId = content.get(i).getActorUserId();
            if (actorId != null) {
                actorIds.add(actorId);
            }
        }

        Map<Long, String> names = new HashMap<>();
        List<User> users = userRepository.findAllById(actorIds);
        for (int i = 0; i < users.size(); i++) {
            User user = users.get(i);
            names.put(user.getId(), ActorNameResolver.displayName(user));
        }

        List<AuditLogResponse> items = new ArrayList<>();
        for (int i = 0; i < content.size(); i++) {
            AuditLog a = content.get(i);
            String actorName = a.getActorName();
            if (actorName == null || actorName.isBlank()) {
                if (a.getActorUserId() == null) {
                    actorName = null;
                } else {
                    actorName = names.getOrDefault(a.getActorUserId(), ActorNameResolver.UNKNOWN_ACTOR);
                }
            }
            items.add(AuditLogResponse.from(a, actorName));
        }

        return PageResponse.of(result, items);
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth) {
            return Long.valueOf(jwtAuth.getToken().getSubject());
        }
        return null;
    }

    private String actorNameFor(Long actorUserId) {
        if (actorUserId == null) {
            return null;
        }
        return userRepository.findById(actorUserId)
                .map(ActorNameResolver::displayName)
                .orElse(ActorNameResolver.UNKNOWN_ACTOR);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
