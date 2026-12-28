package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.config.InstitutionProperties;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListStudentRow;
import com.sms.studentmanagement.dto.FeeReminderDtos.FeeReminderRunResponse;
import com.sms.studentmanagement.dto.FeeReminderDtos.FeeReminderSettingsRequest;
import com.sms.studentmanagement.dto.FeeReminderDtos.FeeReminderSettingsResponse;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.FeeReminderSetting;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.entity.NotificationLog;
import com.sms.studentmanagement.entity.NotificationStatus;
import com.sms.studentmanagement.entity.NotificationType;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.FeeReminderSettingRepository;
import com.sms.studentmanagement.repository.NotificationLogRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class FeeReminderServiceTest {

    private static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");

    @Mock
    FeeReminderSettingRepository settingsRepository;

    @Mock
    DocumentPrintService printService;

    @Mock
    AcademicSessionRepository sessionRepository;

    @Mock
    SchoolClassRepository classRepository;

    @Mock
    StudentRepository studentRepository;

    @Mock
    StudentGuardianRepository studentGuardianRepository;

    @Mock
    NotificationLogRepository notificationLogRepository;

    @Mock
    SmsSender smsSender;

    @Mock
    AuditService auditService;

    FeeReminderService service;
    FeeReminderSetting row;

    @BeforeEach
    void setUp() {
        service = new FeeReminderService(
                settingsRepository,
                printService,
                sessionRepository,
                classRepository,
                studentRepository,
                studentGuardianRepository,
                notificationLogRepository,
                smsSender,
                auditService,
                new InstitutionProperties());

        row = new FeeReminderSetting();
        row.setId(1L);
        row.setEnabled(true);
        row.setSendDays("5,15");
        row.setMessage("প্রিয় অভিভাবক, {student_name} ({class_name}, রোল {roll_no})-এর বকেয়া ৳{due_amount} ({date}) — {school_name}");
    }

    private static DueListStudentRow dueRow(long studentId, String name, String amount) {
        return new DueListStudentRow(
                studentId, "S" + studentId, name, false, "0171234567" + studentId,
                "ক", (int) studentId, List.of(), BigDecimal.ZERO, new BigDecimal(amount));
    }

    private static DueListResponse dueResponse(String className, List<DueListStudentRow> rows) {
        return new DueListResponse(null, null, "২০২৬", className, "সব শাখা", "BN", "Morning",
                "২০২৬", rows, List.of(), BigDecimal.ZERO);
    }

    private static SchoolClass schoolClass(long id, boolean active) {
        SchoolClass c = new SchoolClass();
        c.setId(id);
        c.setName("শ্রেণি " + id);
        c.setActive(active);
        return c;
    }

    private static AcademicSession session() {
        AcademicSession s = new AcademicSession();
        s.setId(1L);
        s.setName("২০২৬");
        s.setActive(true);
        return s;
    }

    @Test
    void updateNormalizesDaysAndMessage() {
        when(settingsRepository.findById(1L)).thenReturn(Optional.of(row));

        FeeReminderSettingsResponse res = service.update(
                new FeeReminderSettingsRequest(true, List.of(15, 5, 15), "  নতুন লেখা  "));

        assertEquals("5,15", row.getSendDays());
        assertEquals("নতুন লেখা", row.getMessage());
        assertEquals(List.of(5, 15), res.sendDays());
        assertTrue(res.enabled());
        verify(settingsRepository).save(row);
        verify(auditService).log(eq("FEE_REMINDER_SETTINGS_UPDATED"), eq("SYSTEM"), eq(1L), anyString());
    }

    @Test
    void updateRejectsMoreThanTenDays() {
        when(settingsRepository.findById(1L)).thenReturn(Optional.of(row));

        ApiException ex = assertThrows(ApiException.class, () -> service.update(
                new FeeReminderSettingsRequest(true, List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11), "লেখা")));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(settingsRepository, never()).save(any());
    }

    @Test
    void runNowSendsToDueGuardiansAndSkipsAlreadyRemindedOrMissingGuardian() {
        when(settingsRepository.findById(1L)).thenReturn(Optional.of(row));
        when(sessionRepository.findByActiveTrue()).thenReturn(Optional.of(session()));
        when(classRepository.findAllByOrderByDisplayOrderAsc())
                .thenReturn(List.of(schoolClass(10L, true), schoolClass(11L, false)));
        when(printService.getDueList(eq(1L), eq(10L), isNull(), isNull(), eq(true), isNull(), isNull()))
                .thenReturn(dueResponse("পঞ্চম", List.of(
                        dueRow(1L, "রহিম", "500"),
                        dueRow(2L, "করিম", "300"),
                        dueRow(3L, "সালমা", "200"),
                        dueRow(4L, "জান্নাত", "0"))));
        when(notificationLogRepository.existsByStudentIdAndNotificationTypeAndEventDate(
                any(Long.class), eq(NotificationType.FEE_DUE), any(LocalDate.class)))
                .thenReturn(false);
        when(notificationLogRepository.existsByStudentIdAndNotificationTypeAndEventDate(
                eq(2L), eq(NotificationType.FEE_DUE), any(LocalDate.class)))
                .thenReturn(true);
        when(smsSender.isDemo()).thenReturn(false);
        // লুপের আগে একবার ডাকা হয়; এখানেই demo ঠিক হয়
        when(studentGuardianRepository.findAllWithGuardian(1L))
                .thenReturn(List.of(link("01711111111")));
        when(studentGuardianRepository.findAllWithGuardian(3L)).thenReturn(List.of());
        Student student = new Student();
        student.setId(1L);
        student.setFullName("রহিম");
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));

        FeeReminderRunResponse res = service.runNow();

        assertEquals(1, res.classes());
        assertEquals(3, res.total());
        assertEquals(1, res.sent());
        assertEquals(0, res.failed());
        assertEquals(2, res.skipped());

        ArgumentCaptor<NotificationLog> logCaptor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(notificationLogRepository).save(logCaptor.capture());
        NotificationLog saved = logCaptor.getValue();
        assertEquals(NotificationStatus.SENT, saved.getStatus());
        assertEquals(NotificationType.FEE_DUE, saved.getNotificationType());
        assertEquals("01711111111", saved.getPhone());
        assertTrue(saved.getMessage().contains("রহিম"));
        assertTrue(saved.getMessage().contains("পঞ্চম"));
        assertTrue(saved.getMessage().contains("500"));

        LocalDate today = LocalDate.now(DHAKA);
        assertNotNull(row.getLastRunAt());
        assertEquals(today, row.getLastRunDate());
        assertEquals(3, row.getLastTotal());
        assertEquals(1, row.getLastSent());
        assertEquals(2, row.getLastSkipped());
        assertEquals(Boolean.FALSE, row.getLastDemo());
        verify(auditService).log(eq("FEE_DUE_AUTO_REMINDER_RUN"), eq("INVOICE"), isNull(), anyString());
        // নিষ্ক্রিয় শ্রেণির জন্য তালিকা টানা হয় না
        verify(printService, never()).getDueList(eq(1L), eq(11L), isNull(), isNull(), eq(true), isNull(), isNull());
    }

    @Test
    void failedSmsIsLoggedAsFailedAndCounted() {
        when(settingsRepository.findById(1L)).thenReturn(Optional.of(row));
        when(sessionRepository.findByActiveTrue()).thenReturn(Optional.of(session()));
        when(classRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(schoolClass(10L, true)));
        when(printService.getDueList(eq(1L), eq(10L), isNull(), isNull(), eq(true), isNull(), isNull()))
                .thenReturn(dueResponse("পঞ্চম", List.of(dueRow(1L, "রহিম", "500"))));
        when(notificationLogRepository.existsByStudentIdAndNotificationTypeAndEventDate(
                any(Long.class), eq(NotificationType.FEE_DUE), any(LocalDate.class))).thenReturn(false);
        when(studentGuardianRepository.findAllWithGuardian(1L)).thenReturn(List.of(link("01711111111")));
        Student student = new Student();
        student.setId(1L);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(smsSender.isDemo()).thenReturn(true);
        org.mockito.Mockito.doThrow(new RuntimeException("gateway down"))
                .when(smsSender).send(anyString(), anyString());

        FeeReminderRunResponse res = service.runNow();

        assertEquals(1, res.failed());
        assertEquals(0, res.sent());
        assertTrue(res.demo());
        ArgumentCaptor<NotificationLog> logCaptor = ArgumentCaptor.forClass(NotificationLog.class);
        verify(notificationLogRepository).save(logCaptor.capture());
        assertEquals(NotificationStatus.FAILED, logCaptor.getValue().getStatus());
        assertTrue(logCaptor.getValue().getLastError().contains("gateway down"));
    }

    @Test
    void scheduledRunDoesNothingWhenDisabled() {
        row.setEnabled(false);
        when(settingsRepository.findById(1L)).thenReturn(Optional.of(row));

        assertNull(service.runScheduledIfDue());

        verify(printService, never()).getDueList(any(), any(), any(), any(), eq(true), any(), any());
    }

    @Test
    void scheduledRunDoesNothingOnOtherDay() {
        LocalDate today = LocalDate.now(DHAKA);
        int otherDay = today.getDayOfMonth() == 1 ? 2 : 1;
        row.setSendDays(String.valueOf(otherDay));
        when(settingsRepository.findById(1L)).thenReturn(Optional.of(row));

        assertNull(service.runScheduledIfDue());

        verify(printService, never()).getDueList(any(), any(), any(), any(), eq(true), any(), any());
    }

    @Test
    void scheduledRunSendsOncePerDayOnChosenDate() {
        LocalDate today = LocalDate.now(DHAKA);
        row.setSendDays(String.valueOf(today.getDayOfMonth()));
        when(settingsRepository.findById(1L)).thenReturn(Optional.of(row));
        when(sessionRepository.findByActiveTrue()).thenReturn(Optional.of(session()));
        when(classRepository.findAllByOrderByDisplayOrderAsc()).thenReturn(List.of(schoolClass(10L, false)));
        when(smsSender.isDemo()).thenReturn(false);

        FeeReminderRunResponse first = service.runScheduledIfDue();
        FeeReminderRunResponse second = service.runScheduledIfDue();

        assertNotNull(first);
        assertEquals(0, first.total());
        assertEquals(today, row.getLastRunDate());
        assertNull(second);
    }

    @Test
    void runNowFailsWhenNoActiveSession() {
        when(settingsRepository.findById(1L)).thenReturn(Optional.of(row));
        when(sessionRepository.findByActiveTrue()).thenReturn(Optional.empty());

        ApiException ex = assertThrows(ApiException.class, () -> service.runNow());

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    private static StudentGuardian link(String phone) {
        Guardian guardian = new Guardian();
        guardian.setFullName("অভিভাবক");
        guardian.setPhone(phone);
        StudentGuardian sg = new StudentGuardian();
        sg.setGuardian(guardian);
        return sg;
    }
}
