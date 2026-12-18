package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.PeopleDtos.TeacherRequest;
import com.sms.studentmanagement.dto.PeopleDtos.TeacherResponse;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.TeacherAssignment;
import com.sms.studentmanagement.dto.AcademicDtos.ClassResponse;
import com.sms.studentmanagement.dto.AcademicDtos.SectionResponse;
import com.sms.studentmanagement.dto.AcademicDtos.SessionResponse;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.ClassSubjectRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.SubjectRepository;
import com.sms.studentmanagement.repository.TeacherAssignmentRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import com.sms.studentmanagement.repository.UserRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class TeacherServiceTest {

    @Mock
    TeacherRepository teacherRepository;

    @Mock
    TeacherAssignmentRepository assignmentRepository;

    @Mock
    UserRepository userRepository;

    @Mock
    AcademicSessionRepository sessionRepository;

    @Mock
    SectionRepository sectionRepository;

    @Mock
    SubjectRepository subjectRepository;

    @Mock
    ClassSubjectRepository classSubjectRepository;

    @Mock
    AuditService auditService;

    TeacherService service;

    @BeforeEach
    void setUp() {
        service = new TeacherService(
                teacherRepository,
                assignmentRepository,
                userRepository,
                sessionRepository,
                sectionRepository,
                subjectRepository,
                classSubjectRepository,
                auditService);
    }

    @Test
    void create_success() {
        TeacherRequest request = new TeacherRequest(
                "T-2026-001",
                "  Rahim Uddin  ",
                "01711112233",
                "rahim@school.edu.bd",
                "Senior Teacher",
                "M.Sc in Physics",
                LocalDate.of(2022, 1, 15),
                "Dhaka, Bangladesh",
                null);

        when(teacherRepository.existsByEmployeeId("T-2026-001")).thenReturn(false);

        TeacherResponse res = service.create(request);

        assertNotNull(res);
        assertEquals("T-2026-001", res.employeeId());
        assertEquals("Rahim Uddin", res.fullName());
        assertEquals("Senior Teacher", res.designation());
        assertEquals("M.Sc in Physics", res.qualification());
        verify(auditService).log(eq("TEACHER_CREATED"), eq("TEACHER"), any(), eq("Rahim Uddin"));
    }

    @Test
    void create_duplicateEmployeeId_throwsConflict() {
        TeacherRequest request = new TeacherRequest(
                "T-DUP-01",
                "Karim Hossain",
                "01722223344",
                null,
                "Assistant Teacher",
                null,
                null,
                null,
                null);

        when(teacherRepository.existsByEmployeeId("T-DUP-01")).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class, () -> service.create(request));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void update_duplicateEmployeeId_throwsConflict() {
        Teacher existing = new Teacher();
        existing.setId(10L);
        existing.setEmployeeId("T-OLD");
        existing.setFullName("Existing Teacher");

        TeacherRequest request = new TeacherRequest(
                "T-NEW-TAKEN",
                "Existing Teacher",
                "01722223344",
                null,
                "Assistant Teacher",
                null,
                null,
                null,
                null);

        when(teacherRepository.findById(10L)).thenReturn(Optional.of(existing));
        when(teacherRepository.existsByEmployeeId("T-NEW-TAKEN")).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class, () -> service.update(10L, request));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void myLookupData_isScopedToOwnAssignments() {
        Teacher teacher = new Teacher();
        teacher.setId(4L);
        when(teacherRepository.findByUserId(9L)).thenReturn(Optional.of(teacher));

        AcademicSession s1 = new AcademicSession();
        s1.setId(1L);
        s1.setName("২০২৬");
        s1.setStartDate(LocalDate.of(2026, 1, 1));
        s1.setEndDate(LocalDate.of(2026, 12, 31));
        s1.setActive(true);
        AcademicSession s2 = new AcademicSession();
        s2.setId(2L);
        s2.setName("২০২৫");
        s2.setStartDate(LocalDate.of(2025, 1, 1));
        s2.setEndDate(LocalDate.of(2025, 12, 31));

        SchoolClass cls9 = new SchoolClass();
        cls9.setId(9L);
        cls9.setName("নবম");
        cls9.setDisplayOrder(2);
        SchoolClass cls5 = new SchoolClass();
        cls5.setId(5L);
        cls5.setName("পঞ্চম");
        cls5.setDisplayOrder(1);

        Section sec13 = new Section();
        sec13.setId(13L);
        sec13.setName("ক");
        sec13.setSchoolClass(cls9);
        Section sec14 = new Section();
        sec14.setId(14L);
        sec14.setName("খ");
        sec14.setSchoolClass(cls9);
        Section sec15 = new Section();
        sec15.setId(15L);
        sec15.setName("ক");
        sec15.setSchoolClass(cls5);

        List<TeacherAssignment> rows = List.of(
                assignment(s1, sec13),
                assignment(s1, sec13),
                assignment(s2, sec14),
                assignment(s1, sec15));
        when(assignmentRepository.findAllForTeacher(4L, null)).thenReturn(rows);

        List<SessionResponse> sessions = service.mySessions(9L);
        assertEquals(List.of(1L, 2L), sessions.stream().map(SessionResponse::id).toList());

        List<ClassResponse> classes = service.myClasses(9L);
        assertEquals(List.of(5L, 9L), classes.stream().map(ClassResponse::id).toList());

        List<SectionResponse> sections = service.mySectionsInClass(9L, 9L);
        assertEquals(List.of(13L, 14L), sections.stream().map(SectionResponse::id).toList());
        assertEquals(0, service.mySectionsInClass(9L, 99L).size());
    }

    @Test
    void myActiveSession_returnsActiveOrThrows() {
        Teacher teacher = new Teacher();
        teacher.setId(4L);
        when(teacherRepository.findByUserId(9L)).thenReturn(Optional.of(teacher));
        when(sessionRepository.findByActiveTrue()).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.myActiveSession(9L));
    }

    private static TeacherAssignment assignment(AcademicSession session, Section section) {
        TeacherAssignment row = new TeacherAssignment();
        row.setSession(session);
        row.setSection(section);
        return row;
    }

    @Test
    void list_mapsAllEntitiesUsingIndexLoop() {
        Teacher t1 = new Teacher();
        t1.setId(1L);
        t1.setFullName("Teacher One");

        Teacher t2 = new Teacher();
        t2.setId(2L);
        t2.setFullName("Teacher Two");

        List<Teacher> list = new ArrayList<>();
        list.add(t1);
        list.add(t2);

        when(teacherRepository.findAllWithUser()).thenReturn(list);

        List<TeacherResponse> result = service.list();
        assertEquals(2, result.size());
        assertEquals("Teacher One", result.get(0).fullName());
        assertEquals("Teacher Two", result.get(1).fullName());
    }
}
