package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.StudentPortalDtos.ExamRoutineItem;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.ExamStatus;
import com.sms.studentmanagement.entity.ExamSubject;
import com.sms.studentmanagement.entity.ExamType;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Subject;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.TeacherAssignment;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.ExamSubjectRepository;
import com.sms.studentmanagement.repository.TeacherAssignmentRepository;
import com.sms.studentmanagement.security.Actor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ExamRoutineServiceTest {

    @Mock
    ExamRepository examRepository;

    @Mock
    ExamSubjectRepository examSubjectRepository;

    @Mock
    AcademicSessionRepository sessionRepository;

    @Mock
    TeacherAssignmentRepository assignmentRepository;

    @Mock
    AttendanceAccess access;

    ExamRoutineService service;

    @BeforeEach
    void setUp() {
        service = new ExamRoutineService(
                examRepository, examSubjectRepository, sessionRepository, assignmentRepository, access);
    }

    @Test
    void portalRoutineShowsPublishedExamsOnly() {
        AcademicSession session = session(1L, "2026");
        SchoolClass schoolClass = schoolClass(4L, "Play");
        Exam published = exam(1L, "1st Term", schoolClass, session, ExamStatus.PUBLISHED);
        Exam draft = exam(2L, "2nd Term", schoolClass, session, ExamStatus.DRAFT);
        when(examRepository.search(1L, 4L)).thenReturn(List.of(published, draft));
        when(examSubjectRepository.findAllWithSubject(1L)).thenReturn(List.of(subject(10L, published)));

        List<ExamRoutineItem> result = service.forClass(1L, 4L);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).examId());
        assertEquals("Play", result.get(0).className());
        assertEquals(1, result.get(0).subjects().size());
        assertEquals("বাংলা", result.get(0).subjects().get(0).subjectName());
        assertEquals(LocalDate.of(2026, 12, 30), result.get(0).subjects().get(0).examDate());
        verify(examSubjectRepository, never()).findAllWithSubject(2L);
    }

    @Test
    void portalRoutineReturnsEmptyWhenIdsMissing() {
        assertTrue(service.forClass(null, 4L).isEmpty());
        assertTrue(service.forClass(1L, null).isEmpty());
        verify(examRepository, never()).search(null, null);
    }

    @Test
    void adminRoutineSeesAllExamsButSkipsExamsWithoutSubjects() {
        AcademicSession session = session(1L, "2026");
        SchoolClass play = schoolClass(4L, "Play");
        SchoolClass nursery = schoolClass(5L, "Nursery");
        Exam first = exam(1L, "1st Term", play, session, ExamStatus.PUBLISHED);
        Exam empty = exam(2L, "1st Term", nursery, session, ExamStatus.DRAFT);
        when(sessionRepository.findByActiveTrue()).thenReturn(Optional.of(session));
        when(examRepository.search(1L, null)).thenReturn(List.of(first, empty));
        when(examSubjectRepository.findAllWithSubject(1L)).thenReturn(List.of(subject(10L, first)));
        when(examSubjectRepository.findAllWithSubject(2L)).thenReturn(List.of());

        List<ExamRoutineItem> result = service.listForStaff(new Actor(1L, true), null);

        assertEquals(1, result.size());
        assertEquals(1L, result.get(0).examId());
        assertEquals("1st Term", result.get(0).examName());
    }

    @Test
    void teacherRoutineOnlyContainsAssignedClasses() {
        AcademicSession session = session(1L, "2026");
        SchoolClass play = schoolClass(4L, "Play");
        SchoolClass nursery = schoolClass(5L, "Nursery");
        Exam playExam = exam(1L, "Play Exam", play, session, ExamStatus.PUBLISHED);
        Exam nurseryExam = exam(2L, "Nursery Exam", nursery, session, ExamStatus.PUBLISHED);

        Teacher teacher = new Teacher();
        teacher.setId(7L);
        teacher.setActive(true);
        when(sessionRepository.findByActiveTrue()).thenReturn(Optional.of(session));
        when(access.activeTeacher(new Actor(10L, false))).thenReturn(teacher);
        when(examRepository.search(1L, null)).thenReturn(List.of(playExam, nurseryExam));

        Section section = new Section();
        section.setSchoolClass(play);
        TeacherAssignment assignment = mock(TeacherAssignment.class);
        when(assignment.getSection()).thenReturn(section);
        when(assignmentRepository.findAllForTeacher(7L, 1L)).thenReturn(List.of(assignment));
        when(examSubjectRepository.findAllWithSubject(1L)).thenReturn(List.of(subject(10L, playExam)));

        List<ExamRoutineItem> result = service.listForStaff(new Actor(10L, false), null);

        assertEquals(1, result.size());
        assertEquals("Play Exam", result.get(0).examName());
        verify(examSubjectRepository, never()).findAllWithSubject(2L);
    }

    private static AcademicSession session(Long id, String name) {
        AcademicSession session = new AcademicSession();
        session.setId(id);
        session.setName(name);
        return session;
    }

    private static SchoolClass schoolClass(Long id, String name) {
        SchoolClass schoolClass = new SchoolClass();
        schoolClass.setId(id);
        schoolClass.setName(name);
        return schoolClass;
    }

    private static Exam exam(Long id, String name, SchoolClass schoolClass, AcademicSession session, ExamStatus status) {
        Exam exam = new Exam();
        exam.setId(id);
        exam.setName(name);
        exam.setSchoolClass(schoolClass);
        exam.setSession(session);
        exam.setExamType(ExamType.FINAL);
        exam.setStatus(status);
        return exam;
    }

    private static ExamSubject subject(Long id, Exam exam) {
        Subject subject = new Subject();
        subject.setName("বাংলা");
        subject.setCode("BAN");
        ExamSubject row = new ExamSubject();
        row.setId(id);
        row.setExam(exam);
        row.setSubject(subject);
        row.setFullMarks(new BigDecimal("100"));
        row.setPassMarks(new BigDecimal("33"));
        row.setExamDate(LocalDate.of(2026, 12, 30));
        row.setExamTime("সকাল ১০টা");
        row.setSubjectOrder(1);
        return row;
    }
}
