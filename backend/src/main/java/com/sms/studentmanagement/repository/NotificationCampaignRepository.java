package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.CampaignStatus;
import com.sms.studentmanagement.entity.NotificationCampaign;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationCampaignRepository extends JpaRepository<NotificationCampaign, Long> {

    @Query("SELECT c FROM NotificationCampaign c LEFT JOIN FETCH c.targetClass LEFT JOIN FETCH c.targetSection ORDER BY c.id DESC")
    List<NotificationCampaign> findAllWithDetails();

    @Query("SELECT c FROM NotificationCampaign c LEFT JOIN FETCH c.targetClass LEFT JOIN FETCH c.targetSection WHERE c.id = :id")
    Optional<NotificationCampaign> findByIdWithDetails(@Param("id") Long id);

    /** শিডিউলার ও বাতিলের সময় একই ক্যাম্পেইনে দুই কাজ একসাথে আটকাতে row lock। */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM NotificationCampaign c WHERE c.id = :id")
    Optional<NotificationCampaign> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT c.id FROM NotificationCampaign c WHERE c.status = :status AND c.scheduledAt <= :now ORDER BY c.id ASC")
    List<Long> findDueIds(@Param("status") CampaignStatus status, @Param("now") LocalDateTime now);
}
