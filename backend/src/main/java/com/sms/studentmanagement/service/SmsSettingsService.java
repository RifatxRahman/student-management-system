package com.sms.studentmanagement.service;

import com.sms.studentmanagement.config.InstitutionProperties;
import com.sms.studentmanagement.config.SmsProperties;
import com.sms.studentmanagement.dto.SmsSettingsDtos.SmsSettingsRequest;
import com.sms.studentmanagement.dto.SmsSettingsDtos.SmsSettingsResponse;
import com.sms.studentmanagement.dto.SmsSettingsDtos.TestSendResponse;
import com.sms.studentmanagement.entity.SmsSetting;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.SmsSettingRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CUS-03: SMS সেটিংস DB-তে রাখে আর চলমান SmsProperties-এ বসিয়ে দেয়,
 * তাই টোকেন/প্রোভাইডার বদলালে server file ছুঁতে হয় না।
 *
 * <p>সীমা: `enabled` বদলালে কোন sender (আসল গেটওয়ে না ডেমো) চলবে সেটা startup-এ ঠিক হয়,
 * তাই enabled-এর পরিবর্তন পুরোপুরি কাজ করে restart-এর পরে।
 */
@Service
@RequiredArgsConstructor
public class SmsSettingsService {

    private static final long ROW_ID = 1L;

    private final SmsSettingRepository repository;
    private final SmsProperties properties;
    private final SecretCipher cipher;
    private final SmsSender smsSender;
    private final AuditService auditService;
    private final InstitutionProperties institutionProperties;

    @Transactional(readOnly = true)
    public SmsSettingsResponse get() {
        SmsSetting row = repository.findById(ROW_ID).orElse(null);
        String token = resolveToken(row);
        boolean configured = token != null && !token.isBlank();
        return new SmsSettingsResponse(
                row != null ? row.isEnabled() : properties.isEnabled(),
                row != null ? row.getProvider() : properties.getProvider(),
                row != null && row.getApiUrl() != null ? row.getApiUrl() : properties.getApiUrl(),
                row != null && row.getSenderId() != null ? row.getSenderId() : properties.getSenderId(),
                row != null ? row.getDefaultLanguage() : properties.getDefaultLanguage(),
                row != null ? row.getCostPerSms() : properties.getCostPerSms(),
                configured,
                configured ? maskToken(token) : "",
                smsSender.isDemo());
    }

    @Transactional
    public SmsSettingsResponse update(SmsSettingsRequest req) {
        SmsSetting row = repository.findById(ROW_ID).orElseGet(() -> {
            SmsSetting fresh = new SmsSetting();
            fresh.setId(ROW_ID);
            return fresh;
        });
        row.setEnabled(req.enabled());
        row.setProvider(req.provider().trim().toLowerCase(Locale.ROOT));
        row.setApiUrl(trimOrNull(req.apiUrl()));
        row.setSenderId(trimOrNull(req.senderId()));
        row.setDefaultLanguage(req.defaultLanguage() == null || req.defaultLanguage().isBlank()
                ? "BN" : req.defaultLanguage().trim().toUpperCase(Locale.ROOT));
        row.setCostPerSms(req.costPerSms().setScale(4, RoundingMode.HALF_UP));
        // খালি টোকেন মানে "পুরনো টোকেনই থাকুক"
        if (req.token() != null && !req.token().isBlank()) {
            row.setTokenEncrypted(cipher.encrypt(req.token().trim()));
        }
        row.setUpdatedAt(Instant.now());
        repository.save(row);

        // চলমান instance-এও বসিয়ে দিই, যাতে পরের SMS-এই নতুন মান লাগে
        applyToProperties(row);

        auditService.log("SMS_SETTINGS_UPDATED", "SYSTEM", ROW_ID,
                "provider=" + row.getProvider() + ", senderId=" + row.getSenderId()
                        + ", tokenChanged=" + (req.token() != null && !req.token().isBlank()));
        return get();
    }

    @Transactional(readOnly = true)
    public TestSendResponse testSend(String phone) {
        String digits = phone == null ? "" : phone.replaceAll("[^0-9]", "");
        if (digits.length() < 10 || digits.length() > 15) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "সঠিক মোবাইল নম্বর দিন");
        }
        String school = institutionProperties.getName();
        String message = "[" + school + "] পরীক্ষামূলক SMS — সেটিংস ঠিক আছে।";
        try {
            smsSender.send(phone.trim(), message);
        } catch (RuntimeException ex) {
            auditService.log("SMS_TEST_FAILED", "SYSTEM", ROW_ID, "phone=" + maskPhone(phone), "FAILED", 0L);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "টেস্ট SMS পাঠানো যায়নি: " + ex.getMessage());
        }
        boolean demo = smsSender.isDemo();
        auditService.log("SMS_TEST_SENT", "SYSTEM", ROW_ID, "phone=" + maskPhone(phone) + ", demo=" + demo);
        return new TestSendResponse(true, demo,
                demo ? "ডেমো মোডে পাঠানো হয়েছে (আসল SMS যায়নি, শুধু লগে লেখা হয়েছে)"
                        : "টেস্ট SMS পাঠানো হয়েছে");
    }

    private void applyToProperties(SmsSetting row) {
        properties.setEnabled(row.isEnabled());
        properties.setProvider(row.getProvider());
        if (row.getApiUrl() != null) {
            properties.setApiUrl(row.getApiUrl());
        }
        properties.setSenderId(row.getSenderId() != null ? row.getSenderId() : "");
        properties.setDefaultLanguage(row.getDefaultLanguage());
        properties.setCostPerSms(row.getCostPerSms());
        String token = resolveToken(row);
        properties.setToken(token != null ? token : "");
    }

    private String resolveToken(SmsSetting row) {
        if (row != null && row.getTokenEncrypted() != null && !row.getTokenEncrypted().isBlank()) {
            return cipher.decrypt(row.getTokenEncrypted());
        }
        return properties.getToken();
    }

    private static String maskToken(String token) {
        if (token.length() <= 4) {
            return "••••";
        }
        return "••••" + token.substring(token.length() - 4);
    }

    private static String maskPhone(String phone) {
        String digits = phone == null ? "" : phone.replaceAll("[^0-9]", "");
        if (digits.length() < 6) {
            return "***";
        }
        return digits.substring(0, 3) + "****" + digits.substring(digits.length() - 3);
    }

    private static String trimOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
