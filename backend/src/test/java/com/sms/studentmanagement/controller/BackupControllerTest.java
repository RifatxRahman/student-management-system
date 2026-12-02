package com.sms.studentmanagement.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.controller.BackupController.BackupSummaryResponse;
import com.sms.studentmanagement.controller.BackupController.BackupVerifyResponse;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.DocumentTemplateRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.FeeHeadRepository;
import com.sms.studentmanagement.repository.GuardianRepository;
import com.sms.studentmanagement.repository.InstitutionRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.IssuedCertificateRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.SubjectRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import com.sms.studentmanagement.service.AuditService;
import com.sms.studentmanagement.service.PhotoStorage;
import com.sms.studentmanagement.service.PhotoStorage.StorageStats;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.databind.ObjectMapper;

class BackupControllerTest {

    @Test
    void exportsValidZipAndVerifiesItCleanly() throws Exception {
        InstitutionRepository instRepo = mock(InstitutionRepository.class);
        DocumentTemplateRepository tplRepo = mock(DocumentTemplateRepository.class);
        AcademicSessionRepository sessRepo = mock(AcademicSessionRepository.class);
        SchoolClassRepository clsRepo = mock(SchoolClassRepository.class);
        SectionRepository secRepo = mock(SectionRepository.class);
        SubjectRepository subRepo = mock(SubjectRepository.class);
        StudentRepository stRepo = mock(StudentRepository.class);
        TeacherRepository tRepo = mock(TeacherRepository.class);
        GuardianRepository gRepo = mock(GuardianRepository.class);
        EnrollmentRepository enRepo = mock(EnrollmentRepository.class);
        ExamRepository exRepo = mock(ExamRepository.class);
        FeeHeadRepository fhRepo = mock(FeeHeadRepository.class);
        InvoiceRepository invRepo = mock(InvoiceRepository.class);
        IssuedCertificateRepository certRepo = mock(IssuedCertificateRepository.class);
        PhotoStorage storage = mock(PhotoStorage.class);
        AuditService audit = mock(AuditService.class);

        when(stRepo.count()).thenReturn(12L);
        when(storage.stats()).thenReturn(new StorageStats(2, 4096L));
        when(storage.listFileNames()).thenReturn(List.of());

        BackupController controller = new BackupController(
                instRepo, tplRepo, sessRepo, clsRepo, secRepo, subRepo,
                stRepo, tRepo, gRepo, enRepo, exRepo, fhRepo, invRepo, certRepo,
                storage, new ObjectMapper(), audit);

        BackupSummaryResponse summary = controller.summary();
        assertEquals(12L, summary.tableCounts().get("students"));
        assertEquals(2, summary.photoFileCount());

        ResponseEntity<byte[]> exported = controller.exportZip();
        byte[] zipBytes = exported.getBody();
        assertTrue(zipBytes != null && zipBytes.length > 0);

        MockMultipartFile upload = new MockMultipartFile(
                "file", "sms-backup.zip", "application/zip", zipBytes);
        BackupVerifyResponse verified = controller.verify(upload);
        assertTrue(verified.valid());
        assertEquals(7, verified.dataFiles());
    }
}
