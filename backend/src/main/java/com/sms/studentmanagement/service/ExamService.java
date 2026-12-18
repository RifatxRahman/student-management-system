package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.ExamDtos.ExamDetail;
import com.sms.studentmanagement.dto.ExamDtos.ExamRequest;
import com.sms.studentmanagement.dto.ExamDtos.ExamResponse;
import com.sms.studentmanagement.dto.ExamDtos.ExamSubjectOrderRequest;
import com.sms.studentmanagement.dto.ExamDtos.ExamSubjectRequest;
import com.sms.studentmanagement.dto.ExamDtos.ExamSubjectResponse;
import com.sms.studentmanagement.dto.ExamDtos.ExamSubjectUpdateRequest;
import com.sms.studentmanagement.dto.ExamDtos.ExamUpdateRequest;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.ExamStatus;
import com.sms.studentmanagement.entity.ExamSubject;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Subject;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.TeacherAssignment;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.ClassSubjectRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.ExamSubjectRepository;
import com.sms.studentmanagement.repository.MarkRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SubjectRepository;
import com.sms.studentmanagement.repository.TeacherAssignmentRepository;
import com.sms.studentmanagement.security.Actor;
import com.sms.studentmanagement.util.Changes;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ExamService {

    private static final BigDecimal DEFAULT_FULL_MARKS = new BigDecimal("100");
    private static final BigDecimal DEFAULT_PASS_MARKS = new BigDecimal("33");

    private final ExamRepository examRepository;
    private final ExamSubjectRepository examSubjectRepository;
    private final AcademicSessionRepository sessionRepository;
    private final SchoolClassRepository classRepository;
    private final SubjectRepository subjectRepository;
    private final ClassSubjectRepository classSubjectRepository;
    private final AuditService auditService;
    private final MarkRepository markRepository;
    private final AttendanceAccess access;
    private final TeacherAssignmentRepository assignmentRepository;

    // ---------- দেখা ----------
    @Transactional(readOnly = true)
    public List<ExamResponse> list(Long sessionId, Long classId) {
        return list(null, sessionId, classId);
    }

    /** শিক্ষক শুধু নিজের বরাদ্দ ক্লাসের পরীক্ষাগুলো দেখেন। */
    @Transactional(readOnly = true)
    public List<ExamResponse> list(Actor actor, Long sessionId, Long classId) {
        List<Exam> exams = examRepository.search(sessionId, classId);
        java.util.Set<String> allowed = null;
        if (actor != null && !actor.admin()) {
            Teacher teacher = access.activeTeacher(actor);
            allowed = new java.util.HashSet<>();
            List<TeacherAssignment> assignments = assignmentRepository.findAllForTeacher(teacher.getId(), null);
            for (int i = 0; i < assignments.size(); i++) {
                TeacherAssignment ta = assignments.get(i);
                allowed.add(ta.getSession().getId() + ":" + ta.getSection().getSchoolClass().getId());
            }
        }
        List<ExamResponse> list = new java.util.ArrayList<>();
        for (int i = 0; i < exams.size(); i++) {
            Exam exam = exams.get(i);
            if (allowed != null && !allowed.contains(exam.getSession().getId() + ":" + exam.getSchoolClass().getId())) {
                continue;
            }
            list.add(ExamResponse.from(exam));
        }
        return list;
    }

    @Transactional(readOnly = true)
    public ExamDetail get(Long id) {
        return get(null, id);
    }

    /** Admin সব পরীক্ষা দেখেন; শিক্ষক শুধু নিজের বরাদ্দ ক্লাস-সেশনের পরীক্ষা দেখেন। */
    @Transactional(readOnly = true)
    public ExamDetail get(Actor actor, Long id) {
        Exam exam = findExam(id);
        requireExamAccess(actor, exam);
        return detail(exam);
    }

    @Transactional
    public ExamDetail setLocked(Long id, boolean lock) {
        Exam exam = findExam(id);
        if (exam.getSession().isLocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "এই শিক্ষাবর্ষ লক করা আছে; পরীক্ষা আনলক/পরিবর্তন করা যাবে না");
        }
        if (exam.isLocked() == lock) {
            return detail(exam);
        }
        exam.setLocked(lock);
        exam.setLockedAt(lock ? Instant.now() : null);
        examRepository.save(exam);
        auditService.log(lock ? "EXAM_LOCKED" : "EXAM_UNLOCKED", "EXAM", exam.getId(), exam.getName());
        return detail(exam);
    }

    // ---------- পরীক্ষা তৈরি, বদল, মোছা ----------
    @Transactional
    public ExamDetail create(ExamRequest request) {
        AcademicSession session = sessionRepository.findById(request.sessionId())
                .orElseThrow(() -> new NotFoundException("সেশন পাওয়া যায়নি"));
        if (session.isLocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "এই শিক্ষাবর্ষ লক করা আছে; নতুন পরীক্ষা তৈরি করা যাবে না");
        }
        SchoolClass schoolClass = classRepository.findById(request.classId())
                .orElseThrow(() -> new NotFoundException("ক্লাস পাওয়া যায়নি"));
        if (!schoolClass.isActive()) {
            throw bad("নিষ্ক্রিয় ক্লাসের জন্য পরীক্ষা বানানো যায় না");
        }
        validateDates(request.startDate(), request.endDate());
        String name = request.name().trim();
        if (examRepository.existsBySessionIdAndSchoolClassIdAndName(session.getId(), schoolClass.getId(), name)) {
            throw conflict("এই সেশনে এই ক্লাসে একই নামের পরীক্ষা আগে থেকেই আছে");
        }

        Exam exam = new Exam();
        exam.setSession(session);
        exam.setSchoolClass(schoolClass);
        exam.setName(name);
        exam.setExamType(request.type());
        exam.setStatus(ExamStatus.DRAFT);
        exam.setStartDate(request.startDate());
        exam.setEndDate(request.endDate());
        examRepository.save(exam);

        int copied = 0;
        if (request.copySubjects()) {
            List<com.sms.studentmanagement.entity.ClassSubject> classSubjects =
                    classSubjectRepository.findAllWithSubject(schoolClass.getId());
            List<ExamSubject> rows = new java.util.ArrayList<>();
            for (int i = 0; i < classSubjects.size(); i++) {
                com.sms.studentmanagement.entity.ClassSubject cs = classSubjects.get(i);
                if (cs.getSubject().isActive()) {
                    BigDecimal full = cs.getFullMarks() != null ? cs.getFullMarks() : DEFAULT_FULL_MARKS;
                    BigDecimal pass = cs.getPassMarks() != null ? cs.getPassMarks() : DEFAULT_PASS_MARKS;
                    boolean opt = "OPTIONAL".equalsIgnoreCase(cs.getSubjectType());
                    ExamSubject es = newExamSubject(exam, cs.getSubject(), full, pass, opt);
                    es.setSubjectOrder(cs.getSubjectOrder());
                    es.setCqPass(cs.getCqPass());
                    es.setMcqPass(cs.getMcqPass());
                    es.setPracticalPass(cs.getPracticalPass());
                    es.setCombinedPairSubject(cs.getCombinedPairSubject());
                    if (cs.getCqFull() != null || cs.getMcqFull() != null || cs.getPracticalFull() != null) {
                        BigDecimal sum = zeroIfNull(cs.getCqFull())
                                .add(zeroIfNull(cs.getMcqFull()))
                                .add(zeroIfNull(cs.getPracticalFull()));
                        if (sum.compareTo(full) == 0) {
                            applyComponents(es, true, cs.getMcqFull(), cs.getCqFull(), null, cs.getPracticalFull());
                        }
                    }
                    rows.add(es);
                }
            }
            examSubjectRepository.saveAll(rows);
            copied = rows.size();
        }

        auditService.log("EXAM_CREATED", "EXAM", exam.getId(),
                name + " | " + schoolClass.getName() + " | " + session.getName()
                        + (copied > 0 ? " | " + copied + "টি বিষয় যোগ" : ""));
        return detail(exam);
    }

    @Transactional
    public ExamDetail update(Long id, ExamUpdateRequest request) {
        Exam exam = findExam(id);
        requireDraft(exam);
        String name = request.name().trim();
        if (examRepository.existsBySessionIdAndSchoolClassIdAndNameAndIdNot(
                exam.getSession().getId(), exam.getSchoolClass().getId(), name, exam.getId())) {
            throw conflict("এই সেশনে এই ক্লাসে একই নামের পরীক্ষা আগে থেকেই আছে");
        }

        validateDates(request.startDate(), request.endDate());

        Changes changes = new Changes()
                .track("নাম", exam.getName(), name)
                .track("ধরন", exam.getExamType(), request.type())
                .track("শুরু", exam.getStartDate(), request.startDate())
                .track("শেষ", exam.getEndDate(), request.endDate());
        exam.setName(name);
        exam.setExamType(request.type());
        exam.setStartDate(request.startDate());
        exam.setEndDate(request.endDate());
        if (!changes.isEmpty()) {
            auditService.log("EXAM_UPDATED", "EXAM", exam.getId(), name + " | " + changes.describe());
        }
        return detail(exam);
    }

    @Transactional
    public void delete(Long id) {
        Exam exam = findExam(id);
        requireDraft(exam);
        if (markRepository.existsByExamSubjectExamId(exam.getId())) {
            throw conflict("এই পরীক্ষায় মার্কস এন্ট্রি হয়ে গেছে, তাই মোছা যায় না");
        }
        examSubjectRepository.deleteByExamId(exam.getId());
        examRepository.delete(exam);
        auditService.log("EXAM_DELETED", "EXAM", id, exam.getName());
    }

    // ---------- পরীক্ষার বিষয় ----------
    @Transactional
    public ExamDetail addSubject(Long examId, ExamSubjectRequest request) {
        Exam exam = findExam(examId);
        requireDraft(exam);
        Subject subject = subjectRepository.findById(request.subjectId())
                .orElseThrow(() -> new NotFoundException("বিষয় পাওয়া যায়নি"));
        if (!subject.isActive()) {
            throw bad("নিষ্ক্রিয় বিষয় যোগ করা যায় না");
        }
        if (!classSubjectRepository.existsBySchoolClassIdAndSubjectId(exam.getSchoolClass().getId(), subject.getId())) {
            throw bad("এই বিষয়টা " + exam.getSchoolClass().getName() + " ক্লাসের তালিকায় নেই। আগে ক্লাসে বিষয়টা যোগ করুন");
        }
        if (examSubjectRepository.existsByExamIdAndSubjectId(exam.getId(), subject.getId())) {
            throw conflict("এই বিষয় এই পরীক্ষায় আগে থেকেই আছে");
        }
        validateMarks(request.fullMarks(), request.passMarks());
        validateComponents(request.hasComponents(), request.fullMarks(),
                request.mcqFull(), request.cqFull(), request.caFull(), request.practicalFull());

        ExamSubject es = newExamSubject(exam, subject, request.fullMarks(), request.passMarks(), request.optional());
        es.setSubjectOrder(request.subjectOrder() != null ? request.subjectOrder() : 0);
        es.setExamDate(request.examDate());
        es.setExamTime(request.examTime() != null && !request.examTime().isBlank() ? request.examTime().trim() : null);
        applyComponents(es, request.hasComponents(),
                request.mcqFull(), request.cqFull(), request.caFull(), request.practicalFull());
        examSubjectRepository.save(es);
        auditService.log("EXAM_SUBJECT_ADDED", "EXAM", exam.getId(),
                subject.getName() + " (" + subject.getCode() + ") | ফুল " + request.fullMarks()
                        + ", পাস " + request.passMarks() + (request.optional() ? ", ঐচ্ছিক" : ""));
        return detail(exam);
    }

    @Transactional
    public ExamDetail updateSubject(Long examSubjectId, ExamSubjectUpdateRequest request) {
        ExamSubject examSubject = findExamSubject(examSubjectId);
        Exam exam = examSubject.getExam();
        requireDraft(exam);
        validateMarks(request.fullMarks(), request.passMarks());
        validateComponents(request.hasComponents(), request.fullMarks(),
                request.mcqFull(), request.cqFull(), request.caFull(), request.practicalFull());

        BigDecimal highest = markRepository.maxMarks(examSubject.getId());
        if (highest != null && request.fullMarks().compareTo(highest) < 0) {
            throw bad("এই বিষয়ে ইতিমধ্যে " + highest.stripTrailingZeros().toPlainString()
                    + " নম্বর এন্ট্রি হয়েছে, তাই ফুল মার্কস তার কম করা যায় না");
        }

        Changes changes = new Changes()
                .track("ফুল মার্কস", examSubject.getFullMarks().stripTrailingZeros(), request.fullMarks().stripTrailingZeros())
                .track("পাস মার্কস", examSubject.getPassMarks().stripTrailingZeros(), request.passMarks().stripTrailingZeros())
                .track("ঐচ্ছিক", examSubject.isOptional(), request.optional());
        examSubject.setFullMarks(request.fullMarks());
        examSubject.setPassMarks(request.passMarks());
        examSubject.setOptional(request.optional());
        if (request.subjectOrder() != null) {
            examSubject.setSubjectOrder(request.subjectOrder());
        }
        examSubject.setExamDate(request.examDate());
        examSubject.setExamTime(request.examTime() != null && !request.examTime().isBlank()
                ? request.examTime().trim()
                : null);
        applyComponents(examSubject, request.hasComponents(),
                request.mcqFull(), request.cqFull(), request.caFull(), request.practicalFull());
        if (!changes.isEmpty()) {
            auditService.log("EXAM_SUBJECT_UPDATED", "EXAM", exam.getId(),
                    examSubject.getSubject().getName() + " | " + changes.describe());
        }
        return detail(exam);
    }

    @Transactional
    public ExamDetail removeSubject(Long examSubjectId) {
        ExamSubject examSubject = findExamSubject(examSubjectId);
        Exam exam = examSubject.getExam();
        requireDraft(exam);
        if (markRepository.existsByExamSubjectId(examSubject.getId())) {
            throw conflict("এই বিষয়ে মার্কস এন্ট্রি হয়ে গেছে, তাই সরানো যায় না");
        }
        examSubjectRepository.delete(examSubject);
        auditService.log("EXAM_SUBJECT_REMOVED", "EXAM", exam.getId(), examSubject.getSubject().getName());
        return detail(exam);
    }

    @Transactional
    public ExamDetail updateSubjectOrder(Long examId, ExamSubjectOrderRequest request) {
        Exam exam = findExam(examId);
        if (exam.getSession().isLocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "এই শিক্ষাবর্ষ লক করা আছে; ক্রম পরিবর্তন করা যাবে না");
        }
        if (exam.isLocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "পরীক্ষাটি লক করা আছে; পরিবর্তন করতে আগে আনলক করুন");
        }
        List<ExamSubject> existing = examSubjectRepository.findAllWithSubject(examId);
        java.util.Map<Long, ExamSubject> byId = new java.util.HashMap<>();
        for (ExamSubject es : existing) {
            byId.put(es.getId(), es);
        }
        List<Long> ids = request.examSubjectIds();
        for (int i = 0; i < ids.size(); i++) {
            ExamSubject es = byId.get(ids.get(i));
            if (es != null) {
                es.setSubjectOrder(i + 1);
            }
        }
        examSubjectRepository.saveAll(existing);
        auditService.log("EXAM_SUBJECT_ORDER_UPDATED", "EXAM", examId, ids.size() + "টি বিষয়ের ক্রম হালনাগাদ");
        return detail(exam);
    }

    // ---------- ভেতরের সাহায্যকারী ----------
    private void requireExamAccess(Actor actor, Exam exam) {
        if (actor == null || actor.admin()) {
            return;
        }
        Teacher teacher = access.activeTeacher(actor);
        List<TeacherAssignment> assignments =
                assignmentRepository.findAllForTeacher(teacher.getId(), exam.getSession().getId());
        boolean allowed = false;
        for (int i = 0; i < assignments.size(); i++) {
            TeacherAssignment ta = assignments.get(i);
            if (ta.getSection().getSchoolClass().getId().equals(exam.getSchoolClass().getId())) {
                allowed = true;
                break;
            }
        }
        if (!allowed) {
            throw new ApiException(HttpStatus.FORBIDDEN, "এই পরীক্ষা দেখার অনুমতি নেই");
        }
    }

    private ExamDetail detail(Exam exam) {
        List<ExamSubject> list = examSubjectRepository.findAllWithSubject(exam.getId());
        List<ExamSubjectResponse> subjects = new java.util.ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < list.size(); i++) {
            ExamSubject es = list.get(i);
            ExamSubjectResponse res = ExamSubjectResponse.from(es);
            subjects.add(res);
            if (!res.optional()) {
                total = total.add(res.fullMarks());
            }
        }
        return new ExamDetail(ExamResponse.from(exam), subjects, total);
    }

    private static ExamSubject newExamSubject(
            Exam exam, Subject subject, BigDecimal fullMarks, BigDecimal passMarks, boolean optional) {
        ExamSubject row = new ExamSubject();
        row.setExam(exam);
        row.setSubject(subject);
        row.setFullMarks(fullMarks);
        row.setPassMarks(passMarks);
        row.setOptional(optional);
        return row;
    }

    private Exam findExam(Long id) {
        return examRepository.findWithRefs(id).orElseThrow(() -> new NotFoundException("পরীক্ষা পাওয়া যায়নি"));
    }

    private ExamSubject findExamSubject(Long id) {
        return examSubjectRepository.findWithRefs(id)
                .orElseThrow(() -> new NotFoundException("পরীক্ষার বিষয় পাওয়া যায়নি"));
    }

    private static void requireDraft(Exam exam) {
        if (exam.getSession().isLocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "এই শিক্ষাবর্ষ লক করা আছে; পরীক্ষা পরিবর্তন করা যাবে না");
        }
        if (exam.isLocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "পরীক্ষাটি লক করা আছে; পরিবর্তন করতে আগে আনলক করুন");
        }
        if (exam.getStatus() != ExamStatus.DRAFT) {
            throw conflict("প্রকাশিত পরীক্ষা আর বদলানো যায় না");
        }
    }

    private static void validateDates(LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null && endDate.isBefore(startDate)) {
            throw bad("শেষ তারিখ শুরুর তারিখের আগে হতে পারে না");
        }
    }

    private static void validateMarks(BigDecimal fullMarks, BigDecimal passMarks) {
        if (fullMarks.signum() <= 0) {
            throw bad("ফুল মার্কস ০-র বেশি হতে হবে");
        }
        if (passMarks.signum() < 0 || passMarks.compareTo(fullMarks) > 0) {
            throw bad("পাস মার্কস ০ থেকে ফুল মার্কসের মধ্যে হতে হবে");
        }
    }

    private static void validateComponents(
            boolean hasComponents, BigDecimal fullMarks,
            BigDecimal mcq, BigDecimal cq, BigDecimal ca, BigDecimal prc) {
        if (!hasComponents) {
            return;
        }
        BigDecimal sum = zeroIfNull(mcq).add(zeroIfNull(cq)).add(zeroIfNull(ca)).add(zeroIfNull(prc));
        if (sum.compareTo(fullMarks) != 0) {
            throw bad("MCQ + CQ + CA + Practical-এর যোগফল (" + sum.stripTrailingZeros().toPlainString()
                    + ") অবশ্যই ফুল মার্কসের (" + fullMarks.stripTrailingZeros().toPlainString() + ") সমান হতে হবে");
        }
    }

    private static void applyComponents(
            ExamSubject row, boolean hasComponents,
            BigDecimal mcq, BigDecimal cq, BigDecimal ca, BigDecimal prc) {
        row.setHasComponents(hasComponents);
        if (!hasComponents) {
            row.setMcqFull(null);
            row.setCqFull(null);
            row.setCaFull(null);
            row.setPracticalFull(null);
        } else {
            row.setMcqFull(zeroIfNull(mcq));
            row.setCqFull(zeroIfNull(cq));
            row.setCaFull(zeroIfNull(ca));
            row.setPracticalFull(zeroIfNull(prc));
        }
    }

    private static BigDecimal zeroIfNull(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private static ApiException bad(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    private static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }
}