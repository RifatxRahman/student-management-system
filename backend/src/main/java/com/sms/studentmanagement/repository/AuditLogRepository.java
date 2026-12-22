package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.AuditLog;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
            select a from AuditLog a
            where (:entityType is null or a.entityType = :entityType)
              and (:entityId is null or a.entityId = :entityId)
            order by a.createdAt desc, a.id desc
            """)
    Page<AuditLog> search(
            @Param("entityType") String entityType,
            @Param("entityId") Long entityId,
            Pageable pageable);

    @Query("""
            select a from AuditLog a
            where (:entityType is null or a.entityType = :entityType)
              and (:entityId is null or a.entityId = :entityId)
              and (:action is null or a.action = :action)
              and (:status is null or a.status = :status)
              and (:actorUserId is null or a.actorUserId = :actorUserId)
              and (:actorName is null
                   or lower(a.actorName) like lower(concat('%', :actorName, '%'))
                   or cast(a.actorUserId as string) = :actorName
                   or exists (
                       select 1 from User u
                       where u.id = a.actorUserId
                         and (lower(u.fullName) like lower(concat('%', :actorName, '%'))
                              or lower(u.username) like lower(concat('%', :actorName, '%')))
                   ))
              and (:startDate is null or a.createdAt >= :startDate)
              and (:endDate is null or a.createdAt <= :endDate)
            order by a.createdAt desc, a.id desc
            """)
    Page<AuditLog> searchAdvanced(
            @Param("entityType") String entityType,
            @Param("entityId") Long entityId,
            @Param("action") String action,
            @Param("status") String status,
            @Param("actorUserId") Long actorUserId,
            @Param("actorName") String actorName,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate,
            Pageable pageable);

    @Query("""
            select a from AuditLog a
            where (:entityType is null or a.entityType = :entityType)
              and (:entityId is null or a.entityId = :entityId)
              and (:action is null or a.action = :action)
              and (:status is null or a.status = :status)
              and (:actorUserId is null or a.actorUserId = :actorUserId)
              and (:actorName is null
                   or lower(a.actorName) like lower(concat('%', :actorName, '%'))
                   or cast(a.actorUserId as string) = :actorName
                   or exists (
                       select 1 from User u
                       where u.id = a.actorUserId
                         and (lower(u.fullName) like lower(concat('%', :actorName, '%'))
                              or lower(u.username) like lower(concat('%', :actorName, '%')))
                   ))
              and (:startDate is null or a.createdAt >= :startDate)
              and (:endDate is null or a.createdAt <= :endDate)
            order by a.createdAt desc, a.id desc
            """)
    List<AuditLog> searchAll(
            @Param("entityType") String entityType,
            @Param("entityId") Long entityId,
            @Param("action") String action,
            @Param("status") String status,
            @Param("actorUserId") Long actorUserId,
            @Param("actorName") String actorName,
            @Param("startDate") Instant startDate,
            @Param("endDate") Instant endDate);

    @Query("select distinct a.action from AuditLog a order by a.action")
    List<String> findDistinctActions();

    /** প্রতিটি ব্যবহারকারীর শেষ সফল লগইনের সময় (Users পাতায় দেখানোর জন্য)। */
    @Query("""
            select a.actorUserId as actorUserId, max(a.createdAt) as lastLoginAt
            from AuditLog a
            where a.action = 'AUTH_LOGIN_SUCCESS' and a.actorUserId in :actorIds
            group by a.actorUserId
            """)
    List<ActorLastLogin> findLastLogins(@Param("actorIds") Collection<Long> actorIds);

    interface ActorLastLogin {
        Long getActorUserId();

        Instant getLastLoginAt();
    }

    List<AuditLog> findTop5ByOrderByCreatedAtDesc();

    List<AuditLog> findTop5ByActorUserIdOrderByCreatedAtDesc(Long actorUserId);
}
