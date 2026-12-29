package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildAttendanceResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildFeesResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildResultsResponse;
import com.sms.studentmanagement.dto.StudentPortalDtos.StudentPortalMeResponse;
import com.sms.studentmanagement.entity.AcademicSession;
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
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.AttendanceRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.ScrollingNoticeRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.TimetableRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class StudentPortalServiceTest {

    StudentRepository studentRepository;
    StudentGuardianRepository studentGuardianRepository;
    EnrollmentRepository enrollmentRepository;
    AcademicSessionRepository sessionRepository;
    AttendanceRepository attendanceRepository;
    InvoiceRepository invoiceRepository;
    StudentResultService studentResultService;
    ScrollingNoticeRepository scrollingNoticeRepository;
    TimetableRepository timetableRepository;
    ExamRoutineService examRoutineService;
    StudentPortalService service;

    Student student;
    Enrollment enrollment;

    @BeforeEach
    void setUp() {
        studentRepository = mock(StudentRepository.class);
        studentGuardianRepository = mock(StudentGuardianRepository.class);
        enrollmentRepository = mock(EnrollmentRepository.class);
        sessionRepository = mock(AcademicSessionRepository.class);
        attendanceRepository = mock(AttendanceRepository.class);
        invoiceRepository = mock(InvoiceRepository.class);
        studentResultService = mock(StudentResultService.class);
        scrollingNoticeRepository = mock(ScrollingNoticeRepository.class);
        timetableRepository = mock(TimetableRepository.class);
        examRoutineService = mock(ExamRoutineService.class);
        service = new StudentPortalService(
                studentRepository, studentGuardianRepository, enrollmentRepository, sessionRepository,
                attendanceRepository, invoiceRepository, studentResultService, scrollingNoticeRepository,
                timetableRepository, examRoutineService);

        AcademicSession session = new AcademicSession();
        session.setId(1L);
        session.setName("2026");
        SchoolClass schoolClass = new SchoolClass();
        schoolClass.setId(4L);
        schoolClass.setName("Play");
        Section section = new Section();
        section.setName("A");

        student = new Student();
        student.setId(20L);
        student.setStudentCode("2026-00020");
        student.setFullName("রহিম উদ্দিন");
        student.setPhone("01711000020");

        enrollment = new Enrollment();
        enrollment.setId(30L);
        enrollment.setStudent(student);
        enrollment.setSession(session);
        enrollment.setSchoolClass(schoolClass);
        enrollment.setSection(section);
        enrollment.setRollNumber(4);

        when(studentRepository.findByUserId(100L)).thenReturn(Optional.of(student));
        when(sessionRepository.findByActiveTrue()).thenReturn(Optional.of(session));
        when(enrollmentRepository.findForStudents(List.of(20L), 1L, EnrollmentStatus.ACTIVE))
                .thenReturn(List.of(enrollment));
    }

    @Test
    void unknownPortalUserIsRejectedBeforeReadingAnyData() {
        when(studentRepository.findByUserId(999L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.getMe(999L));
        assertThrows(NotFoundException.class, () -> service.getFees(999L));
        assertThrows(NotFoundException.class, () -> service.getResults(999L));
        verify(invoiceRepository, never()).findByStudentId(any());
        verify(studentResultService, never()).history(any());
    }

    @Test
    void meUsesOwnProfileAndExcludesCancelledInvoicesFromDue() {
        Guardian guardian = new Guardian();
        guardian.setFullName("কামাল উদ্দিন");
        guardian.setPhone("01711111111");
        StudentGuardian link = new StudentGuardian();
        link.setGuardian(guardian);
        link.setRelation(GuardianRelation.FATHER);
        link.setPrimaryContact(true);
        when(studentGuardianRepository.findAllWithGuardian(20L)).thenReturn(List.of(link));
        when(attendanceRepository.findByEnrollmentAndRange(eq(30L), any(), any()))
                .thenReturn(List.of(attendance(AttendanceStatus.PRESENT), attendance(AttendanceStatus.LATE)));
        when(invoiceRepository.findByStudentId(20L)).thenReturn(List.of(
                invoice(1L, InvoiceStatus.PARTIAL, "600.00"),
                invoice(2L, InvoiceStatus.CANCELLED, "500.00")));
        when(scrollingNoticeRepository.findActiveNotices(any())).thenReturn(List.of());

        StudentPortalMeResponse me = service.getMe(100L);

        assertEquals(20L, me.profile().studentId());
        assertEquals("Play", me.profile().className());
        assertEquals("A", me.profile().sectionName());
        assertEquals(4, me.profile().rollNumber());
        assertEquals("কামাল উদ্দিন", me.profile().guardianName());
        assertEquals(2, me.monthAttendance().total());
        assertEquals(new BigDecimal("600.00"), me.outstandingDue());
    }

    @Test
    void attendanceCalculatesPercentageAndRejectsBadMonth() {
        when(attendanceRepository.findByEnrollmentAndRange(eq(30L), any(), any())).thenReturn(List.of(
                attendance(AttendanceStatus.PRESENT),
                attendance(AttendanceStatus.PRESENT),
                attendance(AttendanceStatus.LATE),
                attendance(AttendanceStatus.ABSENT)));

        PortalChildAttendanceResponse response = service.getAttendance(100L, "2026-12");

        assertEquals("2026-12", response.month());
        assertEquals(2, response.present());
        assertEquals(1, response.late());
        assertEquals(1, response.absent());
        assertEquals(4, response.total());
        assertEquals(75.0, response.percentage());

        ApiException badMonth = assertThrows(ApiException.class, () -> service.getAttendance(100L, "12-2026"));
        assertEquals(HttpStatus.BAD_REQUEST, badMonth.getStatus());
    }

    @Test
    void feesExcludeCancelledInvoicesFromTotals() {
        when(invoiceRepository.findByStudentId(20L)).thenReturn(List.of(
                invoice(1L, InvoiceStatus.PARTIAL, "600.00"),
                invoice(2L, InvoiceStatus.CANCELLED, "500.00")));

        PortalChildFeesResponse fees = service.getFees(100L);

        assertEquals(new BigDecimal("600.00"), fees.totalDue());
        assertEquals(new BigDecimal("400.00"), fees.totalPaid());
        assertEquals(2, fees.invoices().size());
    }

    @Test
    void resultsUseOnlyOwnStudentId() {
        when(studentResultService.history(20L)).thenReturn(List.of());

        PortalChildResultsResponse results = service.getResults(100L);

        assertEquals(20L, results.studentId());
        verify(studentResultService).history(20L);
    }

    @Test
    void examRoutineUsesOwnActiveEnrollmentClass() {
        when(examRoutineService.forClass(1L, 4L)).thenReturn(List.of());

        service.getExamRoutine(100L);

        verify(studentRepository).findByUserId(100L);
        verify(examRoutineService).forClass(1L, 4L);
    }

    private static Attendance attendance(AttendanceStatus status) {
        Attendance attendance = new Attendance();
        attendance.setAttendanceDate(LocalDate.of(2026, 12, 1));
        attendance.setStatus(status);
        attendance.setRemark("ঠিক আছে");
        return attendance;
    }

    private static Invoice invoice(Long id, InvoiceStatus status, String due) {
        Invoice invoice = new Invoice();
        invoice.setId(id);
        invoice.setInvoiceNumber("INV-" + id);
        invoice.setTitle("মাসিক বেতন");
        invoice.setBillingMonth("2026-12");
        invoice.setIssueDate(LocalDate.of(2026, 12, 1));
        invoice.setDueDate(LocalDate.of(2026, 12, 10));
        invoice.setNetAmount(new BigDecimal("1000.00"));
        invoice.setPaidAmount(new BigDecimal("400.00"));
        invoice.setDueAmount(new BigDecimal(due));
        invoice.setStatus(status);
        return invoice;
    }
}
