package com.sms.studentmanagement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** CUS-03: SMS গেটওয়ের সেটিংস — একটি সারি (id = 1)। টোকেন encrypted অবস্থায় থাকে। */
@Entity
@Table(name = "sms_settings")
@Getter
@Setter
@NoArgsConstructor
public class SmsSetting {

    @Id
    private Long id;

    @Column(nullable = false)
    private boolean enabled;

    @Column(nullable = false, length = 40)
    private String provider = "greenweb";

    @Column(name = "api_url", length = 255)
    private String apiUrl;

    @Column(name = "token_encrypted", length = 1024)
    private String tokenEncrypted;

    @Column(name = "sender_id", length = 60)
    private String senderId;

    @Column(name = "default_language", nullable = false, length = 8)
    private String defaultLanguage = "BN";

    @Column(name = "cost_per_sms", nullable = false, precision = 8, scale = 4)
    private BigDecimal costPerSms = new BigDecimal("0.25");

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();
}
