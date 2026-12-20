package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.CertificateDtos.CertificateSummary;
import com.sms.studentmanagement.dto.CertificateDtos.IssueCertificateRequest;
import com.sms.studentmanagement.dto.CertificateDtos.PublicVerificationResponse;
import com.sms.studentmanagement.entity.CertificateType;
import com.sms.studentmanagement.entity.Institution;
import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.entity.InvoiceStatus;
import com.sms.studentmanagement.entity.IssuedCertificate;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamResultRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.IssuedCertificateRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class CertificateServiceTest {

    @Mock IssuedCertificateRepository certificateRepository;
    @Mock StudentRepository studentRepository;
    @Mock StudentGuardianRepository studentGuardianRepository;
    @Mock EnrollmentRepository enrollmentRepository;
    @Mock ExamResultRepository examResultRepository;
    @Mock InvoiceRepository invoiceRepository;
    @Mock StudentResultService studentResultService;
    @Mock InstitutionService institutionService;
    @Mock DocumentTemplateService templateService;
    @Mock AuditService auditService;
    @Mock UserRepository userRepository;

    CertificateService service;
    Student student;
    Institution institution;

    @BeforeEach
    void setUp() {
        service = new CertificateService(
                certificateRepository, studentRepository, studentGuardianRepository,
                enrollmentRepository, examResultRepository, invoiceRepository,
                studentResultService, institutionService, templateService, auditService,
                new ActorNameResolver(userRepository));

        student = new Student();
        student.setId(1L);
        student.setStudentCode("2025-00001");
        student.setFullName("Tanvir Khan");
        student.setDateOfBirth(LocalDate.of(2015, 5, 18));

        institution = new Institution();
        institution.setId(1L);
        institution.setCode("MAIN");
        institution.setName("Mohakhali Model High School");
    }

    @Test
    void transferCertificateBlocksWhenDuesRemainUnlessOverridden() {
        Invoice unpaid = new Invoice();
        unpaid.setStatus(InvoiceStatus.UNPAID);
        unpaid.setDueAmount(new BigDecimal("1200.00"));

        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(institutionService.resolveOrDefault(1L)).thenReturn(institution);
        when(invoiceRepository.findByStudentId(1L)).thenReturn(List.of(unpaid));

        IssueCertificateRequest req = new IssueCertificateRequest(
                1L, 1L, CertificateType.TRANSFER_CERTIFICATE, null, null,
                null, null, "Body text", null, false);

        ApiException ex = assertThrows(ApiException.class, () -> service.issue(req, "admin"));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void issuesCertificateWithSerialAndVerificationCode() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(institutionService.resolveOrDefault(1L)).thenReturn(institution);
        when(invoiceRepository.findByStudentId(1L)).thenReturn(List.of());
        // BIZ-03: নম্বর আসে certificate_sequences counter থেকে, গুনে নয়
        when(certificateRepository.lastIssuedSequenceValue()).thenReturn(1L);
        when(studentGuardianRepository.findAllWithGuardian(1L)).thenReturn(List.of());
        when(enrollmentRepository.findAllByStudent(1L)).thenReturn(List.of());
        when(certificateRepository.saveAndFlush(any(IssuedCertificate.class))).thenAnswer(inv -> {
            IssuedCertificate c = inv.getArgument(0);
            c.setId(50L);
            return c;
        });

        IssueCertificateRequest req = new IssueCertificateRequest(
                1L, 1L, CertificateType.TESTIMONIAL, null, null,
                null, LocalDate.of(2025, 12, 20), "Certified that Tanvir...", null, false);

        CertificateSummary saved = service.issue(req, "admin");
        assertTrue(saved.duesCleared());
        assertEquals("TM-" + java.time.LocalDate.now().getYear() + "-0001", saved.serialNumber());
        assertTrue(saved.verificationCode().startsWith("VER-"));
        org.mockito.Mockito.verify(certificateRepository)
                .incrementCertificateSequence("TM-" + java.time.LocalDate.now().getYear());
    }

    @Test
    void issueResolvesNumericActorIdToFullName() {
        User actor = new User();
        actor.setId(77L);
        actor.setUsername("verify_staff");
        actor.setFullName("Verify Staff");
        when(userRepository.findById(77L)).thenReturn(Optional.of(actor));
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(institutionService.resolveOrDefault(1L)).thenReturn(institution);
        when(invoiceRepository.findByStudentId(1L)).thenReturn(List.of());
        when(certificateRepository.lastIssuedSequenceValue()).thenReturn(1L);
        when(studentGuardianRepository.findAllWithGuardian(1L)).thenReturn(List.of());
        when(enrollmentRepository.findAllByStudent(1L)).thenReturn(List.of());
        when(certificateRepository.saveAndFlush(any(IssuedCertificate.class))).thenAnswer(inv -> {
            IssuedCertificate c = inv.getArgument(0);
            c.setId(53L);
            return c;
        });

        IssueCertificateRequest req = new IssueCertificateRequest(
                1L, 1L, CertificateType.TESTIMONIAL, null, null,
                null, LocalDate.of(2025, 12, 20), "Certified that Tanvir...", null, false);

        CertificateSummary saved = service.issue(req, "77");
        assertEquals("Verify Staff", saved.issuedBy());
    }

    @Test
    void manualSerialInAutoFormatMovesCounterForward() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(institutionService.resolveOrDefault(1L)).thenReturn(institution);
        when(invoiceRepository.findByStudentId(1L)).thenReturn(List.of());
        when(studentGuardianRepository.findAllWithGuardian(1L)).thenReturn(List.of());
        when(enrollmentRepository.findAllByStudent(1L)).thenReturn(List.of());
        when(certificateRepository.saveAndFlush(any(IssuedCertificate.class))).thenAnswer(inv -> {
            IssuedCertificate c = inv.getArgument(0);
            c.setId(51L);
            return c;
        });
        int year = java.time.LocalDate.now().getYear();

        IssueCertificateRequest req = new IssueCertificateRequest(
                1L, 1L, CertificateType.TESTIMONIAL, null, null,
                "TM-" + year + "-0042", LocalDate.of(2025, 12, 20), "Body", null, false);

        CertificateSummary saved = service.issue(req, "admin");
        // BIZ-03: ম্যানুয়াল নম্বরটাই থাকে, আর counter ওটার নিচে থাকে না
        assertEquals("TM-" + year + "-0042", saved.serialNumber());
        org.mockito.Mockito.verify(certificateRepository).adoptCertificateSequence("TM-" + year, 42);
    }

    @Test
    void manualSerialNumberInCustomFormatDoesNotTouchCounter() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(institutionService.resolveOrDefault(1L)).thenReturn(institution);
        when(invoiceRepository.findByStudentId(1L)).thenReturn(List.of());
        when(studentGuardianRepository.findAllWithGuardian(1L)).thenReturn(List.of());
        when(enrollmentRepository.findAllByStudent(1L)).thenReturn(List.of());
        when(certificateRepository.saveAndFlush(any(IssuedCertificate.class))).thenAnswer(inv -> {
            IssuedCertificate c = inv.getArgument(0);
            c.setId(52L);
            return c;
        });

        IssueCertificateRequest req = new IssueCertificateRequest(
                1L, 1L, CertificateType.TRANSFER_CERTIFICATE, null, null,
                "TC-CUSTOM-9", LocalDate.of(2025, 12, 20), "Body", null, true);

        CertificateSummary saved = service.issue(req, "admin");
        assertEquals("TC-CUSTOM-9", saved.serialNumber());
        org.mockito.Mockito.verify(certificateRepository, org.mockito.Mockito.never())
                .adoptCertificateSequence(anyString(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void manualSerialNumberIsKeptAndCountedAsTaken() {
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
        when(institutionService.resolveOrDefault(1L)).thenReturn(institution);
        when(invoiceRepository.findByStudentId(1L)).thenReturn(List.of());
        when(certificateRepository.existsBySerialNumber("TC-CUSTOM-9")).thenReturn(true);

        IssueCertificateRequest req = new IssueCertificateRequest(
                1L, 1L, CertificateType.TRANSFER_CERTIFICATE, null, null,
                "TC-CUSTOM-9", LocalDate.of(2025, 12, 20), "Body", null, true);

        ApiException ex = assertThrows(ApiException.class, () -> service.issue(req, "admin"));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        org.mockito.Mockito.verify(certificateRepository, org.mockito.Mockito.never())
                .incrementCertificateSequence(anyString());
    }

    @Test
    void publicVerifyReflectsRevokedState() {
        IssuedCertificate cert = new IssuedCertificate();
        cert.setInstitution(institution);
        cert.setStudent(student);
        cert.setCertificateType(CertificateType.TESTIMONIAL);
        cert.setSerialNumber("TM-2025-0001");
        cert.setVerificationCode("VER-XYZ999");
        cert.setIssueDate(LocalDate.of(2025, 12, 20));
        cert.setStudentName("Tanvir Khan");
        cert.setStudentCode("2025-00001");
        cert.setRevoked(true);
        cert.setRevokedReason("Typo in name");

        when(certificateRepository.findByVerificationCodeWithInstitution("VER-XYZ999")).thenReturn(Optional.of(cert));

        PublicVerificationResponse res = service.verifyPublic("ver-xyz999");
        assertTrue(res.found());
        assertFalse(res.valid());
        assertTrue(res.revoked());
        assertEquals("Typo in name", res.revokedReason());
        assertEquals("Tanvir Khan", res.studentName());
        assertEquals("VER-XYZ999", res.verificationCode());
    }

    @Test
    void publicVerifyForUnknownCodeReturnsMinimalPayload() {
        when(certificateRepository.findByVerificationCodeWithInstitution("VER-NOTFOUND"))
                .thenReturn(Optional.empty());

        PublicVerificationResponse res = service.verifyPublic("ver-notfound");
        assertFalse(res.found());
        assertFalse(res.valid());
        assertEquals("VER-NOTFOUND", res.verificationCode());
        assertNull(res.studentName());
        assertNull(res.institutionName());
    }
}
