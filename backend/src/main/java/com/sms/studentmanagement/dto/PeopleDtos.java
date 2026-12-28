package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.entity.AuditLog;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Gender;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.entity.GuardianRelation;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentStatus;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.TeacherAssignment;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class PeopleDtos {

    private PeopleDtos() {
    }

    // ---------- শিক্ষক ----------
    public record TeacherRequest(
            String employeeId,
            @NotBlank @Size(max = 100) String fullName,
            @Size(max = 30) String phone,
            @Email @Size(max = 100) String email,
            @Size(max = 100) String designation,
            @Size(max = 150) String qualification,
            LocalDate joiningDate,
            @Size(max = 200) String address,
            Long userId) {
    }

    public record TeacherResponse(
            Long id,
            String employeeId,
            Long userId,
            String username,
            String fullName,
            String phone,
            String email,
            String designation,
            String qualification,
            LocalDate joiningDate,
            String photoPath,
            String address,
            boolean active) {

        public static TeacherResponse from(Teacher t) {
            return new TeacherResponse(
                    t.getId(),
                    t.getEmployeeId(),
                    t.getUser() == null ? null : t.getUser().getId(),
                    t.getUser() == null ? null : t.getUser().getUsername(),
                    t.getFullName(),
                    t.getPhone(),
                    t.getEmail(),
                    t.getDesignation(),
                    t.getQualification(),
                    t.getJoiningDate(),
                    t.getPhotoPath(),
                    t.getAddress(),
                    t.isActive());
        }
    }

    public record AssignmentRequest(
            @NotNull Long sessionId, @NotNull Long sectionId, @NotNull Long subjectId) {
    }

    public record AssignmentResponse(
            Long id, Long sessionId, String sessionName, Long classId, String className,
            Long sectionId, String sectionName, Long subjectId, String subjectName, String subjectCode) {

        public static AssignmentResponse from(TeacherAssignment a) {
            return new AssignmentResponse(
                    a.getId(),
                    a.getSession().getId(), a.getSession().getName(),
                    a.getSection().getSchoolClass().getId(), a.getSection().getSchoolClass().getName(),
                    a.getSection().getId(), a.getSection().getName(),
                    a.getSubject().getId(), a.getSubject().getName(), a.getSubject().getCode());
        }
    }

    // ---------- অভিভাবক ----------
    public record GuardianRequest(
            @NotBlank @Size(max = 100) String fullName,
            @NotBlank @Size(max = 30) String phone,
            @Size(max = 30) String altPhone,
            @Email @Size(max = 100) String email,
            @Size(max = 255) String address,
            @Size(max = 120) String fullNameEn,
            @Size(max = 30) String nid,
            @Size(max = 80) String occupation,
            @Size(max = 255) String permanentAddress) {

        public GuardianRequest(String fullName, String phone, String altPhone, String email, String address) {
            this(fullName, phone, altPhone, email, address, null, null, null, null);
        }
    }

    public record GuardianChildBrief(
            Long studentId,
            String studentCode,
            String fullName,
            String className,
            String sectionName,
            Integer rollNumber,
            GuardianRelation relation,
            boolean primary,
            boolean emergency) {
    }

    public record GuardianResponse(
            Long id, String fullName, String phone, String altPhone, String email, String address,
            String fullNameEn, String nid, String occupation, String permanentAddress,
            int childrenCount, List<GuardianChildBrief> children) {

        public GuardianResponse(Long id, String fullName, String phone, String altPhone, String email, String address) {
            this(id, fullName, phone, altPhone, email, address, null, null, null, null, 0, List.of());
        }

        public static GuardianResponse from(Guardian g) {
            return from(g, List.of());
        }

        public static GuardianResponse from(Guardian g, List<GuardianChildBrief> children) {
            return new GuardianResponse(
                    g.getId(), g.getFullName(), g.getPhone(), g.getAltPhone(), g.getEmail(), g.getAddress(),
                    g.getFullNameEn(), g.getNid(), g.getOccupation(), g.getPermanentAddress(),
                    children.size(), children);
        }
    }

    public record ChildLink(
            Long studentId, String studentCode, String fullName, GuardianRelation relation, boolean primary,
            boolean emergency, String className, String sectionName, Integer rollNumber,
            java.math.BigDecimal outstandingDue) {

        public ChildLink(Long studentId, String studentCode, String fullName, GuardianRelation relation, boolean primary) {
            this(studentId, studentCode, fullName, relation, primary, false, null, null, null, java.math.BigDecimal.ZERO);
        }
    }

    public record GuardianSmsLogItem(
            Long id, String studentName, String phone, String typeLabel, String message,
            String status, Instant createdAt) {
    }

    public record GuardianPortalInfo(
            Long userId, String username, String status) {
    }

    public record GuardianPortalAccountRequest(
            @Size(max = 50) String username) {
    }

    public record GuardianPortalCredentialsResponse(
            Long userId, String username, String revealToken, long expiresInSeconds, String status) {
    }

    public record GuardianDetail(
            GuardianResponse guardian,
            List<ChildLink> children,
            List<GuardianSmsLogItem> communications,
            GuardianPortalInfo portalAccount) {

        public GuardianDetail(GuardianResponse guardian, List<ChildLink> children) {
            this(guardian, children, List.of(), null);
        }

        public GuardianDetail(
                GuardianResponse guardian, List<ChildLink> children, List<GuardianSmsLogItem> communications) {
            this(guardian, children, communications, null);
        }
    }

    public record GuardianSendSmsRequest(
            @NotBlank @Size(max = 500) String message,
            Long studentId) {
    }

    // ---------- শিক্ষার্থী ----------
    public record StudentCreateRequest(
            @NotBlank @Size(max = 100) String fullName,
            @NotNull @Past LocalDate dateOfBirth,
            @NotNull Gender gender,
            @Size(max = 30) String phone,
            @Size(max = 255) String address,
            LocalDate admissionDate,
            Long guardianId,
            GuardianRelation guardianRelation,
            @Size(max = 100) String guardianName,
            @Size(max = 30) String guardianPhone,
            @Size(max = 120) String fullNameEn,
            @Size(max = 30) String birthRegNo,
            @Size(max = 30) String religion,
            @Size(max = 10) String bloodGroup,
            @Size(max = 100) String fatherName,
            @Size(max = 30) String fatherNid,
            @Size(max = 80) String fatherOccupation,
            @Size(max = 30) String fatherPhone,
            @Size(max = 100) String motherName,
            @Size(max = 30) String motherNid,
            @Size(max = 80) String motherOccupation,
            @Size(max = 30) String motherPhone,
            @Size(max = 30) String admissionType,
            @Size(max = 200) String previousSchool,
            @Size(max = 50) String tcNumber,
            String extraJson,
            boolean emergencyContact) {

        public StudentCreateRequest(
                String fullName, LocalDate dateOfBirth, Gender gender,
                String phone, String address, LocalDate admissionDate,
                Long guardianId, GuardianRelation guardianRelation) {
            this(fullName, dateOfBirth, gender, phone, address, admissionDate,
                    guardianId, guardianRelation,
                    null, null, null, null, null, null,
                    null, null, null, null,
                    null, null, null, null,
                    null, null, null, null, true);
        }

        public StudentCreateRequest(
                String fullName, LocalDate dateOfBirth, Gender gender,
                String phone, String address, LocalDate admissionDate,
                Long guardianId, GuardianRelation guardianRelation,
                String guardianName, String guardianPhone, String fullNameEn, String birthRegNo,
                String religion, String bloodGroup, String fatherName, String fatherNid,
                String fatherOccupation, String fatherPhone, String motherName, String motherNid,
                String motherOccupation, String motherPhone, String admissionType,
                String previousSchool, String tcNumber, String extraJson) {
            this(fullName, dateOfBirth, gender, phone, address, admissionDate,
                    guardianId, guardianRelation, guardianName, guardianPhone, fullNameEn, birthRegNo,
                    religion, bloodGroup, fatherName, fatherNid, fatherOccupation, fatherPhone,
                    motherName, motherNid, motherOccupation, motherPhone, admissionType,
                    previousSchool, tcNumber, extraJson, true);
        }
    }

    public record StudentUpdateRequest(
            @NotBlank @Size(max = 100) String fullName,
            @NotNull @Past LocalDate dateOfBirth,
            @NotNull Gender gender,
            @Size(max = 30) String phone,
            @Size(max = 255) String address) {
    }

    public record StatusRequest(@NotNull StudentStatus status) {
    }

    public record LinkGuardianRequest(
            @NotNull Long guardianId, @NotNull GuardianRelation relation, boolean primary) {
    }

    public record StudentResponse(
            Long id, String studentCode, String fullName, LocalDate dateOfBirth, Gender gender,
            String phone, String address, LocalDate admissionDate, StudentStatus status,
            boolean hasPhoto, String fullNameEn, String birthRegNo, String religion, String bloodGroup,
            String fatherName, String motherName, String admissionType, String previousSchool,
            String tcNumber, String extraJson) {

        public StudentResponse(
                Long id, String studentCode, String fullName, LocalDate dateOfBirth, Gender gender,
                String phone, String address, LocalDate admissionDate, StudentStatus status) {
            this(id, studentCode, fullName, dateOfBirth, gender, phone, address, admissionDate, status,
                    false, null, null, null, null, null, null, null, null, null, null);
        }

        public static StudentResponse from(Student s) {
            return new StudentResponse(
                    s.getId(), s.getStudentCode(), s.getFullName(), s.getDateOfBirth(), s.getGender(),
                    s.getPhone(), s.getAddress(), s.getAdmissionDate(), s.getStatus(),
                    s.getPhotoPath() != null && !s.getPhotoPath().isBlank(),
                    s.getFullNameEn(), s.getBirthRegNo(), s.getReligion(), s.getBloodGroup(),
                    s.getFatherName(), s.getMotherName(), s.getAdmissionType(), s.getPreviousSchool(),
                    s.getTcNumber(), s.getExtraJson());
        }
    }

    public record StudentSummary(
            Long id, String studentCode, String fullName, Gender gender, StudentStatus status,
            String className, String sectionName, Integer rollNumber,
            boolean hasPhoto, String guardianName, String guardianPhone, String fullNameEn) {

        public StudentSummary(
                Long id, String studentCode, String fullName, Gender gender, StudentStatus status,
                String className, String sectionName, Integer rollNumber) {
            this(id, studentCode, fullName, gender, status, className, sectionName, rollNumber,
                    false, null, null, null);
        }
    }

    public record GuardianLink(
            Long guardianId, String fullName, String phone, GuardianRelation relation, boolean primary) {
    }

    public record StudentDetail(
            StudentResponse student, List<GuardianLink> guardians, List<EnrollmentResponse> enrollments) {
    }

    // ---------- শিক্ষার্থীর পোর্টাল অ্যাকাউন্ট ----------
    public record StudentPortalInfo(Long userId, String username, String status) {
    }

    public record StudentPortalAccountRequest(@Size(max = 50) String username) {
    }

    public record StudentPortalCredentialsResponse(
            Long userId, String username, String revealToken, long expiresInSeconds, String status) {
    }

    // ---------- ভর্তি (Enrollment) ----------
    public record EnrollRequest(
            @NotNull Long sessionId,
            @NotNull Long classId,
            @NotNull Long sectionId,
            @Min(1) Integer rollNumber,
            LocalDate startDate) {
    }

    public record TransferRequest(
            @NotNull Long classId,
            @NotNull Long sectionId,
            @Min(1) Integer rollNumber,
            LocalDate effectiveDate) {
    }

    public record WithdrawRequest(LocalDate endDate) {
    }

    public record EnrollmentResponse(
            Long id, Long studentId, Long sessionId, String sessionName, Long classId, String className,
            Long sectionId, String sectionName, int rollNumber, EnrollmentStatus status,
            LocalDate startDate, LocalDate endDate) {

        public static EnrollmentResponse from(Enrollment e) {
            return new EnrollmentResponse(
                    e.getId(), e.getStudent().getId(),
                    e.getSession().getId(), e.getSession().getName(),
                    e.getSchoolClass().getId(), e.getSchoolClass().getName(),
                    e.getSection().getId(), e.getSection().getName(),
                    e.getRollNumber(), e.getStatus(), e.getStartDate(), e.getEndDate());
        }
    }

    // ---------- Audit Log ----------
    public record AuditLogResponse(
            Long id, Instant createdAt, Long actorUserId, String actorUsername, String action,
            String entityType, Long entityId, String details,
            String ipAddress, String userAgent, String status, long executionTimeMs) {

        public static AuditLogResponse from(AuditLog a, String actorUsername) {
            return new AuditLogResponse(
                    a.getId(), a.getCreatedAt(), a.getActorUserId(), actorUsername, a.getAction(),
                    a.getEntityType(), a.getEntityId(), a.getDetails(),
                    a.getIpAddress(), a.getUserAgent(), a.getStatus(), a.getExecutionTimeMs());
        }
    }
}