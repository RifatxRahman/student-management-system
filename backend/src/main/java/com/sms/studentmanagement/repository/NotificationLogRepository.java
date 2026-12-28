package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.NotificationLog;
import com.sms.studentmanagement.entity.NotificationStatus;
import com.sms.studentmanagement.entity.NotificationType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    boolean existsByStudentIdAndNotificationTypeAndEventDate(
            Long studentId, NotificationType notificationType, LocalDate eventDate);

    List<NotificationLog> findByStatusOrderByIdAsc(NotificationStatus status, Pageable pageable);

    @Query("""
            select n from NotificationLog n
            where n.status = :status and n.attempts < :maxAttempts
            order by n.id asc
            """)
    List<NotificationLog> findRetryableFailed(
            @Param("status") NotificationStatus status,
            @Param("maxAttempts") int maxAttempts,
            Pageable pageable);

    long deleteByStudentIdAndNotificationTypeAndEventDateAndStatusIn(
            Long studentId, NotificationType notificationType, LocalDate eventDate,
            Collection<NotificationStatus> statuses);

    @Query(value = """
            select n from NotificationLog n
            left join fetch n.student
            left join fetch n.guardian
            where (:status is null or n.status = :status)
            order by n.id desc
            """,
            countQuery = """
            select count(n) from NotificationLog n
            where (:status is null or n.status = :status)
            """)
    Page<NotificationLog> search(@Param("status") NotificationStatus status, Pageable pageable);

    @Query("""
            select n from NotificationLog n
            left join fetch n.student
            where n.guardian.id = :guardianId
            order by n.id desc
            """)
    List<NotificationLog> findRecentByGuardianId(@Param("guardianId") Long guardianId, Pageable pageable);

    /** SMS খরচ ও ডেলিভারি ড্যাশবোর্ড: অবস্থা অনুযায়ী বার্তা ও SMS পার্টের সংখ্যা। */
    @Query("""
            select n.status as status, count(n) as count, coalesce(sum(n.smsParts), 0) as parts
            from NotificationLog n
            where n.createdAt >= :from
            group by n.status
            """)
    List<StatusSummary> summarizeByStatus(@Param("from") java.time.Instant from);

    @Query("""
            select n.notificationType as type, count(n) as count, coalesce(sum(n.smsParts), 0) as parts
            from NotificationLog n
            where n.createdAt >= :from
            group by n.notificationType
            """)
    List<TypeSummary> summarizeByType(@Param("from") java.time.Instant from);

    interface StatusSummary {
        NotificationStatus getStatus();
        long getCount();
        long getParts();
    }

    interface TypeSummary {
        NotificationType getType();
        long getCount();
        long getParts();
    }
}