package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.MarkDtos.ExamMarksProgressResponse;
import com.sms.studentmanagement.dto.MarkDtos.MarkEntryRequest;
import com.sms.studentmanagement.dto.MarkDtos.MarkSheet;
import com.sms.studentmanagement.dto.MarkDtos.MarksActionRequest;
import com.sms.studentmanagement.dto.MarkDtos.SaveMarksRequest;
import com.sms.studentmanagement.dto.ExamDtos.ExamDetail;
import com.sms.studentmanagement.dto.ExamDtos.ExamResponse;
import com.sms.studentmanagement.dto.DashboardDtos.DashboardSummaryResponse;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.AttendanceStatus;
import com.sms.studentmanagement.entity.AuditLog;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.ExamStatus;
import com.sms.studentmanagement.entity.ExamSubject;
import com.sms.studentmanagement.entity.Mark;
import com.sms.studentmanagement.entity.MarkSubmission;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.Subject;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.TeacherAssignment;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.AttendanceRepository;
import com.sms.studentmanagement.repository.AuditLogRepository;
import com.sms.studentmanagement.repository.ClassSubjectRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.ExamSubjectRepository;
import com.sms.studentmanagement.repository.FeePaymentRepository;
import com.sms.studentmanagement.repository.HolidayRepository;
import com.sms.studentmanagement.repository.MarkRepository;
import com.sms.studentmanagement.repository.MarkSubmissionRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.SubjectRepository;
import com.sms.studentmanagement.repository.TeacherAssignmentRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import com.sms.studentmanagement.security.Actor;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;

/**
 * শিক্ষকের ক্লাসভিত্তিক অ্যাক্সেস: ড্যাশবোর্ড, অগ্রগতি, পরীক্ষার তালিকা,
 * মার্কস জমা (submit) ও Admin-এর reopen — সব একসাথে যাচাই।
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TeacherScopeIntegrationTest {

    @Mock ExamRepository examRepository;
    @Mock ExamSubjectRepository examSubjectRepository;
    @Mock SectionRepository sectionRepository;
    @Mock TeacherAssignmentRepository assignmentRepository;
    @Mock EnrollmentRepository enrollmentRepository;
    @Mock MarkRepository markRepository;
    @Mock MarkSubmissionRepository submissionRepository;
    @Mock AttendanceAccess access;
    @Mock ResultService resultService;
    @Mock AuditService auditService;

    @Mock StudentRepository studentRepository;
    @Mock TeacherRepository teacherRepository;
    @Mock SchoolClassRepository schoolClassRepository;
    @Mock AcademicSessionRepository sessionRepository;
    @Mock AttendanceRepository attendanceRepository;
    @Mock HolidayRepository holidayRepository;
    @Mock AuditLogRepository auditLogRepository;
    @Mock AttendanceCalendar calendar;
    @Mock ClassSubjectRepository classSubjectRepository;
    @Mock SubjectRepository subjectRepository;
    @Mock FeePaymentRepository feePaymentRepository;

    MarksService marksService;
    ExamService examService;
    DashboardService dashboardService;

    final Actor admin = new Actor(1L, true);
    final Actor teacherActor = new Actor(10L, false);

    AcademicSession session;
    SchoolClass class5;
    SchoolClass class6;
    Section sectionA;
    Section sectionB;
    Teacher teacher;
    Subject math;
    Subject english;
    ExamSubject mathSubject;
    Enrollment enrollment1;
    Enrollment enrollment2;
    Exam exam;

    @BeforeEach
    void setUp() {
        marksService = new MarksService(
                examRepository, examSubjectRepository, sectionRepository, assignmentRepository,
                enrollmentRepository, markRepository, access, resultService, auditService,
                submissionRepository);
        examService = new ExamService(
                examRepository, examSubjectRepository, sessionRepository, schoolClassRepository,
                subjectRepository, classSubjectRepository, auditService, markRepository,
                access, assignmentRepository);
        dashboardService = new DashboardService(
                studentRepository, teacherRepository, schoolClassRepository, sessionRepository,
                attendanceRepository, holidayRepository, auditLogRepository, calendar,
                access, assignmentRepository, enrollmentRepository, feePaymentRepository,
                sectionRepository);

        session = new AcademicSession();
        session.setId(1L);
        session.setName("2026");

        class5 = new SchoolClass();
        class5.setId(5L);
        class5.setName("Class 6");
        class6 = new SchoolClass();
        class6.setId(6L);
        class6.setName("Class 7");

        sectionA = new Section();
        sectionA.setId(10L);
        sectionA.setName("A");
        sectionA.setSchoolClass(class5);
        sectionB = new Section();
        sectionB.setId(11L);
        sectionB.setName("B");
        sectionB.setSchoolClass(class5);

        teacher = new Teacher();
        teacher.setId(7L);
        teacher.setActive(true);

        math = new Subject();
        math.setId(20L);
        math.setName("Math");
        math.setCode("MATH");
        english = new Subject();
        english.setId(21L);
        english.setName("English");
        english.setCode("ENG");

        exam = new Exam();
        exam.setId(30L);
        exam.setName("Midterm");
        exam.setSession(session);
        exam.setSchoolClass(class5);
        exam.setStatus(ExamStatus.DRAFT);

        mathSubject = new ExamSubject();
        mathSubject.setId(40L);
        mathSubject.setExam(exam);
        mathSubject.setSubject(math);
        mathSubject.setFullMarks(new BigDecimal("100"));
        mathSubject.setPassMarks(new BigDecimal("33"));

        Student s1 = new Student();
        s1.setId(101L);
        s1.setStudentCode("2026-00101");
        s1.setFullName("Rahim");
        enrollment1 = new Enrollment();
        enrollment1.setId(501L);
        enrollment1.setStudent(s1);
        enrollment1.setSection(sectionA);
        enrollment1.setRollNumber(1);

        Student s2 = new Student();
        s2.setId(102L);
        s2.setStudentCode("2026-00102");
        s2.setFullName("Karim");
        enrollment2 = new Enrollment();
        enrollment2.setId(502L);
        enrollment2.setStudent(s2);
        enrollment2.setSection(sectionA);
        enrollment2.setRollNumber(2);

        when(access.activeTeacher(teacherActor)).thenReturn(teacher);
        when(examRepository.findWithRefs(30L)).thenReturn(Optional.of(exam));
        when(examSubjectRepository.findByExamIdAndSubjectId(30L, 20L)).thenReturn(Optional.of(mathSubject));
        when(sectionRepository.findById(10L)).thenReturn(Optional.of(sectionA));
        when(enrollmentRepository.findInClassAndSession(1L, 5L, EnrollmentStatus.ACTIVE))
                .thenReturn(List.of(enrollment1, enrollment2));
    }

    private TeacherAssignment assignment(Section section, Subject subject) {
        TeacherAssignment ta = new TeacherAssignment();
        ta.setTeacher(teacher);
        ta.setSession(session);
        ta.setSection(section);
        ta.setSubject(subject);
        return ta;
    }

    private Mark mark(Enrollment e, String value) {
        Mark m = new Mark();
        m.setEnrollment(e);
        m.setExamSubject(mathSubject);
        m.setMarksObtained(new BigDecimal(value));
        return m;
    }

    private MarksActionRequest action() {
        return new MarksActionRequest(30L, 10L, 20L);
    }

    // ---------- মার্কস জমা (Submit) ----------

    @Test
    void submitIsBlockedWhenSomeStudentsHaveNoMarks() {
        when(markRepository.findForSectionAndExamSubject(40L, 10L))
                .thenReturn(List.of(mark(enrollment1, "80")));

        ApiException ex = assertThrows(ApiException.class,
                () -> marksService.submit(teacherActor, action()));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertTrue(ex.getMessage().contains("সব শিক্ষার্থীর নম্বর"));
        verify(submissionRepository, never()).save(any());
    }

    @Test
    void submitSucceedsWhenEveryStudentHasMarksOrAbsent() {
        when(markRepository.findForSectionAndExamSubject(40L, 10L))
                .thenReturn(List.of(mark(enrollment1, "80"), mark(enrollment2, "70")));
        when(submissionRepository.findByExamSubjectIdAndSectionId(40L, 10L))
                .thenReturn(Optional.empty());

        marksService.submit(teacherActor, action());

        verify(submissionRepository).save(any(MarkSubmission.class));
        verify(auditService).log(org.mockito.ArgumentMatchers.eq("MARKS_SUBMITTED"),
                org.mockito.ArgumentMatchers.eq("EXAM"), org.mockito.ArgumentMatchers.eq(30L), anyString());
    }

    @Test
    void submittedSheetIsReadOnlyAndSaveIsBlockedForTeacher() {
        MarkSubmission submission = new MarkSubmission();
        submission.setExamSubject(mathSubject);
        submission.setSection(sectionA);
        submission.setSubmittedBy(10L);
        submission.setSubmittedAt(java.time.Instant.now());
        when(submissionRepository.findByExamSubjectIdAndSectionId(40L, 10L))
                .thenReturn(Optional.of(submission));

        MarkSheet sheet = marksService.sheet(teacherActor, 30L, 10L, 20L);
        assertTrue(sheet.submitted());
        assertFalse(sheet.editable());
        assertTrue(sheet.lockReason().contains("জমা"));

        SaveMarksRequest request = new SaveMarksRequest(30L, 10L, 20L,
                List.of(new MarkEntryRequest(501L, new BigDecimal("85"), false)), null);
        ApiException ex = assertThrows(ApiException.class,
                () -> marksService.save(teacherActor, request));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(markRepository, never()).saveAll(any());
    }

    @Test
    void onlyAdminCanReopenAndAfterReopenTeacherCanSaveAgain() {
        MarkSubmission submission = new MarkSubmission();
        submission.setExamSubject(mathSubject);
        submission.setSection(sectionA);
        submission.setSubmittedBy(10L);
        submission.setSubmittedAt(java.time.Instant.now());
        when(submissionRepository.findByExamSubjectIdAndSectionId(40L, 10L))
                .thenReturn(Optional.of(submission));

        // শিক্ষক reopen করতে পারবেন না
        ApiException denied = assertThrows(ApiException.class,
                () -> marksService.reopen(teacherActor, action()));
        assertEquals(HttpStatus.FORBIDDEN, denied.getStatus());
        assertNull(submission.getReopenedAt());

        // Admin reopen করলে জমা খুলে যায়
        marksService.reopen(admin, action());
        assertNotNull(submission.getReopenedAt());
        assertEquals(1L, submission.getReopenedBy());
        verify(auditService).log(org.mockito.ArgumentMatchers.eq("MARKS_REOPENED"),
                org.mockito.ArgumentMatchers.eq("EXAM"), org.mockito.ArgumentMatchers.eq(30L), anyString());

        MarkSheet sheet = marksService.sheet(teacherActor, 30L, 10L, 20L);
        assertFalse(sheet.submitted());
        assertTrue(sheet.editable());

        SaveMarksRequest request = new SaveMarksRequest(30L, 10L, 20L,
                List.of(new MarkEntryRequest(501L, new BigDecimal("85"), false)), null);
        marksService.save(teacherActor, request);
        verify(markRepository).saveAll(any());
    }

    @Test
    void submitTwiceIsRejectedUntilReopened() {
        MarkSubmission submission = new MarkSubmission();
        submission.setExamSubject(mathSubject);
        submission.setSection(sectionA);
        submission.setSubmittedBy(10L);
        submission.setSubmittedAt(java.time.Instant.now());
        when(submissionRepository.findByExamSubjectIdAndSectionId(40L, 10L))
                .thenReturn(Optional.of(submission));

        ApiException ex = assertThrows(ApiException.class,
                () -> marksService.submit(teacherActor, action()));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    // ---------- অগ্রগতি (progress) শিক্ষক-সীমিত ----------

    @Test
    void progressOfOtherClassExamIsForbiddenForTeacher() {
        Exam otherExam = new Exam();
        otherExam.setId(31L);
        otherExam.setName("Class 7 Test");
        otherExam.setSession(session);
        otherExam.setSchoolClass(class6);
        otherExam.setStatus(ExamStatus.DRAFT);
        when(examRepository.findWithRefs(31L)).thenReturn(Optional.of(otherExam));
        when(assignmentRepository.findAllForTeacher(7L, 1L))
                .thenReturn(List.of(assignment(sectionA, math)));

        ApiException ex = assertThrows(ApiException.class,
                () -> marksService.progress(teacherActor, 31L));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(examSubjectRepository, never()).findAllWithSubject(31L);
    }

    @Test
    void progressShowsOnlyTeachersAssignedSectionAndSubject() {
        when(examSubjectRepository.findAllWithSubject(30L)).thenReturn(List.of(mathSubject));
        when(sectionRepository.findBySchoolClassIdOrderByName(5L))
                .thenReturn(List.of(sectionA, sectionB));
        when(assignmentRepository.findAllForTeacher(7L, 1L))
                .thenReturn(List.of(assignment(sectionA, math)));
        when(markRepository.findForSectionAndExamSubject(40L, 10L))
                .thenReturn(List.of(mark(enrollment1, "80")));
        when(assignmentRepository.findBySessionIdAndSectionIdAndSubjectId(1L, 10L, 20L))
                .thenReturn(Optional.empty());

        ExamMarksProgressResponse res = marksService.progress(teacherActor, 30L);

        assertEquals(1, res.totalSheets());
        assertEquals(1, res.progressList().size());
        assertEquals(10L, res.progressList().get(0).sectionId());
        assertEquals(20L, res.progressList().get(0).subjectId());
    }

    @Test
    void examDetailShowsWhenTeacherTeachesThatClass() {
        when(examSubjectRepository.findAllWithSubject(30L)).thenReturn(List.of(mathSubject));
        when(assignmentRepository.findAllForTeacher(7L, 1L))
                .thenReturn(List.of(assignment(sectionA, math)));

        ExamDetail detail = examService.get(teacherActor, 30L);

        assertEquals(30L, detail.exam().id());
        assertEquals(1, detail.subjects().size());
    }

    @Test
    void examDetailOfOtherClassIsForbiddenForTeacher() {
        Exam otherExam = new Exam();
        otherExam.setId(31L);
        otherExam.setName("Class 7 Test");
        otherExam.setSession(session);
        otherExam.setSchoolClass(class6);
        otherExam.setStatus(ExamStatus.DRAFT);
        when(examRepository.findWithRefs(31L)).thenReturn(Optional.of(otherExam));
        when(assignmentRepository.findAllForTeacher(7L, 1L))
                .thenReturn(List.of(assignment(sectionA, math)));

        ApiException ex = assertThrows(ApiException.class, () -> examService.get(teacherActor, 31L));

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
        verify(examSubjectRepository, never()).findAllWithSubject(31L);
    }

    // ---------- পরীক্ষার তালিকা শিক্ষক-সীমিত ----------

    @Test
    void examListShowsOnlyExamsOfAssignedClass() {
        Exam otherExam = new Exam();
        otherExam.setId(31L);
        otherExam.setName("Class 7 Test");
        otherExam.setSession(session);
        otherExam.setSchoolClass(class6);
        otherExam.setStatus(ExamStatus.DRAFT);
        when(examRepository.search(null, null)).thenReturn(List.of(exam, otherExam));
        when(assignmentRepository.findAllForTeacher(7L, null))
                .thenReturn(List.of(assignment(sectionA, math)));

        List<ExamResponse> res = examService.list(teacherActor, null, null);

        assertEquals(1, res.size());
        assertEquals(30L, res.get(0).id());
    }

    // ---------- ড্যাশবোর্ড শিক্ষক-সীমিত ----------

    @Test
    void dashboardForTeacherUsesOwnSectionsAndOwnActivitiesOnly() {
        when(sessionRepository.findByActiveTrue()).thenReturn(Optional.of(session));
        when(assignmentRepository.findAllForTeacher(7L, 1L))
                .thenReturn(List.of(assignment(sectionA, math)));
        when(enrollmentRepository.countActiveInSections(
                org.mockito.ArgumentMatchers.eq(1L), any(), org.mockito.ArgumentMatchers.eq(EnrollmentStatus.ACTIVE)))
                .thenReturn(12L);
        when(attendanceRepository.countDailyByStatusBetweenForSections(any(), any(), any()))
                .thenReturn(List.of());
        when(calendar.closedDays(any(), any())).thenReturn(Set.of());
        AuditLog own = new AuditLog();
        own.setId(99L);
        own.setAction("MARKS_SUBMITTED");
        own.setEntityType("EXAM");
        own.setDetails("নিজের কাজ");
        own.setActorUserId(10L);
        own.setCreatedAt(java.time.Instant.now());
        when(auditLogRepository.findTop5ByActorUserIdOrderByCreatedAtDesc(10L))
                .thenReturn(List.of(own));
        when(holidayRepository.findTop5ByHolidayDateGreaterThanEqualOrderByHolidayDateAsc(any()))
                .thenReturn(List.of());

        DashboardSummaryResponse res = dashboardService.getSummary(teacherActor);

        assertEquals(12L, res.stats().totalStudents());
        assertEquals(1L, res.stats().totalClasses());
        assertEquals(0L, res.stats().totalTeachers());
        assertEquals(1, res.recentActivities().size());
        assertEquals("নিজের কাজ", res.recentActivities().get(0).details());

        verify(attendanceRepository, never()).countDailyByStatusBetween(any(), any());
        verify(auditLogRepository, never()).findTop5ByOrderByCreatedAtDesc();
        verify(studentRepository, never()).count();
        verify(teacherRepository, never()).count();
    }
}
