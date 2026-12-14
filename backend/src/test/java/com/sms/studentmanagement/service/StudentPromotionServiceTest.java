package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.PromotionDtos.PromotionAction;
import com.sms.studentmanagement.dto.PromotionDtos.PromotionExecuteRequest;
import com.sms.studentmanagement.dto.PromotionDtos.StudentPromotionItem;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.ExamResultRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StudentPromotionServiceTest {

    @Mock AcademicSessionRepository sessionRepository;
    @Mock SchoolClassRepository classRepository;
    @Mock SectionRepository sectionRepository;
    @Mock EnrollmentRepository enrollmentRepository;
    @Mock ExamResultRepository examResultRepository;
    @Mock ExamRepository examRepository;
    @Mock StudentRepository studentRepository;
    @Mock AuditService auditService;

    private StudentPromotionService service;

    @BeforeEach
    void setUp() {
        service = new StudentPromotionService(sessionRepository, classRepository, sectionRepository,
                enrollmentRepository, examResultRepository, examRepository, studentRepository, auditService);
    }

    @Test
    void rejectsSameSourceAndTargetSessionBeforeWrites() {
        AcademicSession session = session(1L, true, false);
        when(sessionRepository.findById(1L)).thenReturn(Optional.of(session));

        assertThrows(ApiException.class, () -> service.execute(request(
                new StudentPromotionItem(10L, PromotionAction.SKIP, null, null, null))));
        verify(enrollmentRepository, never()).save(org.mockito.ArgumentMatchers.any(com.sms.studentmanagement.entity.Enrollment.class));
        verify(studentRepository, never()).save(org.mockito.ArgumentMatchers.any(com.sms.studentmanagement.entity.Student.class));
    }

    @Test
    void rejectsInactiveOrLockedTargetSessionBeforeWrites() {
        AcademicSession source = session(1L, false, false);
        AcademicSession target = session(2L, false, false);
        when(sessionRepository.findById(1L)).thenReturn(Optional.of(source));

        assertThrows(ApiException.class, () -> service.execute(request(
                new StudentPromotionItem(10L, PromotionAction.SKIP, null, null, null))));
        verify(enrollmentRepository, never()).save(org.mockito.ArgumentMatchers.any(com.sms.studentmanagement.entity.Enrollment.class));
        verify(studentRepository, never()).save(org.mockito.ArgumentMatchers.any(com.sms.studentmanagement.entity.Student.class));
    }

    @Test
    void rejectsDuplicateStudentItemsBeforeWrites() {
        when(sessionRepository.findById(1L)).thenReturn(Optional.of(session(1L, false, false)));
        when(sessionRepository.findById(2L)).thenReturn(Optional.of(session(2L, true, false)));

        assertThrows(ApiException.class, () -> service.execute(new PromotionExecuteRequest(1L, 2L, List.of(
                new StudentPromotionItem(10L, PromotionAction.SKIP, null, null, null),
                new StudentPromotionItem(10L, PromotionAction.SKIP, null, null, null)))));
        verify(enrollmentRepository, never()).save(org.mockito.ArgumentMatchers.any(com.sms.studentmanagement.entity.Enrollment.class));
        verify(studentRepository, never()).save(org.mockito.ArgumentMatchers.any(com.sms.studentmanagement.entity.Student.class));
    }

    @Test
    void rejectsDuplicateRollsInBatchBeforeWrites() {
        when(sessionRepository.findById(1L)).thenReturn(Optional.of(session(1L, false, false)));
        when(sessionRepository.findById(2L)).thenReturn(Optional.of(session(2L, true, false)));

        assertThrows(ApiException.class, () -> service.execute(new PromotionExecuteRequest(1L, 2L, List.of(
                new StudentPromotionItem(10L, PromotionAction.PROMOTE, 20L, 30L, 5),
                new StudentPromotionItem(11L, PromotionAction.PROMOTE, 20L, 30L, 5)))));
        verify(enrollmentRepository, never()).save(org.mockito.ArgumentMatchers.any(com.sms.studentmanagement.entity.Enrollment.class));
        verify(studentRepository, never()).save(org.mockito.ArgumentMatchers.any(com.sms.studentmanagement.entity.Student.class));
    }

    private PromotionExecuteRequest request(StudentPromotionItem item) {
        return new PromotionExecuteRequest(1L, 1L, List.of(item));
    }

    private AcademicSession session(long id, boolean active, boolean locked) {
        AcademicSession session = new AcademicSession();
        session.setId(id);
        session.setName("Session " + id);
        session.setActive(active);
        session.setLocked(locked);
        session.setStartDate(LocalDate.of(2026, 1, 1));
        session.setEndDate(LocalDate.of(2027, 12, 31));
        return session;
    }

    private com.sms.studentmanagement.entity.SchoolClass activeClass(long id) {
        com.sms.studentmanagement.entity.SchoolClass schoolClass = new com.sms.studentmanagement.entity.SchoolClass();
        schoolClass.setId(id);
        schoolClass.setActive(true);
        return schoolClass;
    }

    private com.sms.studentmanagement.entity.Section activeSection(long id, long classId) {
        com.sms.studentmanagement.entity.Section section = new com.sms.studentmanagement.entity.Section();
        section.setId(id);
        section.setActive(true);
        section.setSchoolClass(activeClass(classId));
        return section;
    }
}
