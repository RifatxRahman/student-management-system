package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.config.ResultProperties;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.MarksheetBundleResponse;
import com.sms.studentmanagement.dto.ExamDtos.ExamDetail;
import com.sms.studentmanagement.dto.ResultDtos.ResultRow;
import com.sms.studentmanagement.dto.ResultDtos.ResultSubjectRow;
import com.sms.studentmanagement.dto.DocumentPrintDtos.TeacherMonthlyReportResponse;
import com.sms.studentmanagement.dto.InstitutionDtos.DocumentTemplateResponse;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.DocumentType;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Institution;
import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.entity.InvoiceStatus;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.TeacherAttendance;
import com.sms.studentmanagement.entity.TeacherAttendanceStatus;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.AttendanceRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.ExamResultRepository;
import com.sms.studentmanagement.repository.ExamSeatPlanRepository;
import com.sms.studentmanagement.repository.ExamSubjectRepository;
import com.sms.studentmanagement.repository.FeePaymentRepository;
import com.sms.studentmanagement.repository.HolidayRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.ResultSubjectRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.TeacherAttendanceRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import com.sms.studentmanagement.repository.UserRepository;
import com.sms.studentmanagement.security.Actor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentPrintServicePhase3Test {

    @Mock ResultService resultService;
    @Mock ExamService examService;
    @Mock GradeScaleService gradeScaleService;
    @Mock InstitutionService institutionService;
    @Mock DocumentTemplateService templateService;
    @Mock ExamRepository examRepository;
    @Mock ExamSubjectRepository examSubjectRepository;
    @Mock ExamResultRepository examResultRepository;
    @Mock ExamSeatPlanRepository examSeatPlanRepository;
    @Mock ResultSubjectRepository resultSubjectRepository;
    @Mock AcademicSessionRepository sessionRepository;
    @Mock SchoolClassRepository classRepository;
    @Mock StudentRepository studentRepository;
    @Mock StudentGuardianRepository studentGuardianRepository;
    @Mock EnrollmentRepository enrollmentRepository;
    @Mock SectionRepository sectionRepository;
    @Mock AttendanceRepository attendanceRepository;
    @Mock InvoiceRepository invoiceRepository;
    @Mock FeePaymentRepository feePaymentRepository;
    @Mock TeacherRepository teacherRepository;
    @Mock TeacherAttendanceRepository teacherAttendanceRepository;
    @Mock HolidayRepository holidayRepository;
    @Mock AttendanceAccess access;
    @Mock UserRepository userRepository;

    DocumentPrintService service;
    Institution institution;

    @BeforeEach
    void setUp() {
        service = new DocumentPrintService(
                resultService, examService, gradeScaleService, institutionService, templateService,
                examRepository, examSubjectRepository, examResultRepository, examSeatPlanRepository,
                resultSubjectRepository,
                sessionRepository, classRepository, new ResultProperties(),
                studentRepository, studentGuardianRepository, enrollmentRepository, sectionRepository,
                attendanceRepository, invoiceRepository, feePaymentRepository,
                teacherRepository, teacherAttendanceRepository, holidayRepository, access,
                new ActorNameResolver(userRepository));

        institution = new Institution();
        institution.setId(1L);
        institution.setCode("MAIN");
        institution.setName("Test School");
    }

    @Test
    void dueListAggregatesJanToDecMonthlyDues() {
        AcademicSession session = new AcademicSession();
        session.setId(1L);
        session.setName("2025");
        SchoolClass cls = new SchoolClass();
        cls.setId(2L);
        cls.setName("Nursery");
        Section sec = new Section();
        sec.setId(3L);
        sec.setName("A");
        sec.setSchoolClass(cls);

        Student st = new Student();
        st.setId(10L);
        st.setStudentCode("2025-00001");
        st.setFullName("Rahim");
        st.setPhone("01711111111");

        Enrollment en = new Enrollment();
        en.setId(11L);
        en.setStudent(st);
        en.setSchoolClass(cls);
        en.setSection(sec);
        en.setRollNumber(1);

        Invoice janInv = new Invoice();
        janInv.setStudent(st);
        janInv.setBillingMonth("2025-01");
        janInv.setDueAmount(new BigDecimal("1200.00"));
        janInv.setStatus(InvoiceStatus.UNPAID);

        Invoice mayInv = new Invoice();
        mayInv.setStudent(st);
        mayInv.setBillingMonth("2025-05");
        mayInv.setDueAmount(new BigDecimal("1650.00"));
        mayInv.setStatus(InvoiceStatus.PARTIAL);

        when(sessionRepository.findById(1L)).thenReturn(Optional.of(session));
        when(classRepository.findById(2L)).thenReturn(Optional.of(cls));
        when(institutionService.resolveOrDefault(null)).thenReturn(institution);
        when(templateService.resolveTemplate(1L, DocumentType.DUE_LIST, null))
                .thenReturn(new DocumentTemplateResponse(1L, 1L, DocumentType.DUE_LIST, "Due", "DUE", true, true, "{}"));
        when(enrollmentRepository.findInClassAndSession(1L, 2L, EnrollmentStatus.ACTIVE)).thenReturn(List.of(en));
        when(invoiceRepository.searchInvoices(1L, 2L, null, null, null, null)).thenReturn(List.of(janInv, mayInv));
        when(studentGuardianRepository.findAllWithGuardianByStudentIds(List.of(10L))).thenReturn(List.of());

        DueListResponse res = service.getDueList(1L, 2L, null, "2025", false, null, null);
        assertEquals(1, res.rows().size());
        assertEquals(new BigDecimal("1200.00"), res.rows().get(0).monthlyDues().get(0));
        assertEquals(new BigDecimal("1650.00"), res.rows().get(0).monthlyDues().get(4));
        assertEquals(new BigDecimal("2850.00"), res.grandTotalDue());
    }

    private MarksheetBundleResponse marksheetFor(Actor actor, BigDecimal dueFromInvoice) {
        AcademicSession session = new AcademicSession();
        session.setId(1L);
        session.setStartDate(LocalDate.of(2026, 1, 1));
        session.setEndDate(LocalDate.of(2026, 12, 31));

        Exam exam = new Exam();
        exam.setId(30L);
        exam.setSession(session);

        Section sec = new Section();
        sec.setId(10L);
        sec.setName("A");

        Student st = new Student();
        st.setId(100L);
        st.setStudentCode("2026-00100");
        st.setFullName("Rahim");

        Enrollment en = new Enrollment();
        en.setId(500L);
        en.setStudent(st);
        en.setSection(sec);
        en.setRollNumber(1);

        ResultSubjectRow subject = new ResultSubjectRow(
                197L, "Math", "MATH", false, new BigDecimal("100"), new BigDecimal("33"),
                new BigDecimal("80"), false, "A+", new BigDecimal("5.00"), true);
        ResultRow row = new ResultRow(1L, 500L, 100L, "2026-00100", "Rahim", 10L, "A", 1,
                new BigDecimal("80"), new BigDecimal("100"), new BigDecimal("80"),
                new BigDecimal("5.00"), "A+", true, 1, 1, List.of(subject));

        when(examService.get(actor, 30L)).thenReturn(mock(ExamDetail.class));
        when(resultService.results(actor, 30L, 10L)).thenReturn(List.of(row));
        when(examRepository.findById(30L)).thenReturn(Optional.of(exam));
        when(institutionService.resolveOrDefault(1L)).thenReturn(institution);
        when(templateService.resolveTemplate(1L, DocumentType.MARKSHEET, null))
                .thenReturn(new DocumentTemplateResponse(1L, 1L, DocumentType.MARKSHEET, "M", "M", true, true, "{}"));
        when(studentRepository.findAllById(List.of(100L))).thenReturn(List.of(st));
        when(enrollmentRepository.findAllById(List.of(500L))).thenReturn(List.of(en));
        if (dueFromInvoice != null) {
            when(invoiceRepository.sumUnpaidDuesByStudentIds(List.of(100L)))
                    .thenReturn(List.<Object[]>of(new Object[] {100L, dueFromInvoice}));
        }
        return service.getMarksheetBundle(actor, 30L, 10L, 1L, null);
    }

    @Test
    void teacherMarksheetHidesOutstandingDues() {
        MarksheetBundleResponse res = marksheetFor(new Actor(10L, false), null);

        assertEquals(1, res.rows().size());
        assertNull(res.rows().get(0).outstandingDue());
        verify(invoiceRepository, never()).sumUnpaidDuesByStudentIds(any());
    }

    @Test
    void adminMarksheetStillShowsOutstandingDues() {
        MarksheetBundleResponse res = marksheetFor(new Actor(1L, true), new BigDecimal("450.00"));

        assertEquals(1, res.rows().size());
        assertEquals(new BigDecimal("450.00"), res.rows().get(0).outstandingDue());
    }

    @Test
    void teacherMonthlyReportCalculatesEarlyOutAndPayableDays() {
        Teacher teacher = new Teacher();
        teacher.setId(5L);
        teacher.setEmployeeId("T-001");
        teacher.setFullName("Karim Sir");
        teacher.setActive(true);

        TeacherAttendance a1 = new TeacherAttendance();
        a1.setTeacher(teacher);
        a1.setAttendanceDate(LocalDate.of(2025, 11, 2));
        a1.setStatus(TeacherAttendanceStatus.PRESENT);
        a1.setOutTime(LocalTime.of(16, 0));

        TeacherAttendance a2 = new TeacherAttendance();
        a2.setTeacher(teacher);
        a2.setAttendanceDate(LocalDate.of(2025, 11, 3));
        a2.setStatus(TeacherAttendanceStatus.LATE);
        a2.setOutTime(LocalTime.of(13, 30)); // early out

        when(institutionService.resolveOrDefault(null)).thenReturn(institution);
        when(templateService.resolveTemplate(1L, DocumentType.TEACHER_ATTENDANCE_REPORT, null))
                .thenReturn(new DocumentTemplateResponse(2L, 1L, DocumentType.TEACHER_ATTENDANCE_REPORT, "Rep", "R", true, true, "{}"));
        when(holidayRepository.findByHolidayDateBetweenOrderByHolidayDate(any(), any())).thenReturn(List.of());
        when(teacherAttendanceRepository.findByAttendanceDateBetween(any(), any())).thenReturn(List.of(a1, a2));
        when(teacherRepository.findAllWithUser()).thenReturn(List.of(teacher));

        TeacherMonthlyReportResponse res = service.getTeacherMonthlyReport(2025, 11, null, null);
        assertEquals(1, res.rows().size());
        assertEquals(2, res.rows().get(0).presentDays());
        assertEquals(1, res.rows().get(0).lateDays());
        assertEquals(1, res.rows().get(0).earlyOutDays());
    }
}
