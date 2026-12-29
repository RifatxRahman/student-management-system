package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.AcademicDtos.SectionResponse;
import com.sms.studentmanagement.entity.Institution;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.repository.ClassSubjectRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.InstitutionRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.SubjectRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ClassServiceTest {

    SchoolClassRepository classRepository;
    SectionRepository sectionRepository;
    InstitutionRepository institutionRepository;
    ClassService service;

    @BeforeEach
    void setUp() {
        classRepository = mock(SchoolClassRepository.class);
        sectionRepository = mock(SectionRepository.class);
        institutionRepository = mock(InstitutionRepository.class);
        service = new ClassService(
                classRepository, sectionRepository, mock(SubjectRepository.class),
                mock(ClassSubjectRepository.class), institutionRepository,
                mock(EnrollmentRepository.class), mock(TeacherRepository.class));

        SchoolClass schoolClass = new SchoolClass();
        schoolClass.setId(4L);
        schoolClass.setName("Play");
        schoolClass.setActive(true);
        when(classRepository.findById(4L)).thenReturn(Optional.of(schoolClass));
        when(sectionRepository.saveAndFlush(any(Section.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void sectionWithoutBranchUsesDefaultActiveBranch() {
        Institution defaultBranch = institution(10L, "MAIN");
        when(institutionRepository.findFirstByDefaultInstitutionTrueAndActiveTrueOrderByIdAsc())
                .thenReturn(Optional.of(defaultBranch));

        SectionResponse response = service.createSection(4L, "A");

        assertEquals(10L, response.institutionId());
        assertEquals("MAIN School", response.institutionName());
        verify(institutionRepository, never()).findFirstByActiveTrueOrderByIdAsc();
    }

    @Test
    void sectionWithoutBranchFallsBackToFirstActiveBranch() {
        Institution firstActive = institution(11L, "FIRST");
        when(institutionRepository.findFirstByDefaultInstitutionTrueAndActiveTrueOrderByIdAsc())
                .thenReturn(Optional.empty());
        when(institutionRepository.findFirstByActiveTrueOrderByIdAsc()).thenReturn(Optional.of(firstActive));

        SectionResponse response = service.createSection(4L, "A");

        assertEquals(11L, response.institutionId());
    }

    @Test
    void explicitBranchIsResolvedAndDefaultIsNotConsulted() {
        Institution chosen = institution(5L, "BRANCH2");
        when(institutionRepository.findById(5L)).thenReturn(Optional.of(chosen));

        SectionResponse response = service.createSection(4L, "B", null, null, null, 5L);

        assertEquals(5L, response.institutionId());
        ArgumentCaptor<Section> captor = ArgumentCaptor.forClass(Section.class);
        verify(sectionRepository).saveAndFlush(captor.capture());
        assertEquals(5L, captor.getValue().getInstitution().getId());
        verify(institutionRepository, never()).findFirstByDefaultInstitutionTrueAndActiveTrueOrderByIdAsc();
    }

    private static Institution institution(Long id, String code) {
        Institution institution = new Institution();
        institution.setId(id);
        institution.setCode(code);
        institution.setName(code + " School");
        return institution;
    }
}
