package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.config.InstitutionProperties;
import com.sms.studentmanagement.dto.InstitutionDtos.InstitutionRequest;
import com.sms.studentmanagement.dto.InstitutionDtos.InstitutionResponse;
import com.sms.studentmanagement.entity.Institution;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.InstitutionRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InstitutionServiceTest {

    @Mock
    InstitutionRepository institutionRepository;

    @Mock
    PhotoStorage photoStorage;

    @Mock
    DocumentTemplateService templateService;

    @Mock
    AuditService auditService;

    InstitutionService service;

    @BeforeEach
    void setUp() {
        service = new InstitutionService(
                institutionRepository,
                new InstitutionProperties(),
                photoStorage,
                templateService,
                auditService);
    }

    @Test
    void createNewBranchNormalizesCodeAndSeedsTemplates() {
        when(institutionRepository.existsByCodeIgnoreCase("GIRLS")).thenReturn(false);
        when(institutionRepository.findAll()).thenReturn(List.of());
        when(institutionRepository.saveAndFlush(any(Institution.class))).thenAnswer(inv -> {
            Institution inst = inv.getArgument(0);
            inst.setId(2L);
            return inst;
        });

        InstitutionRequest req = new InstitutionRequest(
                "girls",
                "আদর্শ বালিকা শাখা",
                "Adarsha Girls Branch",
                "ঢাকা",
                "Dhaka",
                "01700000000",
                "girls@school.edu.bd",
                null,
                "123456",
                "2005",
                "SCHOOL",
                "বাংলা",
                "প্রভাতী",
                "প্রধান শিক্ষক",
                "Headmaster",
                null,
                true,
                true);

        InstitutionResponse res = service.create(req);
        assertEquals("GIRLS", res.code());
        assertTrue(res.defaultInstitution());
        verify(templateService).seedDefaultsForInstitution(any(Institution.class));
    }

    @Test
    void duplicateBranchCodeIsRejected() {
        when(institutionRepository.existsByCodeIgnoreCase("MAIN")).thenReturn(true);
        InstitutionRequest req = new InstitutionRequest(
                "main", "School", null, null, null, null, null, null, null, null,
                "SCHOOL", "বাংলা", "দিবা", "প্রধান শিক্ষক", "Principal", null, false, true);

        assertThrows(ApiException.class, () -> service.create(req));
    }

    @Test
    void resolveOrDefaultFallsBackToConfiguredPropertiesWhenEmpty() {
        when(institutionRepository.findFirstByDefaultInstitutionTrueAndActiveTrueOrderByIdAsc())
                .thenReturn(Optional.empty());
        when(institutionRepository.findFirstByActiveTrueOrderByIdAsc()).thenReturn(Optional.empty());

        InstitutionResponse res = service.getDefault();
        assertEquals("MAIN", res.code());
        assertEquals("আপনার প্রতিষ্ঠানের নাম", res.name());
    }
}
