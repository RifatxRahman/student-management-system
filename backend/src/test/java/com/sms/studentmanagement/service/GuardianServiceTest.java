package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.PeopleDtos.GuardianDetail;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianResponse;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianSendSmsRequest;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianSmsLogItem;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.entity.GuardianRelation;
import com.sms.studentmanagement.entity.NotificationLog;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.GuardianRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.NotificationLogRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GuardianServiceTest {

    @Test
    void searchesGuardiansWithChildrenAndSendsSms() {
        GuardianRepository guardianRepo = mock(GuardianRepository.class);
        StudentGuardianRepository sgRepo = mock(StudentGuardianRepository.class);
        EnrollmentRepository enRepo = mock(EnrollmentRepository.class);
        AcademicSessionRepository sessRepo = mock(AcademicSessionRepository.class);
        InvoiceRepository invRepo = mock(InvoiceRepository.class);
        NotificationLogRepository logRepo = mock(NotificationLogRepository.class);
        AuditService audit = mock(AuditService.class);

        Guardian g = new Guardian();
        g.setId(1L);
        g.setFullName("Md. Rahim");
        g.setPhone("01712345678");
        g.setOccupation("Business");

        Student st = new Student();
        st.setId(10L);
        st.setStudentCode("2026-0010");
        st.setFullName("Rahul");

        StudentGuardian link = new StudentGuardian();
        link.setGuardian(g);
        link.setStudent(st);
        link.setRelation(GuardianRelation.FATHER);
        link.setPrimaryContact(true);
        link.setEmergencyContact(true);

        when(guardianRepo.searchAdvanced(
                eq("Rahul"), eq(false), eq(null), eq(null), eq(null), eq(EnrollmentStatus.ACTIVE), any()))
                .thenReturn(List.of(g));
        when(guardianRepo.findById(1L)).thenReturn(Optional.of(g));
        when(sgRepo.findAllForGuardian(1L)).thenReturn(List.of(link));
        when(sessRepo.findByActiveTrue()).thenReturn(Optional.empty());
        when(invRepo.sumUnpaidDuesByStudentIds(List.of(10L)))
                .thenReturn(List.<Object[]>of(new Object[] {10L, new BigDecimal("500.00")}));
        when(logRepo.findRecentByGuardianId(eq(1L), any())).thenReturn(List.of());
        when(logRepo.saveAndFlush(any(NotificationLog.class))).thenAnswer(inv -> inv.getArgument(0));

        GuardianService service = new GuardianService(
                guardianRepo, sgRepo, enRepo, sessRepo, invRepo, logRepo, audit);

        List<GuardianResponse> found = service.search("Rahul", null, null, null);
        assertEquals(1, found.size());
        assertEquals(1, found.get(0).childrenCount());
        assertTrue(found.get(0).children().get(0).emergency());

        GuardianDetail detail = service.get(1L);
        assertEquals(new BigDecimal("500.00"), detail.children().get(0).outstandingDue());

        GuardianSmsLogItem sent = service.sendSms(1L, new GuardianSendSmsRequest("Test SMS", null));
        assertEquals("01712345678", sent.phone());
        assertEquals("PENDING", sent.status());
    }
}
