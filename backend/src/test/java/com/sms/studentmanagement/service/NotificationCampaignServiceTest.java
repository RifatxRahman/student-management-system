package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.config.InstitutionProperties;
import com.sms.studentmanagement.dto.CampaignDtos.CampaignResponse;
import com.sms.studentmanagement.dto.CampaignDtos.NotificationTemplateRequest;
import com.sms.studentmanagement.dto.CampaignDtos.NotificationTemplateResponse;
import com.sms.studentmanagement.dto.CampaignDtos.PreviewPlaceholderRequest;
import com.sms.studentmanagement.dto.CampaignDtos.PreviewPlaceholderResponse;
import com.sms.studentmanagement.dto.CampaignDtos.SendCampaignRequest;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.entity.InvoiceStatus;
import com.sms.studentmanagement.entity.NotificationAudience;
import com.sms.studentmanagement.entity.NotificationCampaign;
import com.sms.studentmanagement.entity.NotificationChannel;
import com.sms.studentmanagement.entity.NotificationLog;
import com.sms.studentmanagement.entity.NotificationTemplate;
import com.sms.studentmanagement.entity.NotificationType;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.NotificationCampaignRepository;
import com.sms.studentmanagement.repository.NotificationLogRepository;
import com.sms.studentmanagement.repository.NotificationTemplateRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.UserRepository;
import java.math.BigDecimal;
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
class NotificationCampaignServiceTest {

    @Mock
    NotificationTemplateRepository templateRepository;

    @Mock
    NotificationCampaignRepository campaignRepository;

    @Mock
    NotificationLogRepository logRepository;

    @Mock
    StudentGuardianRepository studentGuardianRepository;

    @Mock
    EnrollmentRepository enrollmentRepository;

    @Mock
    AcademicSessionRepository sessionRepository;

    @Mock
    SchoolClassRepository classRepository;

    @Mock
    SectionRepository sectionRepository;

    @Mock
    InvoiceRepository invoiceRepository;

    @Mock
    SmsSender smsSender;

    @Mock
    AuditService auditService;

    @Mock
    UserRepository userRepository;

    InstitutionProperties institutionProperties;
    NotificationCampaignService service;

    @BeforeEach
    void setUp() {
        institutionProperties = new InstitutionProperties();
        institutionProperties.setName("অগ্রণী উচ্চ বিদ্যালয়");

        service = new NotificationCampaignService(
                templateRepository,
                campaignRepository,
                logRepository,
                studentGuardianRepository,
                enrollmentRepository,
                sessionRepository,
                classRepository,
                sectionRepository,
                invoiceRepository,
                smsSender,
                auditService,
                institutionProperties,
                new ActorNameResolver(userRepository)
        );
    }

    @Test
    void createTemplate_success() {
        NotificationTemplateRequest req = new NotificationTemplateRequest(
                "বকেয়া ফি তাগাদা",
                "FEE_DUE_BN",
                NotificationChannel.SMS,
                NotificationType.FEE_DUE,
                null,
                "প্রিয় {student_name}, আপনার বকেয়া ৳{due_amount}।",
                "student_name,due_amount",
                true
        );

        when(templateRepository.existsByNameIgnoreCase("বকেয়া ফি তাগাদা")).thenReturn(false);
        when(templateRepository.existsByCodeIgnoreCase("FEE_DUE_BN")).thenReturn(false);
        when(templateRepository.save(any(NotificationTemplate.class))).thenAnswer(i -> {
            NotificationTemplate t = i.getArgument(0);
            t.setId(1L);
            return t;
        });

        NotificationTemplateResponse res = service.createTemplate(req);
        assertNotNull(res);
        assertEquals(1L, res.id());
        assertEquals("FEE_DUE_BN", res.code());
        assertEquals(NotificationType.FEE_DUE, res.category());
        verify(auditService).log(any(), any(), any(), any());
    }

    @Test
    void createTemplate_duplicateCode_throwsConflict() {
        NotificationTemplateRequest req = new NotificationTemplateRequest(
                "বকেয়া ফি তাগাদা", "FEE_DUE_BN", NotificationChannel.SMS,
                NotificationType.FEE_DUE, null, "টেক্সট", null, true
        );
        when(templateRepository.existsByNameIgnoreCase("বকেয়া ফি তাগাদা")).thenReturn(false);
        when(templateRepository.existsByCodeIgnoreCase("FEE_DUE_BN")).thenReturn(true);

        ApiException ex = assertThrows(ApiException.class, () -> service.createTemplate(req));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        verify(templateRepository, never()).save(any());
    }

    @Test
    void previewPlaceholder_rendersAllVariablesCorrectly() {
        PreviewPlaceholderRequest req = new PreviewPlaceholderRequest(
                "প্রিয় অভিভাবক, {student_name} ({class_name})-এর বকেয়া ৳{due_amount}। - {school_name}", null
        );

        PreviewPlaceholderResponse res = service.previewPlaceholder(req);
        assertNotNull(res);
        assertTrue(res.renderedMessage().contains("সাকিব আল হাসান"));
        assertTrue(res.renderedMessage().contains("১০ম শ্রেণি"));
        assertTrue(res.renderedMessage().contains("১,৫০০"));
        assertTrue(res.renderedMessage().contains("অগ্রণী উচ্চ বিদ্যালয়"));
        assertTrue(res.characterCount() > 0);
        assertTrue(res.smsParts() >= 1);
        assertTrue(res.language().contains("BN"));
    }

    @Test
    void sendCampaign_toFeeDefaulters_dispatchesPersonalizedSms() {
        AcademicSession session = new AcademicSession();
        session.setId(1L);
        session.setName("2026");

        SchoolClass sc = new SchoolClass();
        sc.setName("Class 9");

        Section sec = new Section();
        sec.setName("A");

        Student student = new Student();
        student.setId(10L);
        student.setStudentCode("STU-10");
        student.setFullName("মুরাদ হোসেন");
        student.setPhone("01711223344");

        Guardian guardian = new Guardian();
        guardian.setId(20L);
        guardian.setFullName("বুলবুল আহমেদ");
        guardian.setPhone("01811223344");

        StudentGuardian sg = new StudentGuardian();
        sg.setStudent(student);
        sg.setGuardian(guardian);
        sg.setPrimaryContact(true);

        List<StudentGuardian> guardianLinks = new ArrayList<>();
        guardianLinks.add(sg);

        Invoice inv = new Invoice();
        inv.setId(100L);
        inv.setStudent(student);
        inv.setSchoolClass(sc);
        inv.setSection(sec);
        inv.setDueAmount(new BigDecimal("2500.00"));
        inv.setStatus(InvoiceStatus.UNPAID);

        List<Invoice> invoiceList = new ArrayList<>();
        invoiceList.add(inv);

        when(sessionRepository.findByActiveTrue()).thenReturn(Optional.of(session));
        when(invoiceRepository.searchInvoices(1L, null, null, null, null, null)).thenReturn(invoiceList);
        when(studentGuardianRepository.findAllWithGuardian(10L)).thenReturn(guardianLinks);

        when(campaignRepository.save(any(NotificationCampaign.class))).thenAnswer(i -> {
            NotificationCampaign c = i.getArgument(0);
            if (c.getId() == null) c.setId(5L);
            return c;
        });

        SendCampaignRequest req = new SendCampaignRequest(
                "বকেয়া ফি তাগাদা ক্যাম্পেইন",
                NotificationChannel.SMS,
                NotificationAudience.FEE_DEFAULTERS,
                null,
                null,
                null,
                "প্রিয় অভিভাবক, {student_name}-এর ৳{due_amount} বকেয়া আছে।",
                null
        );

        CampaignResponse res = service.sendCampaign(req, "accountant");

        assertNotNull(res);
        assertEquals(5L, res.id());
        assertEquals(1, res.totalRecipients());
        assertEquals(1, res.sentCount());
        assertEquals(0, res.failedCount());

        verify(smsSender).send(eq("01811223344"), eq("প্রিয় অভিভাবক, মুরাদ হোসেন-এর ৳2500.00 বকেয়া আছে।"));
        verify(logRepository).save(any(NotificationLog.class));
        verify(auditService).log(any(), any(), any(), any());
    }

    @Test
    void sendCampaign_resolvesNumericActorIdToFullName() {
        AcademicSession session = new AcademicSession();
        session.setId(1L);
        session.setName("2026");

        SchoolClass sc = new SchoolClass();
        sc.setName("Class 9");

        Section sec = new Section();
        sec.setName("A");

        Student student = new Student();
        student.setId(10L);
        student.setStudentCode("STU-10");
        student.setFullName("মুরাদ হোসেন");
        student.setPhone("01711223344");

        Guardian guardian = new Guardian();
        guardian.setId(20L);
        guardian.setFullName("বুলবুল আহমেদ");
        guardian.setPhone("01811223344");

        StudentGuardian sg = new StudentGuardian();
        sg.setStudent(student);
        sg.setGuardian(guardian);
        sg.setPrimaryContact(true);

        List<StudentGuardian> guardianLinks = new ArrayList<>();
        guardianLinks.add(sg);

        Invoice inv = new Invoice();
        inv.setId(100L);
        inv.setStudent(student);
        inv.setSchoolClass(sc);
        inv.setSection(sec);
        inv.setDueAmount(new BigDecimal("2500.00"));
        inv.setStatus(InvoiceStatus.UNPAID);

        List<Invoice> invoiceList = new ArrayList<>();
        invoiceList.add(inv);

        User actor = new User();
        actor.setId(79L);
        actor.setUsername("verify_staff");
        actor.setFullName("Verify Staff");
        when(userRepository.findById(79L)).thenReturn(Optional.of(actor));
        when(sessionRepository.findByActiveTrue()).thenReturn(Optional.of(session));
        when(invoiceRepository.searchInvoices(1L, null, null, null, null, null)).thenReturn(invoiceList);
        when(studentGuardianRepository.findAllWithGuardian(10L)).thenReturn(guardianLinks);
        when(campaignRepository.save(any(NotificationCampaign.class))).thenAnswer(i -> {
            NotificationCampaign c = i.getArgument(0);
            if (c.getId() == null) c.setId(6L);
            return c;
        });

        SendCampaignRequest req = new SendCampaignRequest(
                "বকেয়া ফি তাগাদা ক্যাম্পেইন",
                NotificationChannel.SMS,
                NotificationAudience.FEE_DEFAULTERS,
                null,
                null,
                null,
                "প্রিয় অভিভাবক, {student_name}-এর ৳{due_amount} বকেয়া আছে।",
                null
        );

        CampaignResponse res = service.sendCampaign(req, "79");

        assertNotNull(res);
        assertEquals("Verify Staff", res.createdBy());
    }

    @Test
    void scheduleCampaign_future_savesScheduledWithoutSending() {
        AcademicSession session = new AcademicSession();
        session.setId(1L);

        SchoolClass sc = new SchoolClass();
        sc.setName("Class 9");
        Section sec = new Section();
        sec.setName("A");

        Student student = new Student();
        student.setId(10L);
        student.setFullName("মুরাদ হোসেন");
        Guardian guardian = new Guardian();
        guardian.setId(20L);
        guardian.setPhone("01811223344");
        StudentGuardian sg = new StudentGuardian();
        sg.setStudent(student);
        sg.setGuardian(guardian);
        List<StudentGuardian> links = new ArrayList<>();
        links.add(sg);

        Invoice inv = new Invoice();
        inv.setStudent(student);
        inv.setSchoolClass(sc);
        inv.setSection(sec);
        inv.setDueAmount(new BigDecimal("2500.00"));
        inv.setStatus(InvoiceStatus.UNPAID);
        List<Invoice> invoices = new ArrayList<>();
        invoices.add(inv);

        java.time.LocalDateTime future = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Dhaka"))
                .plusDays(1).withSecond(0).withNano(0);

        when(sessionRepository.findByActiveTrue()).thenReturn(Optional.of(session));
        when(invoiceRepository.searchInvoices(1L, null, null, null, null, null)).thenReturn(invoices);
        when(studentGuardianRepository.findAllWithGuardian(10L)).thenReturn(links);
        when(campaignRepository.save(any(NotificationCampaign.class))).thenAnswer(i -> {
            NotificationCampaign c = i.getArgument(0);
            if (c.getId() == null) c.setId(8L);
            return c;
        });

        SendCampaignRequest req = new SendCampaignRequest(
                "ভবিষ্যতের ক্যাম্পেইন", NotificationChannel.SMS,
                NotificationAudience.FEE_DEFAULTERS, null, null, null,
                "প্রিয় অভিভাবক, {student_name}-এর ৳{due_amount} বকেয়া আছে।", future);

        CampaignResponse res = service.sendCampaign(req, "admin");

        assertEquals(8L, res.id());
        assertEquals(com.sms.studentmanagement.entity.CampaignStatus.SCHEDULED, res.status());
        assertEquals(future, res.scheduledAt());
        assertEquals(1, res.totalRecipients());
        assertEquals(0, res.sentCount());
        verify(smsSender, never()).send(any(), any());
        verify(logRepository, never()).save(any(NotificationLog.class));
        verify(auditService).log(eq("NOTIFICATION_CAMPAIGN_SCHEDULED"), any(), any(), any());
    }

    @Test
    void scheduleCampaign_past_throwsBadRequest() {
        java.time.LocalDateTime past = java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Dhaka"))
                .minusMinutes(5);
        SendCampaignRequest req = new SendCampaignRequest(
                "পুরোনো সময়", NotificationChannel.SMS, NotificationAudience.ALL,
                null, null, null, "বার্তা", past);

        ApiException ex = assertThrows(ApiException.class, () -> service.sendCampaign(req, "admin"));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        verify(campaignRepository, never()).save(any());
    }

    @Test
    void cancelScheduled_setsCancelledAndRejectsNonScheduled() {
        NotificationCampaign campaign = new NotificationCampaign();
        campaign.setId(9L);
        campaign.setTitle("পরে পাঠানোর ক্যাম্পেইন");
        campaign.setChannel(NotificationChannel.SMS);
        campaign.setTargetAudience(NotificationAudience.ALL);
        campaign.setCreatedBy("admin");
        campaign.setStatus(com.sms.studentmanagement.entity.CampaignStatus.SCHEDULED);
        when(campaignRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(campaign));
        when(campaignRepository.save(any(NotificationCampaign.class))).thenAnswer(i -> i.getArgument(0));

        CampaignResponse res = service.cancelScheduled(9L);

        assertEquals(com.sms.studentmanagement.entity.CampaignStatus.CANCELLED, res.status());
        assertNotNull(campaign.getCancelledAt());
        verify(auditService).log(any(), any(), any(), any());

        NotificationCampaign sent = new NotificationCampaign();
        sent.setId(10L);
        sent.setStatus(com.sms.studentmanagement.entity.CampaignStatus.SENT);
        when(campaignRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(sent));

        ApiException ex = assertThrows(ApiException.class, () -> service.cancelScheduled(10L));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
    }

    @Test
    void executeScheduled_dueCampaign_sendsSmsAndMarksSent() {
        AcademicSession session = new AcademicSession();
        session.setId(1L);
        SchoolClass sc = new SchoolClass();
        sc.setName("Class 9");
        Section sec = new Section();
        sec.setName("A");
        Student student = new Student();
        student.setId(10L);
        student.setFullName("মুরাদ হোসেন");
        Guardian guardian = new Guardian();
        guardian.setId(20L);
        guardian.setPhone("01811223344");
        StudentGuardian sg = new StudentGuardian();
        sg.setStudent(student);
        sg.setGuardian(guardian);
        List<StudentGuardian> links = new ArrayList<>();
        links.add(sg);
        Invoice inv = new Invoice();
        inv.setStudent(student);
        inv.setSchoolClass(sc);
        inv.setSection(sec);
        inv.setDueAmount(new BigDecimal("2500.00"));
        inv.setStatus(InvoiceStatus.UNPAID);
        List<Invoice> invoices = new ArrayList<>();
        invoices.add(inv);

        NotificationCampaign campaign = new NotificationCampaign();
        campaign.setId(11L);
        campaign.setTitle("নির্ধারিত ক্যাম্পেইন");
        campaign.setChannel(NotificationChannel.SMS);
        campaign.setTargetAudience(NotificationAudience.FEE_DEFAULTERS);
        campaign.setMessage("প্রিয় অভিভাবক, {student_name}-এর ৳{due_amount} বকেয়া আছে।");
        campaign.setStatus(com.sms.studentmanagement.entity.CampaignStatus.SCHEDULED);
        campaign.setScheduledAt(java.time.LocalDateTime.now(java.time.ZoneId.of("Asia/Dhaka")).minusMinutes(2));

        when(campaignRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(campaign));
        when(sessionRepository.findByActiveTrue()).thenReturn(Optional.of(session));
        when(invoiceRepository.searchInvoices(1L, null, null, null, null, null)).thenReturn(invoices);
        when(studentGuardianRepository.findAllWithGuardian(10L)).thenReturn(links);
        when(campaignRepository.save(any(NotificationCampaign.class))).thenAnswer(i -> i.getArgument(0));

        CampaignResponse res = service.executeScheduled(11L);

        assertNotNull(res);
        assertEquals(com.sms.studentmanagement.entity.CampaignStatus.SENT, res.status());
        assertEquals(1, res.sentCount());
        assertNotNull(campaign.getExecutedAt());
        verify(smsSender).send(eq("01811223344"),
                eq("প্রিয় অভিভাবক, মুরাদ হোসেন-এর ৳2500.00 বকেয়া আছে।"));
    }
}
