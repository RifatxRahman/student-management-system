package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildAttendanceResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildFeesResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalMeResponse;
import com.sms.studentmanagement.entity.Attendance;
import com.sms.studentmanagement.entity.AttendanceStatus;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.entity.GuardianRelation;
import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.entity.InvoiceStatus;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.AttendanceRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.GuardianRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.ScrollingNoticeRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ParentPortalServiceTest {

    @Test
    void scopesDataStrictlyToLinkedChildren() {
        GuardianRepository guardianRepo = mock(GuardianRepository.class);
        StudentGuardianRepository sgRepo = mock(StudentGuardianRepository.class);
        EnrollmentRepository enRepo = mock(EnrollmentRepository.class);
        AcademicSessionRepository sessRepo = mock(AcademicSessionRepository.class);
        AttendanceRepository attRepo = mock(AttendanceRepository.class);
        InvoiceRepository invRepo = mock(InvoiceRepository.class);
        StudentResultService resultService = mock(StudentResultService.class);
        ScrollingNoticeRepository noticeRepo = mock(ScrollingNoticeRepository.class);

        Guardian guardian = new Guardian();
        guardian.setId(5L);
        guardian.setFullName("কামাল উদ্দিন");
        guardian.setPhone("01711111111");

        Student child = new Student();
        child.setId(20L);
        child.setStudentCode("2026-0020");
        child.setFullName("তানভীর আহমেদ");

        StudentGuardian link = new StudentGuardian();
        link.setGuardian(guardian);
        link.setStudent(child);
        link.setRelation(GuardianRelation.FATHER);
        link.setPrimaryContact(true);
        link.setEmergencyContact(true);

        AcademicSession sess = new AcademicSession();
        sess.setId(1L);
        sess.setName("২০২৬");
        SchoolClass cls = new SchoolClass();
        cls.setName("ষষ্ঠ শ্রেণি");
        Section sec = new Section();
        sec.setName("ক");

        Enrollment en = new Enrollment();
        en.setId(30L);
        en.setStudent(child);
        en.setSession(sess);
        en.setSchoolClass(cls);
        en.setSection(sec);
        en.setRollNumber(4);

        Attendance att = new Attendance();
        att.setAttendanceDate(LocalDate.of(2026, 12, 1));
        att.setStatus(AttendanceStatus.PRESENT);

        Invoice inv = new Invoice();
        inv.setId(40L);
        inv.setInvoiceNumber("INV-2026-001");
        inv.setTitle("মাসিক বেতন");
        inv.setBillingMonth("2026-12");
        inv.setIssueDate(LocalDate.of(2026, 12, 1));
        inv.setDueDate(LocalDate.of(2026, 12, 10));
        inv.setNetAmount(new BigDecimal("1000.00"));
        inv.setPaidAmount(new BigDecimal("400.00"));
        inv.setDueAmount(new BigDecimal("600.00"));
        inv.setStatus(InvoiceStatus.PARTIAL);

        when(guardianRepo.findByUserId(100L)).thenReturn(Optional.of(guardian));
        when(sgRepo.findAllForGuardian(5L)).thenReturn(List.of(link));
        when(sessRepo.findByActiveTrue()).thenReturn(Optional.of(sess));
        when(enRepo.findForStudents(List.of(20L), 1L, EnrollmentStatus.ACTIVE))
                .thenReturn(List.of(en));
        when(invRepo.sumUnpaidDuesByStudentIds(List.of(20L)))
                .thenReturn(List.<Object[]>of(new Object[] {20L, new BigDecimal("600.00")}));
        when(attRepo.findByEnrollmentAndRange(eq(30L), any(), any())).thenReturn(List.of(att));
        when(noticeRepo.findActiveNotices(any())).thenReturn(List.of());
        when(invRepo.findByStudentId(20L)).thenReturn(List.of(inv));

        ParentPortalService service = new ParentPortalService(
                guardianRepo, sgRepo, enRepo, sessRepo, attRepo, invRepo, resultService, noticeRepo,
                mock(ExamRoutineService.class));

        PortalMeResponse me = service.getMe(100L);
        assertEquals(1, me.children().size());
        assertEquals(new BigDecimal("600.00"), me.children().get(0).outstandingDue());

        PortalChildAttendanceResponse attResp = service.getChildAttendance(100L, 20L, "2026-12");
        assertEquals(1, attResp.present());
        assertEquals(100.0, attResp.percentage());

        PortalChildFeesResponse feesResp = service.getChildFees(100L, 20L);
        assertEquals(new BigDecimal("600.00"), feesResp.totalDue());

        ApiException forbidden = assertThrows(ApiException.class,
                () -> service.getChildFees(100L, 999L));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatus());
    }
}
