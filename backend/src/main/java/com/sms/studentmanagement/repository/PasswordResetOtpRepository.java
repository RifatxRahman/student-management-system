package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.PasswordResetOtp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordResetOtpRepository extends JpaRepository<PasswordResetOtp, Long> {

    Optional<PasswordResetOtp> findTopByUserIdAndConsumedAtIsNullOrderByCreatedAtDesc(Long userId);

    Optional<PasswordResetOtp> findTopByUserIdOrderByCreatedAtDesc(Long userId);

    List<PasswordResetOtp> findByUserIdAndConsumedAtIsNull(Long userId);

    long countByUserIdAndCreatedAtAfter(Long userId, Instant since);
}
