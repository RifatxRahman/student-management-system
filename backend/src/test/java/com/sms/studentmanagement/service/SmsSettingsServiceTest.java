package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.config.InstitutionProperties;
import com.sms.studentmanagement.config.SmsProperties;
import com.sms.studentmanagement.dto.SmsSettingsDtos.SmsSettingsRequest;
import com.sms.studentmanagement.dto.SmsSettingsDtos.SmsSettingsResponse;
import com.sms.studentmanagement.dto.SmsSettingsDtos.TestSendResponse;
import com.sms.studentmanagement.entity.SmsSetting;
import com.sms.studentmanagement.repository.SmsSettingRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** CUS-03: SMS সেটিংস — টোকেন কখনো plain ফেরে না, খালি টোকেনে পুরনো টোকেন থাকে। */
class SmsSettingsServiceTest {

    SmsSettingRepository repository;
    SecretCipher cipher;
    SmsSender smsSender;
    AuditService auditService;
    SmsProperties properties;
    InstitutionProperties institutionProperties;
    SmsSettingsService service;

    @BeforeEach
    void setUp() {
        repository = mock(SmsSettingRepository.class);
        cipher = mock(SecretCipher.class);
        smsSender = mock(SmsSender.class);
        auditService = mock(AuditService.class);
        properties = new SmsProperties();
        institutionProperties = new InstitutionProperties();
        institutionProperties.setName("আদর্শ উচ্চ বিদ্যালয়");
        when(cipher.encrypt(any())).thenAnswer(inv -> "ENC(" + inv.getArgument(0) + ")");
        when(cipher.decrypt(any())).thenAnswer(inv -> {
            String stored = inv.getArgument(0);
            return stored.startsWith("ENC(") ? stored.substring(4, stored.length() - 1) : stored;
        });
        service = new SmsSettingsService(repository, properties, cipher, smsSender, auditService, institutionProperties);
    }

    private SmsSetting row() {
        SmsSetting row = new SmsSetting();
        row.setId(1L);
        row.setEnabled(true);
        row.setProvider("greenweb");
        row.setApiUrl("http://api.greenweb.com.bd/api.php");
        row.setSenderId("SCHOOL");
        row.setDefaultLanguage("BN");
        row.setCostPerSms(new BigDecimal("0.2500"));
        row.setTokenEncrypted("ENC(super-secret-token-1234)");
        return row;
    }

    @Test
    void getNeverReturnsPlainToken() {
        when(repository.findById(1L)).thenReturn(Optional.of(row()));

        SmsSettingsResponse res = service.get();

        assertTrue(res.tokenConfigured());
        assertEquals("••••1234", res.tokenHint());
        assertFalse(res.toString().contains("super-secret"), "response-এ plain টোকেন থাকা যাবে না");
    }

    @Test
    void blankTokenKeepsOldTokenAndNewTokenIsEncrypted() {
        SmsSetting existing = row();
        when(repository.findById(1L)).thenReturn(Optional.of(existing));

        service.update(new SmsSettingsRequest(
                true, "GreenWeb", "http://api.greenweb.com.bd/api.php", "   ", "SCHOOL", "BN", new BigDecimal("0.30")));

        ArgumentCaptor<SmsSetting> saved = ArgumentCaptor.forClass(SmsSetting.class);
        verify(repository, org.mockito.Mockito.atLeastOnce()).save(saved.capture());
        assertEquals("ENC(super-secret-token-1234)", saved.getValue().getTokenEncrypted());
        assertEquals(new BigDecimal("0.3000"), saved.getValue().getCostPerSms());
        assertEquals("greenweb", saved.getValue().getProvider());
        // audit-এ টোকেনের কথা নেই
        verify(auditService).log(eq("SMS_SETTINGS_UPDATED"), eq("SYSTEM"), anyLong(), any());

        service.update(new SmsSettingsRequest(
                true, "bulksmsbd", null, "new-token-9999", "MYSHOP", "EN", BigDecimal.ONE));

        assertEquals("ENC(new-token-9999)", existing.getTokenEncrypted());
        assertEquals("new-token-9999", properties.getToken(), "চলমান properties-এও নতুন টোকেন বসে");
    }

    @Test
    void testSendReportsDemoMode() {
        when(smsSender.isDemo()).thenReturn(true);

        TestSendResponse res = service.testSend("01712345678");

        assertTrue(res.ok());
        assertTrue(res.demo());
        verify(smsSender).send(eq("01712345678"), any());
    }
}
