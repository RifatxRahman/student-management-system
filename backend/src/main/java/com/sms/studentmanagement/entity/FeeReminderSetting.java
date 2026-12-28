package com.sms.studentmanagement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** বকেয়া ফি অটো রিমাইন্ডারের সেটিংস — একটাই সারি (id = 1)। */
@Entity
@Table(name = "fee_reminder_settings")
@Getter
@Setter
@NoArgsConstructor
public class FeeReminderSetting {

    @Id
    private Long id;

    @Column(nullable = false)
    private boolean enabled;

    /** মাসের কোন কোন তারিখে SMS যাবে (কমা দিয়ে, যেমন 5,15)। */
    @Column(name = "send_days", nullable = false, length = 100)
    private String sendDays = "5,15";

    @Column(nullable = false, length = 500)
    private String message;

    @Column(name = "last_run_at")
    private Instant lastRunAt;

    @Column(name = "last_run_date")
    private LocalDate lastRunDate;

    @Column(name = "last_total")
    private Integer lastTotal;

    @Column(name = "last_sent")
    private Integer lastSent;

    @Column(name = "last_failed")
    private Integer lastFailed;

    @Column(name = "last_skipped")
    private Integer lastSkipped;

    @Column(name = "last_demo")
    private Boolean lastDemo;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}
