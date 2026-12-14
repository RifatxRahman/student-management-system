package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.AdminUserDtos.CreatedUserResponse;
import com.sms.studentmanagement.dto.AdminUserDtos.TemporaryPasswordResponse;
import com.sms.studentmanagement.dto.PeopleDtos.ChildLink;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianChildBrief;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianDetail;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianPortalAccountRequest;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianPortalCredentialsResponse;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianPortalInfo;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianRequest;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianResponse;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianSendSmsRequest;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianSmsLogItem;
import com.sms.studentmanagement.dto.UserResponse;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.entity.NotificationLog;
import com.sms.studentmanagement.entity.NotificationStatus;
import com.sms.studentmanagement.entity.NotificationType;
import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.GuardianRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.NotificationLogRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.UserRepository;
import com.sms.studentmanagement.util.Changes;
import com.sms.studentmanagement.util.DhakaTime;
import com.sms.studentmanagement.util.PhoneNumbers;
import com.sms.studentmanagement.util.SearchTerms;
import com.sms.studentmanagement.util.SmsCalculator;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GuardianService {

    private final GuardianRepository guardianRepository;
    private final StudentGuardianRepository studentGuardianRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AcademicSessionRepository sessionRepository;
    private final InvoiceRepository invoiceRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final UserRepository userRepository;
    private final AdminUserService adminUserService;
    private final AuditService auditService;

    @Transactional(readOnly = true)
    public List<GuardianResponse> search(String q, Long sessionId, Long classId, Long sectionId) {
        String term = SearchTerms.clean(q);
        boolean enrolledFilter = sessionId != null || classId != null || sectionId != null;

        List<Guardian> guardians = guardianRepository.searchAdvanced(
                term, enrolledFilter, sessionId, classId, sectionId,
                EnrollmentStatus.ACTIVE, PageRequest.of(0, 50));

        if (guardians.isEmpty()) {
            return List.of();
        }

        Long effectiveSessionId = sessionId != null
                ? sessionId
                : sessionRepository.findByActiveTrue().map(AcademicSession::getId).orElse(null);

        List<Long> guardianIds = guardians.stream().map(Guardian::getId).toList();
        Map<Long, List<StudentGuardian>> linksByGuardian = new HashMap<>();
        List<Long> studentIds = new ArrayList<>();
        for (Guardian g : guardians) {
            for (StudentGuardian sg : studentGuardianRepository.findAllForGuardian(g.getId())) {
                linksByGuardian.computeIfAbsent(g.getId(), k -> new ArrayList<>()).add(sg);
                studentIds.add(sg.getStudent().getId());
            }
        }

        Map<Long, Enrollment> enrollmentByStudent = new HashMap<>();
        if (effectiveSessionId != null && !studentIds.isEmpty()) {
            for (Enrollment e : enrollmentRepository.findForStudents(
                    studentIds.stream().distinct().toList(), effectiveSessionId, EnrollmentStatus.ACTIVE)) {
                enrollmentByStudent.put(e.getStudent().getId(), e);
            }
        }

        return guardians.stream().map(g -> {
            List<GuardianChildBrief> children = linksByGuardian.getOrDefault(g.getId(), List.of()).stream()
                    .map(sg -> {
                        Enrollment en = enrollmentByStudent.get(sg.getStudent().getId());
                        return new GuardianChildBrief(
                                sg.getStudent().getId(),
                                sg.getStudent().getStudentCode(),
                                sg.getStudent().getFullName(),
                                en == null ? null : en.getSchoolClass().getName(),
                                en == null ? null : en.getSection().getName(),
                                en == null ? null : en.getRollNumber(),
                                sg.getRelation(),
                                sg.isPrimaryContact(),
                                sg.isEmergencyContact());
                    })
                    .toList();
            return GuardianResponse.from(g, children);
        }).toList();
    }

    @Transactional(readOnly = true)
    public GuardianDetail get(Long id) {
        Guardian guardian = find(id);
        List<StudentGuardian> links = studentGuardianRepository.findAllForGuardian(id);
        Long activeSessionId = sessionRepository.findByActiveTrue().map(AcademicSession::getId).orElse(null);

        List<Long> studentIds = links.stream().map(l -> l.getStudent().getId()).distinct().toList();
        Map<Long, Enrollment> enrollmentByStudent = new HashMap<>();
        if (activeSessionId != null && !studentIds.isEmpty()) {
            for (Enrollment e : enrollmentRepository.findForStudents(studentIds, activeSessionId, EnrollmentStatus.ACTIVE)) {
                enrollmentByStudent.put(e.getStudent().getId(), e);
            }
        }

        Map<Long, BigDecimal> duesByStudent = new HashMap<>();
        if (!studentIds.isEmpty()) {
            for (Object[] row : invoiceRepository.sumUnpaidDuesByStudentIds(studentIds)) {
                duesByStudent.put((Long) row[0], (BigDecimal) row[1]);
            }
        }

        List<ChildLink> children = links.stream()
                .map(link -> {
                    Enrollment en = enrollmentByStudent.get(link.getStudent().getId());
                    return new ChildLink(
                            link.getStudent().getId(),
                            link.getStudent().getStudentCode(),
                            link.getStudent().getFullName(),
                            link.getRelation(),
                            link.isPrimaryContact(),
                            link.isEmergencyContact(),
                            en == null ? null : en.getSchoolClass().getName(),
                            en == null ? null : en.getSection().getName(),
                            en == null ? null : en.getRollNumber(),
                            duesByStudent.getOrDefault(link.getStudent().getId(), BigDecimal.ZERO));
                })
                .toList();

        List<GuardianSmsLogItem> logs = notificationLogRepository
                .findRecentByGuardianId(id, PageRequest.of(0, 30))
                .stream()
                .map(n -> new GuardianSmsLogItem(
                        n.getId(),
                        n.getStudent() != null ? n.getStudent().getFullName() : null,
                        n.getPhone(),
                        n.getNotificationType().getBanglaLabel(),
                        n.getMessage(),
                        n.getStatus().name(),
                        n.getCreatedAt()))
                .toList();

        User portalUser = guardian.getUser();
        GuardianPortalInfo portalAccount = portalUser == null
                ? null
                : new GuardianPortalInfo(
                        portalUser.getId(),
                        portalUser.getUsername(),
                        portalUser.getStatus().name());

        return new GuardianDetail(GuardianResponse.from(guardian), children, logs, portalAccount);
    }

    @Transactional
    public GuardianResponse create(GuardianRequest request) {
        Guardian guardian = new Guardian();
        guardian.setFullName(request.fullName().trim());
        guardian.setPhone(PhoneNumbers.normalize(request.phone()));
        guardian.setAltPhone(PhoneNumbers.normalize(request.altPhone()));
        guardian.setEmail(blankToNull(request.email()));
        guardian.setAddress(blankToNull(request.address()));
        guardian.setFullNameEn(blankToNull(request.fullNameEn()));
        guardian.setNid(blankToNull(request.nid()));
        guardian.setOccupation(blankToNull(request.occupation()));
        guardian.setPermanentAddress(blankToNull(request.permanentAddress()));
        guardianRepository.saveAndFlush(guardian);

        auditService.log("GUARDIAN_CREATED", "GUARDIAN", guardian.getId(), guardian.getFullName());
        return GuardianResponse.from(guardian);
    }

    @Transactional
    public GuardianResponse update(Long id, GuardianRequest request) {
        Guardian guardian = find(id);
        String fullName = request.fullName().trim();
        String phone = PhoneNumbers.normalize(request.phone());
        String altPhone = PhoneNumbers.normalize(request.altPhone());
        String email = blankToNull(request.email());
        String address = blankToNull(request.address());
        String fullNameEn = blankToNull(request.fullNameEn());
        String nid = blankToNull(request.nid());
        String occupation = blankToNull(request.occupation());
        String permanentAddress = blankToNull(request.permanentAddress());

        Changes changes = new Changes()
                .track("নাম", guardian.getFullName(), fullName)
                .track("ফোন", guardian.getPhone(), phone)
                .track("বিকল্প ফোন", guardian.getAltPhone(), altPhone)
                .track("ইমেইল", guardian.getEmail(), email)
                .track("ঠিকানা", guardian.getAddress(), address)
                .track("পেশা", guardian.getOccupation(), occupation)
                .track("এনআইডি", guardian.getNid(), nid);

        guardian.setFullName(fullName);
        guardian.setPhone(phone);
        guardian.setAltPhone(altPhone);
        guardian.setEmail(email);
        guardian.setAddress(address);
        guardian.setFullNameEn(fullNameEn);
        guardian.setNid(nid);
        guardian.setOccupation(occupation);
        guardian.setPermanentAddress(permanentAddress);
        guardianRepository.flush();

        if (!changes.isEmpty()) {
            auditService.log("GUARDIAN_UPDATED", "GUARDIAN", id, changes.describe());
        }
        return GuardianResponse.from(guardian);
    }

    @Transactional
    public GuardianSmsLogItem sendSms(Long guardianId, GuardianSendSmsRequest req) {
        Guardian guardian = find(guardianId);
        List<StudentGuardian> links = studentGuardianRepository.findAllForGuardian(guardianId);
        if (links.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "এই অভিভাবকের সাথে কোনো শিক্ষার্থী যুক্ত নেই");
        }
        StudentGuardian chosen = req.studentId() != null
                ? links.stream()
                        .filter(l -> l.getStudent().getId().equals(req.studentId()))
                        .findFirst()
                        .orElse(links.get(0))
                : links.get(0);

        String msg = req.message().trim();
        NotificationLog log = new NotificationLog();
        log.setGuardian(guardian);
        log.setStudent(chosen.getStudent());
        log.setNotificationType(NotificationType.ANNOUNCEMENT);
        log.setEventDate(DhakaTime.today());
        log.setPhone(guardian.getPhone());
        log.setMessage(msg);
        log.setLanguage("BN");
        log.setSmsParts(SmsCalculator.calculateParts(msg));
        log.setStatus(NotificationStatus.PENDING);
        notificationLogRepository.saveAndFlush(log);

        auditService.log("GUARDIAN_SMS_QUEUED", "GUARDIAN", guardianId, guardian.getPhone());
        return new GuardianSmsLogItem(
                log.getId(),
                chosen.getStudent().getFullName(),
                log.getPhone(),
                log.getNotificationType().getBanglaLabel(),
                log.getMessage(),
                log.getStatus().name(),
                log.getCreatedAt());
    }

    @Transactional
    public GuardianPortalCredentialsResponse createPortalAccount(
            Long guardianId, GuardianPortalAccountRequest request) {
        Guardian guardian = find(guardianId);
        if (guardian.getUser() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "এই অভিভাবকের পোর্টাল অ্যাকাউন্ট আগে থেকেই আছে");
        }
        String username = (request != null && request.username() != null && !request.username().isBlank())
                ? request.username().trim()
                : guardian.getPhone();
        if (username == null || username.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "পোর্টাল ইউজারনেম বা মোবাইল নম্বর প্রয়োজন");
        }

        CreatedUserResponse created = adminUserService.create(username, guardian.getFullName(), Role.GUARDIAN);
        User user = userRepository.findById(created.user().id())
                .orElseThrow(() -> new NotFoundException("ব্যবহারকারী পাওয়া যায়নি"));
        guardian.setUser(user);
        guardianRepository.save(guardian);

        auditService.log("GUARDIAN_PORTAL_CREATED", "GUARDIAN", guardianId, user.getUsername());
        // SEC-10: পাসওয়ার্ড নয়, একবার ব্যবহারযোগ্য token ফেরত যায়
        return new GuardianPortalCredentialsResponse(
                user.getId(),
                user.getUsername(),
                created.revealToken(),
                created.expiresInSeconds(),
                user.getStatus().name());
    }

    @Transactional
    public GuardianPortalCredentialsResponse resetPortalPassword(Long guardianId) {
        Guardian guardian = find(guardianId);
        User user = guardian.getUser();
        if (user == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "এই অভিভাবকের কোনো পোর্টাল অ্যাকাউন্ট নেই");
        }
        TemporaryPasswordResponse ticket = adminUserService.resetPassword(user.getId());
        auditService.log("GUARDIAN_PORTAL_PASSWORD_RESET", "GUARDIAN", guardianId, user.getUsername());
        // SEC-10: পাসওয়ার্ড নয়, একবার ব্যবহারযোগ্য token ফেরত যায়
        return new GuardianPortalCredentialsResponse(
                user.getId(),
                user.getUsername(),
                ticket.revealToken(),
                ticket.expiresInSeconds(),
                user.getStatus().name());
    }

    @Transactional
    public GuardianPortalInfo togglePortalStatus(Long guardianId) {
        Guardian guardian = find(guardianId);
        User user = guardian.getUser();
        if (user == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "এই অভিভাবকের কোনো পোর্টাল অ্যাকাউন্ট নেই");
        }
        UserResponse updated = user.getStatus() == UserStatus.ACTIVE
                ? adminUserService.deactivate(user.getId(), -1L)
                : adminUserService.activate(user.getId());
        auditService.log("GUARDIAN_PORTAL_STATUS_CHANGED", "GUARDIAN", guardianId,
                user.getUsername() + " -> " + updated.status().name());
        return new GuardianPortalInfo(updated.id(), updated.username(), updated.status().name());
    }

    private Guardian find(Long id) {
        return guardianRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("অভিভাবক পাওয়া যায়নি"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
