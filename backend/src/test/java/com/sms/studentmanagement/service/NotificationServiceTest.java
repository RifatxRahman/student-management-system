package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.config.InstitutionProperties;
import com.sms.studentmanagement.config.SmsProperties;
import com.sms.studentmanagement.dto.NotificationDtos.DispatchResult;
import com.sms.studentmanagement.entity.FeePayment;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.entity.NotificationLog;
import com.sms.studentmanagement.entity.NotificationStatus;
import com.sms.studentmanagement.entity.NotificationTemplate;
import com.sms.studentmanagement.entity.NotificationType;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.NotificationLogRepository;
import com.sms.studentmanagement.repository.NotificationTemplateRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotificationServiceTest {

    @Mock
    NotificationLogRepository repository;

    @Mock
    StudentGuardianRepository studentGuardianRepository;

    @Mock
    SmsSender smsSender;

    @Mock
    AuditService auditService;

    @Mock
    NotificationTemplateRepository templateRepository;

    @Mock
    EnrollmentRepository enrollmentRepository;

    @Mock
    ApplicationEventPublisher events;

    SmsProperties smsProperties = new SmsProperties();
    InstitutionProperties institutionProperties = new InstitutionProperties();

    NotificationService service;

    final LocalDate date = LocalDate.of(2026, 11, 2);

    @BeforeEach
    void setUp() {
        institutionProperties.setName("আদর্শ উচ্চ বিদ্যালয়");
        service = new NotificationService(
                repository, studentGuardianRepository, smsSender, events, auditService,
                smsProperties, institutionProperties, templateRepository, enrollmentRepository);
    }

    private Student student() {
        Student s = new Student();
        s.setId(100L);
        s.setStudentCode("2026-00001");
        s.setFullName("Rahim Uddin");
        return s;
    }

    private Guardian guardian() {
        Guardian g = new Guardian();
        g.setId(7L);
        g.setFullName("Karim Uddin");
        g.setPhone("01712345678");
        return g;
    }

    private NotificationLog log(NotificationStatus status) {
        NotificationLog n = new NotificationLog();
        n.setId(1L);
        n.setStudent(student());
        n.setGuardian(guardian());
        n.setNotificationType(NotificationType.ABSENCE);
        n.setEventDate(date);
        n.setPhone("01712345678");
        n.setMessage("test message");
        n.setStatus(status);
        return n;
    }

    @Test
    void absenceIsQueuedAsPendingForPrimaryGuardian() {
        Student s = student();
        StudentGuardian link = new StudentGuardian();
        link.setStudent(s);
        link.setGuardian(guardian());
        link.setPrimaryContact(true);
        when(studentGuardianRepository.findAllWithGuardian(100L)).thenReturn(List.of(link));

        service.queueAbsence(s, date);

        ArgumentCaptor<NotificationLog> captor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(repository).save(captor.capture());
        NotificationLog saved = captor.getValue();
        assertEquals(NotificationStatus.PENDING, saved.getStatus());
        assertEquals("01712345678", saved.getPhone());
        assertEquals(0, saved.getAttempts());
        assertEquals(date, saved.getEventDate());
        assertTrue(saved.getMessage().contains("Rahim Uddin"));
    }

    @Test
    void sameStudentSameDayIsNotQueuedTwice() {
        when(repository.existsByStudentIdAndNotificationTypeAndEventDate(100L, NotificationType.ABSENCE, date))
                .thenReturn(true);

        service.queueAbsence(student(), date);

        verify(repository, never()).save(any());
    }

    @Test
    void studentWithoutGuardianQueuesNothing() {
        when(studentGuardianRepository.findAllWithGuardian(100L)).thenReturn(List.of());

        service.queueAbsence(student(), date);

        verify(repository, never()).save(any());
    }

    @Test
    void cancelOnlyTouchesUnsentMessages() {
        service.cancelUnsentAbsence(100L, date);

        verify(repository).deleteByStudentIdAndNotificationTypeAndEventDateAndStatusIn(
                100L, NotificationType.ABSENCE, date,
                List.of(NotificationStatus.PENDING, NotificationStatus.FAILED));
    }

    @Test
    void paymentReceiptIsQueuedWithoutCallingGateway() {
        Student s = student();
        StudentGuardian link = new StudentGuardian();
        link.setStudent(s);
        link.setGuardian(guardian());
        when(studentGuardianRepository.findAllWithGuardian(100L)).thenReturn(List.of(link));
        when(repository.save(any(NotificationLog.class))).thenAnswer(inv -> {
            NotificationLog n = inv.getArgument(0);
            n.setId(9L);
            return n;
        });

        FeePayment payment = new FeePayment();
        payment.setAmount(new BigDecimal("1200.00"));
        payment.setReceiptNumber("RCP-202612-0009");

        service.sendPaymentReceiptSms(s, payment, new BigDecimal("300.00"));

        // PERF-01: transaction-এর ভেতরে gateway কল হবে না
        verify(smsSender, never()).send(anyString(), anyString());
        ArgumentCaptor<NotificationLog> captor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(repository).save(captor.capture());
        NotificationLog row = captor.getValue();
        assertEquals(NotificationStatus.PENDING, row.getStatus());
        assertEquals(0, row.getAttempts());
        assertTrue(row.getMessage().contains("RCP-202612-0009"));
        verify(events).publishEvent(new PaymentReceiptQueued(9L));
    }

    @Test
    void commitListenerSendsPendingRowOnce() {
        NotificationLog n = log(NotificationStatus.PENDING);
        when(repository.findById(1L)).thenReturn(Optional.of(n));

        service.onPaymentReceiptQueued(new PaymentReceiptQueued(1L));

        assertEquals(NotificationStatus.SENT, n.getStatus());
        assertEquals(1, n.getAttempts());
        assertNotNull(n.getSentAt());
        verify(smsSender).send("01712345678", "test message");
        verify(repository).save(n);
    }

    @Test
    void commitListenerMarksFailedWhenGatewayFails() {
        NotificationLog n = log(NotificationStatus.PENDING);
        when(repository.findById(1L)).thenReturn(Optional.of(n));
        doThrow(new RuntimeException("Gateway down")).when(smsSender).send(anyString(), anyString());

        service.onPaymentReceiptQueued(new PaymentReceiptQueued(1L));

        assertEquals(NotificationStatus.FAILED, n.getStatus());
        assertEquals("Gateway down", n.getLastError());
    }

    @Test
    void commitListenerSkipsRowThatIsNotPending() {
        NotificationLog n = log(NotificationStatus.SENT);
        when(repository.findById(1L)).thenReturn(Optional.of(n));

        service.onPaymentReceiptQueued(new PaymentReceiptQueued(1L));

        verify(smsSender, never()).send(anyString(), anyString());
        verify(repository, never()).save(any());
    }

    @Test
    void successfulDispatchMarksSent() {
        NotificationLog n = log(NotificationStatus.PENDING);
        when(repository.findByStatusOrderByIdAsc(eq(NotificationStatus.PENDING), any(Pageable.class)))
                .thenReturn(List.of(n));

        DispatchResult result = service.dispatchPending();

        assertEquals(1, result.sent());
        assertEquals(0, result.failed());
        assertEquals(NotificationStatus.SENT, n.getStatus());
        assertEquals(1, n.getAttempts());
        assertNotNull(n.getSentAt());
        verify(repository).save(n);
    }

    @Test
    void failedDispatchMarksFailedWithReason() {
        NotificationLog n = log(NotificationStatus.PENDING);
        when(repository.findByStatusOrderByIdAsc(eq(NotificationStatus.PENDING), any(Pageable.class)))
                .thenReturn(List.of(n));
        doThrow(new RuntimeException("Gateway down")).when(smsSender).send(anyString(), anyString());

        DispatchResult result = service.dispatchPending();

        assertEquals(0, result.sent());
        assertEquals(1, result.failed());
        assertEquals(NotificationStatus.FAILED, n.getStatus());
        assertEquals("Gateway down", n.getLastError());
        assertEquals(1, n.getAttempts());
    }

    @Test
    void failedMessageCanBeRetried() {
        NotificationLog n = log(NotificationStatus.FAILED);
        when(repository.findById(1L)).thenReturn(Optional.of(n));

        service.retry(1L);

        assertEquals(NotificationStatus.PENDING, n.getStatus());
    }

    @Test
    void sentMessageCannotBeRetried() {
        NotificationLog n = log(NotificationStatus.SENT);
        when(repository.findById(1L)).thenReturn(Optional.of(n));

        assertThrows(ApiException.class, () -> service.retry(1L));
        assertEquals(NotificationStatus.SENT, n.getStatus());
    }

    @Test
    void notificationResponseFrom_withNullGuardian_doesNotThrowNpe() {
        NotificationLog n = new NotificationLog();
        n.setId(10L);
        n.setStudent(null);
        n.setGuardian(null);
        n.setPhone("01700000000");
        n.setMessage("Test message");
        n.setLanguage("BN");
        n.setSmsParts(1);
        n.setNotificationType(NotificationType.ANNOUNCEMENT);
        n.setEventDate(LocalDate.now());
        n.setStatus(NotificationStatus.PENDING);
        n.setAttempts(0);

        var response = com.sms.studentmanagement.dto.NotificationDtos.NotificationResponse.from(n);

        assertNotNull(response);
        assertEquals(10L, response.id());
        org.junit.jupiter.api.Assertions.assertNull(response.guardianId());
        org.junit.jupiter.api.Assertions.assertNull(response.studentId());
        assertEquals("01700000000", response.phone());
        assertEquals(NotificationType.ANNOUNCEMENT, response.type());
    }

    /** CUS-01: টেমপ্লেট থাকলে absence SMS-এ সেটার body ব্যবহার হয়। */
    @Test
    void absenceMessageUsesTemplateWhenPresent() {
        Student s = student();
        StudentGuardian link = new StudentGuardian();
        link.setStudent(s);
        link.setGuardian(guardian());
        when(studentGuardianRepository.findAllWithGuardian(100L)).thenReturn(List.of(link));
        NotificationTemplate template = new NotificationTemplate();
        template.setCode("ABSENCE_ALERT_BN");
        template.setActive(true);
        template.setTemplateBody("টেমপ্লেট বার্তা: {student_name} ({student_code}) — {date}");
        when(templateRepository.findByCode("ABSENCE_ALERT_BN")).thenReturn(Optional.of(template));

        service.queueAbsence(s, date);

        ArgumentCaptor<NotificationLog> captor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(repository).save(captor.capture());
        assertEquals("টেমপ্লেট বার্তা: Rahim Uddin (2026-00001) — " + date, captor.getValue().getMessage());
    }

    /** CUS-01: টেমপ্লেট নিষ্ক্রিয় হলে আগের কোডে লেখা বার্তাই যায়। */
    @Test
    void inactiveTemplateFallsBackToDefaultMessage() {
        Student s = student();
        StudentGuardian link = new StudentGuardian();
        link.setStudent(s);
        link.setGuardian(guardian());
        when(studentGuardianRepository.findAllWithGuardian(100L)).thenReturn(List.of(link));
        NotificationTemplate template = new NotificationTemplate();
        template.setCode("ABSENCE_ALERT_BN");
        template.setActive(false);
        template.setTemplateBody("ব্যবহার হবে না {student_name}");
        when(templateRepository.findByCode("ABSENCE_ALERT_BN")).thenReturn(Optional.of(template));

        service.queueAbsence(s, date);

        ArgumentCaptor<NotificationLog> captor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(repository).save(captor.capture());
        assertTrue(captor.getValue().getMessage().contains("অনুপস্থিত"));
    }
}