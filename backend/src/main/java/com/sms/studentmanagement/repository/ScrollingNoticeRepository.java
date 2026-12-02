package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.ScrollingNotice;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ScrollingNoticeRepository extends JpaRepository<ScrollingNotice, Long> {

    @Query("""
        SELECT n FROM ScrollingNotice n
        WHERE n.active = true
          AND (n.expiresAt IS NULL OR n.expiresAt >= :today)
        ORDER BY n.priority DESC, n.id DESC
    """)
    List<ScrollingNotice> findActiveNotices(@Param("today") LocalDate today);

    List<ScrollingNotice> findAllByOrderByPriorityDescIdDesc();
}
