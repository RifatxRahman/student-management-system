package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.AcademicDtos.SessionResponse;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.ClassSubjectRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.InstitutionRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.SubjectRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class AcademicStep1Test {

    @Test
    void sessionLockPreventsActivateAndUpdateUntilUnlocked() {
        AcademicSessionRepository repo = mock(AcademicSessionRepository.class);
        AcademicSession s = new AcademicSession();
        s.setId(1L);
        s.setName("2025");
        s.setStartDate(LocalDate.of(2025, 1, 1));
        s.setEndDate(LocalDate.of(2025, 12, 31));
        s.setActive(true);
        when(repo.findById(1L)).thenReturn(Optional.of(s));

        AcademicSessionService service = new AcademicSessionService(repo);
        SessionResponse locked = service.lock(1L);
        assertTrue(locked.locked());
        assertFalse(locked.active());

        ApiException ex1 = assertThrows(ApiException.class, () -> service.activate(1L));
        assertEquals(HttpStatus.BAD_REQUEST, ex1.getStatus());

        ApiException ex2 = assertThrows(ApiException.class, () ->
                service.update(1L, "2025-X", LocalDate.of(2025, 1, 1), LocalDate.of(2025, 12, 31)));
        assertEquals(HttpStatus.BAD_REQUEST, ex2.getStatus());

        SessionResponse unlocked = service.unlock(1L);
        assertFalse(unlocked.locked());
    }

    @Test
    void classAndSectionDeleteGuardsBlockWhenStudentsEnrolled() {
        SchoolClassRepository classRepo = mock(SchoolClassRepository.class);
        SectionRepository secRepo = mock(SectionRepository.class);
        SubjectRepository subRepo = mock(SubjectRepository.class);
        ClassSubjectRepository csRepo = mock(ClassSubjectRepository.class);
        InstitutionRepository instRepo = mock(InstitutionRepository.class);
        EnrollmentRepository enRepo = mock(EnrollmentRepository.class);
        TeacherRepository teacherRepo = mock(TeacherRepository.class);

        SchoolClass cls = new SchoolClass();
        cls.setId(10L);
        cls.setName("ষষ্ঠ শ্রেণি");

        Section sec = new Section();
        sec.setId(20L);
        sec.setSchoolClass(cls);
        sec.setName("ক");

        when(classRepo.findById(10L)).thenReturn(Optional.of(cls));
        when(secRepo.findById(20L)).thenReturn(Optional.of(sec));

        ClassService service = new ClassService(
                classRepo, secRepo, subRepo, csRepo, instRepo, enRepo, teacherRepo);

        when(enRepo.existsBySchoolClassId(10L)).thenReturn(true);
        ApiException clsEx = assertThrows(ApiException.class, () -> service.deleteClass(10L));
        assertEquals(HttpStatus.CONFLICT, clsEx.getStatus());

        when(enRepo.existsBySectionId(20L)).thenReturn(true);
        ApiException secEx = assertThrows(ApiException.class, () -> service.deleteSection(20L));
        assertEquals(HttpStatus.CONFLICT, secEx.getStatus());

        when(enRepo.existsBySectionId(20L)).thenReturn(false);
        service.deleteSection(20L);
        verify(secRepo).delete(sec);

        when(enRepo.existsBySchoolClassId(10L)).thenReturn(false);
        when(secRepo.findBySchoolClassIdOrderByName(10L)).thenReturn(List.of());
        service.deleteClass(10L);
        verify(classRepo).delete(any(SchoolClass.class));
    }
}
