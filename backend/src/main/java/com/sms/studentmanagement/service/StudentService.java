package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.AdminUserDtos.CreatedUserResponse;
import com.sms.studentmanagement.dto.AdminUserDtos.TemporaryPasswordResponse;
import com.sms.studentmanagement.dto.PageResponse;
import com.sms.studentmanagement.dto.PeopleDtos.EnrollmentResponse;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianLink;
import com.sms.studentmanagement.dto.PeopleDtos.StudentCreateRequest;
import com.sms.studentmanagement.dto.PeopleDtos.StudentDetail;
import com.sms.studentmanagement.dto.PeopleDtos.StudentPortalAccountRequest;
import com.sms.studentmanagement.dto.PeopleDtos.StudentPortalCredentialsResponse;
import com.sms.studentmanagement.dto.PeopleDtos.StudentPortalInfo;
import com.sms.studentmanagement.dto.PeopleDtos.StudentResponse;
import com.sms.studentmanagement.dto.PeopleDtos.StudentSummary;
import com.sms.studentmanagement.dto.PeopleDtos.StudentUpdateRequest;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Gender;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.entity.GuardianRelation;
import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.entity.StudentStatus;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.GuardianRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.UserRepository;
import com.sms.studentmanagement.dto.UserResponse;
import com.sms.studentmanagement.util.Changes;
import com.sms.studentmanagement.util.DhakaTime;
import com.sms.studentmanagement.util.PhoneNumbers;
import com.sms.studentmanagement.util.SearchTerms;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentService {

    private final StudentRepository studentRepository;
    private final GuardianRepository guardianRepository;
    private final StudentGuardianRepository studentGuardianRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AcademicSessionRepository sessionRepository;
    private final StudentCodeGenerator codeGenerator;
    private final AuditService auditService;
    private final UserRepository userRepository;
    private final AdminUserService adminUserService;

    // ---------- খোঁজা ----------
    @Transactional(readOnly = true)
    public PageResponse<StudentSummary> search(
            String q, StudentStatus status, Long sessionId, Long classId, Long sectionId, int page, int size) {
        return search(q, status, null, sessionId, classId, sectionId, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<StudentSummary> search(
            String q, StudentStatus status, Gender gender, Long sessionId, Long classId, Long sectionId, int page, int size) {

        boolean enrolledFilter = classId != null || sectionId != null;
        Long effectiveSessionId = sessionId;
        if (effectiveSessionId == null) {
            effectiveSessionId = sessionRepository.findByActiveTrue().map(AcademicSession::getId).orElse(null);
        }
        if (enrolledFilter && effectiveSessionId == null) {
            throw bad("ক্লাস বা সেকশন দিয়ে খুঁজতে একটা সেশন বেছে নিন বা একটা সেশন সক্রিয় করুন");
        }

        String term = SearchTerms.clean(q);
        Pageable pageable = PageRequest.of(
                Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by("fullName").and(Sort.by("id")));

        Page<Student> result = studentRepository.search(
                status, gender, term, phoneTerm(term), enrolledFilter, effectiveSessionId, classId, sectionId,
                EnrollmentStatus.ACTIVE, pageable);

        // পুরো পাতার শিক্ষার্থীদের ভর্তি একসাথে আনা হয় (প্রতিজনের জন্য আলাদা প্রশ্ন নয়)
        Map<Long, Enrollment> currentByStudent = new HashMap<>();
        Map<Long, StudentGuardian> primaryGuardianByStudent = new HashMap<>();
        if (!result.isEmpty()) {
            List<Long> ids = result.stream().map(Student::getId).toList();
            if (effectiveSessionId != null) {
                for (Enrollment e : enrollmentRepository.findForStudents(ids, effectiveSessionId, EnrollmentStatus.ACTIVE)) {
                    currentByStudent.put(e.getStudent().getId(), e);
                }
            }
            for (StudentGuardian sg : studentGuardianRepository.findAllWithGuardianByStudentIds(ids)) {
                primaryGuardianByStudent.putIfAbsent(sg.getStudent().getId(), sg);
            }
        }

        List<StudentSummary> items = result.stream()
                .map(s -> toSummary(s, currentByStudent.get(s.getId()), primaryGuardianByStudent.get(s.getId())))
                .toList();
        return PageResponse.of(result, items);
    }

    // "+8801712345678", "017-1234-5678", "৮৮০১৭..." দিলেও সংরক্ষিত "01712345678"-এর সাথে মেলে।
    // শব্দটা ফোন নম্বরের রূপ না হলে null — তখন শুধু নাম/আইডি/রোল দিয়ে খোঁজা হয়।
    private static String phoneTerm(String term) {
        if (term == null) {
            return null;
        }
        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < term.length(); i++) {
            char c = term.charAt(i);
            int d = Character.digit(c, 10);
            if (d >= 0) {
                digits.append((char) ('0' + d));
            } else if (c != '+' && c != ' ' && c != '-' && c != '(' && c != ')') {
                return null;
            }
        }
        String number = digits.toString();
        if (number.isEmpty()) {
            return null;
        }
        if (number.startsWith("880")) {
            number = "0" + number.substring(3);
        } else if (number.length() == 10 && number.startsWith("1")) {
            number = "0" + number;
        }
        return number;
    }

    @Transactional(readOnly = true)
    public StudentDetail get(Long id) {
        return toDetail(find(id));
    }

    // ---------- ভর্তি (নতুন শিক্ষার্থী) ----------
    @Transactional
    public StudentDetail create(StudentCreateRequest request) {
        Guardian guardian = resolveOrCreateGuardian(request);

        LocalDate admissionDate = request.admissionDate() != null ? request.admissionDate() : DhakaTime.today();
        if (admissionDate.isAfter(DhakaTime.today())) {
            throw bad("ভর্তির তারিখ ভবিষ্যতের হতে পারে না");
        }

        Student student = new Student();
        student.setStudentCode(codeGenerator.next(admissionDate.getYear()));
        student.setFullName(request.fullName().trim());
        student.setDateOfBirth(request.dateOfBirth());
        student.setGender(request.gender());
        student.setPhone(PhoneNumbers.normalize(request.phone()));
        student.setAddress(blankToNull(request.address()));
        student.setAdmissionDate(admissionDate);
        student.setStatus(StudentStatus.ACTIVE);
        student.setFullNameEn(blankToNull(request.fullNameEn()));
        student.setBirthRegNo(blankToNull(request.birthRegNo()));
        student.setReligion(blankToNull(request.religion()));
        student.setBloodGroup(blankToNull(request.bloodGroup()));
        student.setFatherName(blankToNull(request.fatherName()));
        student.setFatherNid(blankToNull(request.fatherNid()));
        student.setFatherOccupation(blankToNull(request.fatherOccupation()));
        student.setFatherPhone(PhoneNumbers.normalize(request.fatherPhone()));
        student.setMotherName(blankToNull(request.motherName()));
        student.setMotherNid(blankToNull(request.motherNid()));
        student.setMotherOccupation(blankToNull(request.motherOccupation()));
        student.setMotherPhone(PhoneNumbers.normalize(request.motherPhone()));
        student.setAdmissionType(blankToNull(request.admissionType()));
        student.setPreviousSchool(blankToNull(request.previousSchool()));
        student.setTcNumber(blankToNull(request.tcNumber()));
        student.setExtraJson(blankToNull(request.extraJson()));
        studentRepository.saveAndFlush(student);

        StudentGuardian link = new StudentGuardian();
        link.setStudent(student);
        link.setGuardian(guardian);
        link.setRelation(request.guardianRelation() != null ? request.guardianRelation() : GuardianRelation.FATHER);
        link.setPrimaryContact(true);
        link.setEmergencyContact(request.emergencyContact());
        studentGuardianRepository.saveAndFlush(link);

        auditService.log("STUDENT_CREATED", "STUDENT", student.getId(),
                student.getStudentCode() + " — " + student.getFullName());
        return toDetail(student);
    }

    private Guardian resolveOrCreateGuardian(StudentCreateRequest req) {
        if (req.guardianId() != null) {
            return guardianRepository.findById(req.guardianId())
                    .orElseThrow(() -> new NotFoundException("অভিভাবক পাওয়া যায়নি"));
        }
        String rawPhone = firstNonBlank(req.guardianPhone(), req.fatherPhone(), req.motherPhone(), req.phone());
        String rawName = firstNonBlank(req.guardianName(), req.fatherName(), req.motherName());
        if (rawPhone == null || rawName == null) {
            throw bad("অভিভাবকের নাম ও মোবাইল নম্বর দিন (অথবা তালিকা থেকে অভিভাবক বাছুন)");
        }
        String phone = PhoneNumbers.normalize(rawPhone);
        return guardianRepository.findFirstByPhoneOrderByIdAsc(phone).orElseGet(() -> {
            Guardian g = new Guardian();
            g.setFullName(rawName);
            g.setPhone(phone);
            g.setAddress(blankToNull(req.address()));
            g.setNid(blankToNull(req.fatherNid()));
            g.setOccupation(blankToNull(req.fatherOccupation()));
            return guardianRepository.saveAndFlush(g);
        });
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return null;
    }

    @Transactional
    public StudentDetail update(Long id, StudentUpdateRequest request) {
        Student student = find(id);
        String fullName = request.fullName().trim();
        String phone = PhoneNumbers.normalize(request.phone());
        String address = blankToNull(request.address());

        Changes changes = new Changes()
                .track("নাম", student.getFullName(), fullName)
                .track("জন্মতারিখ", student.getDateOfBirth(), request.dateOfBirth())
                .track("লিঙ্গ", student.getGender(), request.gender())
                .track("ফোন", student.getPhone(), phone)
                .track("ঠিকানা", student.getAddress(), address);

        student.setFullName(fullName);
        student.setDateOfBirth(request.dateOfBirth());
        student.setGender(request.gender());
        student.setPhone(phone);
        student.setAddress(address);
        studentRepository.flush();

        if (!changes.isEmpty()) {
            auditService.log("STUDENT_UPDATED", "STUDENT", id, changes.describe());
        }
        return toDetail(student);
    }

    // ---------- অবস্থা (Status) ----------
    @Transactional
    public StudentDetail changeStatus(Long id, StudentStatus newStatus) {
        Student student = find(id);
        StudentStatus oldStatus = student.getStatus();
        if (oldStatus == newStatus) {
            return toDetail(student);
        }

        // সক্রিয় নয় এমন অবস্থায় গেলে চলতি ভর্তিও বন্ধ হয়ে যায়
        if (newStatus != StudentStatus.ACTIVE) {
            LocalDate today = DhakaTime.today();
            for (Enrollment enrollment : enrollmentRepository.findByStudentAndStatus(id, EnrollmentStatus.ACTIVE)) {
                enrollment.setStatus(newStatus == StudentStatus.GRADUATED
                        ? EnrollmentStatus.COMPLETED : EnrollmentStatus.WITHDRAWN);
                enrollment.setEndDate(today.isBefore(enrollment.getStartDate()) ? enrollment.getStartDate() : today);
            }
        }
        student.setStatus(newStatus);
        studentRepository.flush();

        auditService.log("STUDENT_STATUS_CHANGED", "STUDENT", id, oldStatus + " থেকে " + newStatus);
        return toDetail(student);
    }

    // ---------- নিরাপদ মোছা ও ফেরানো ----------
    @Transactional
    public void softDelete(Long id) {
        Student student = find(id);
        if (enrollmentRepository.existsByStudentIdAndStatus(id, EnrollmentStatus.ACTIVE)) {
            throw bad("আগে শিক্ষার্থীর চলতি ভর্তি বন্ধ করুন (ছাড়পত্র দিন), তারপর মুছুন");
        }
        student.setDeletedAt(Instant.now());
        studentRepository.flush();
        auditService.log("STUDENT_DELETED", "STUDENT", id, student.getStudentCode());
    }

    @Transactional
    public StudentDetail restore(Long id) {
        Student student = studentRepository.findDeletedByIdForAdmin(id)
                .orElseThrow(() -> new NotFoundException("মোছা শিক্ষার্থী পাওয়া যায়নি"));
        student.setDeletedAt(null);
        studentRepository.flush();
        auditService.log("STUDENT_RESTORED", "STUDENT", id, student.getStudentCode());
        return toDetail(student);
    }

    /** DB-03: শুধু admin-এর জন্য — মোছা শিক্ষার্থীর তালিকা (soft-deleted সারি সহ)। */
    @Transactional(readOnly = true)
    public PageResponse<StudentSummary> listDeletedForAdmin(int page, int size) {
        Page<Student> result = studentRepository.findDeletedPageForAdmin(PageResponse.pageable(page, size));
        return PageResponse.of(result, result.stream().map(s -> toSummary(s, null, null)).toList());
    }

    // ---------- অভিভাবক যুক্ত ও বিযুক্ত ----------
    @Transactional
    public StudentDetail linkGuardian(Long studentId, Long guardianId, GuardianRelation relation, boolean primary) {
        Student student = find(studentId);
        Guardian guardian = guardianRepository.findById(guardianId)
                .orElseThrow(() -> new NotFoundException("অভিভাবক পাওয়া যায়নি"));
        if (studentGuardianRepository.findByStudentIdAndGuardianId(studentId, guardianId).isPresent()) {
            throw new ApiException(HttpStatus.CONFLICT, "এই অভিভাবক আগে থেকেই যুক্ত");
        }

        boolean makePrimary = primary || studentGuardianRepository.countByStudentId(studentId) == 0;
        if (makePrimary) {
            studentGuardianRepository.clearPrimary(studentId, Instant.now());
        }

        StudentGuardian link = new StudentGuardian();
        link.setStudent(studentRepository.getReferenceById(studentId));
        link.setGuardian(guardianRepository.getReferenceById(guardianId));
        link.setRelation(relation);
        link.setPrimaryContact(makePrimary);
        studentGuardianRepository.saveAndFlush(link);

        auditService.log("GUARDIAN_LINKED", "STUDENT", studentId,
                guardian.getFullName() + " (" + relation + ")" + (makePrimary ? " — প্রধান" : ""));
        return toDetail(student);
    }

    @Transactional
    public StudentDetail unlinkGuardian(Long studentId, Long guardianId) {
        Student student = find(studentId);
        StudentGuardian link = studentGuardianRepository.findByStudentIdAndGuardianId(studentId, guardianId)
                .orElseThrow(() -> new NotFoundException("এই অভিভাবক এই শিক্ষার্থীর সাথে যুক্ত নন"));

        if (studentGuardianRepository.countByStudentId(studentId) <= 1) {
            throw bad("কমপক্ষে একজন অভিভাবক থাকতে হবে");
        }
        if (link.isPrimaryContact()) {
            throw bad("আগে অন্য একজনকে প্রধান অভিভাবক করুন, তারপর এঁকে সরান");
        }
        studentGuardianRepository.delete(link);
        studentGuardianRepository.flush();

        auditService.log("GUARDIAN_UNLINKED", "STUDENT", studentId, "অভিভাবক নম্বর " + guardianId);
        return toDetail(student);
    }

    @Transactional
    public StudentDetail setPrimaryGuardian(Long studentId, Long guardianId) {
        Student student = find(studentId);
        Long linkId = studentGuardianRepository.findByStudentIdAndGuardianId(studentId, guardianId)
                .orElseThrow(() -> new NotFoundException("এই অভিভাবক এই শিক্ষার্থীর সাথে যুক্ত নন"))
                .getId();

        studentGuardianRepository.clearPrimary(studentId, Instant.now());
        StudentGuardian link = studentGuardianRepository.findById(linkId).orElseThrow();
        link.setPrimaryContact(true);
        studentGuardianRepository.flush();

        auditService.log("PRIMARY_GUARDIAN_CHANGED", "STUDENT", studentId, "অভিভাবক নম্বর " + guardianId);
        return toDetail(student);
    }

    // ---------- শিক্ষার্থীর পোর্টাল অ্যাকাউন্ট ----------
    @Transactional(readOnly = true)
    public StudentPortalInfo getPortalAccount(Long studentId) {
        User user = find(studentId).getUser();
        return user == null
                ? new StudentPortalInfo(null, null, null)
                : new StudentPortalInfo(user.getId(), user.getUsername(), user.getStatus().name());
    }

    @Transactional
    public StudentPortalCredentialsResponse createPortalAccount(Long studentId, StudentPortalAccountRequest request) {
        Student student = find(studentId);
        if (student.getUser() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "এই শিক্ষার্থীর পোর্টাল অ্যাকাউন্ট আগে থেকেই আছে");
        }
        String username = (request != null && request.username() != null && !request.username().isBlank())
                ? request.username().trim()
                : (student.getStudentCode() == null ? null : student.getStudentCode().trim());
        if (username == null || username.isBlank()) {
            throw bad("পোর্টাল ইউজারনেম বা শিক্ষার্থী আইডি প্রয়োজন");
        }
        String phone = student.getPhone();
        if (phone == null || phone.isBlank()) {
            List<com.sms.studentmanagement.entity.StudentGuardian> links =
                    studentGuardianRepository.findAllWithGuardian(studentId);
            for (int i = 0; i < links.size(); i++) {
                if (links.get(i).isPrimaryContact() && links.get(i).getGuardian().getPhone() != null) {
                    phone = links.get(i).getGuardian().getPhone();
                    break;
                }
            }
            if (phone == null && !links.isEmpty()) {
                phone = links.get(0).getGuardian().getPhone();
            }
        }

        CreatedUserResponse created = adminUserService.create(username, student.getFullName(), Role.STUDENT, phone);
        User user = userRepository.findById(created.user().id())
                .orElseThrow(() -> new NotFoundException("ব্যবহারকারী পাওয়া যায়নি"));
        student.setUser(user);
        studentRepository.saveAndFlush(student);
        auditService.log("STUDENT_PORTAL_CREATED", "STUDENT", studentId, user.getUsername());
        return new StudentPortalCredentialsResponse(
                user.getId(), user.getUsername(), created.revealToken(),
                created.expiresInSeconds(), user.getStatus().name());
    }

    @Transactional
    public StudentPortalCredentialsResponse resetPortalPassword(Long studentId) {
        Student student = find(studentId);
        User user = student.getUser();
        if (user == null) {
            throw bad("এই শিক্ষার্থীর কোনো পোর্টাল অ্যাকাউন্ট নেই");
        }
        TemporaryPasswordResponse ticket = adminUserService.resetPassword(user.getId());
        auditService.log("STUDENT_PORTAL_PASSWORD_RESET", "STUDENT", studentId, user.getUsername());
        return new StudentPortalCredentialsResponse(
                user.getId(), user.getUsername(), ticket.revealToken(),
                ticket.expiresInSeconds(), user.getStatus().name());
    }

    @Transactional
    public StudentPortalInfo togglePortalStatus(Long studentId) {
        Student student = find(studentId);
        User user = student.getUser();
        if (user == null) {
            throw bad("এই শিক্ষার্থীর কোনো পোর্টাল অ্যাকাউন্ট নেই");
        }
        UserResponse updated = user.getStatus() == UserStatus.ACTIVE
                ? adminUserService.deactivate(user.getId(), -1L)
                : adminUserService.activate(user.getId());
        auditService.log("STUDENT_PORTAL_STATUS_CHANGED", "STUDENT", studentId,
                user.getUsername() + " -> " + updated.status().name());
        return new StudentPortalInfo(updated.id(), updated.username(), updated.status().name());
    }

    // ---------- ভেতরের সাহায্যকারী ----------
    private Student find(Long id) {
        return studentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("শিক্ষার্থী পাওয়া যায়নি"));
    }

    private StudentDetail toDetail(Student student) {
        List<GuardianLink> guardians = studentGuardianRepository.findAllWithGuardian(student.getId()).stream()
                .map(link -> new GuardianLink(
                        link.getGuardian().getId(),
                        link.getGuardian().getFullName(),
                        link.getGuardian().getPhone(),
                        link.getRelation(),
                        link.isPrimaryContact()))
                .toList();
        List<EnrollmentResponse> enrollments = enrollmentRepository.findAllByStudent(student.getId()).stream()
                .map(EnrollmentResponse::from)
                .toList();
        return new StudentDetail(StudentResponse.from(student), guardians, enrollments);
    }

    private StudentSummary toSummary(Student s, Enrollment current, StudentGuardian primaryGuardian) {
        return new StudentSummary(
                s.getId(), s.getStudentCode(), s.getFullName(), s.getGender(), s.getStatus(),
                current == null ? null : current.getSchoolClass().getName(),
                current == null ? null : current.getSection().getName(),
                current == null ? null : current.getRollNumber(),
                s.getPhotoPath() != null && !s.getPhotoPath().isBlank(),
                primaryGuardian == null ? s.getFatherName() : primaryGuardian.getGuardian().getFullName(),
                primaryGuardian == null ? s.getPhone() : primaryGuardian.getGuardian().getPhone(),
                s.getFullNameEn());
    }

    private static ApiException bad(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}