package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.MarkDtos.MarkEntryRequest;
import com.sms.studentmanagement.dto.MarkDtos.MarkRow;
import com.sms.studentmanagement.dto.MarkDtos.MarkSheet;
import com.sms.studentmanagement.dto.MarkDtos.MarkTarget;
import com.sms.studentmanagement.dto.MarkDtos.MarksActionRequest;
import com.sms.studentmanagement.dto.MarkDtos.SaveMarksRequest;
import com.sms.studentmanagement.dto.MarkDtos.SaveMarksResult;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.ExamStatus;
import com.sms.studentmanagement.entity.ExamSubject;
import com.sms.studentmanagement.entity.Mark;
import com.sms.studentmanagement.entity.MarkSubmission;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.TeacherAssignment;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.ExamSubjectRepository;
import com.sms.studentmanagement.repository.MarkRepository;
import com.sms.studentmanagement.repository.MarkSubmissionRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.TeacherAssignmentRepository;
import com.sms.studentmanagement.security.Actor;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MarksService {

    private static final int MIN_REASON_LENGTH = 5;

    private final ExamRepository examRepository;
    private final ExamSubjectRepository examSubjectRepository;
    private final SectionRepository sectionRepository;
    private final TeacherAssignmentRepository assignmentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final MarkRepository markRepository;
    private final AttendanceAccess access;
    private final ResultService resultService;
    private final AuditService auditService;
    private final MarkSubmissionRepository submissionRepository;

    // ---------- কোন সেকশন-বিষয়ে মার্কস দেওয়া যাবে ----------
    @Transactional(readOnly = true)
    public List<MarkTarget> targets(Actor actor, Long examId) {
        Exam exam = findExam(examId);
        requireExamAccess(actor, exam);
        List<ExamSubject> subjects = examSubjectRepository.findAllWithSubject(exam.getId());
        List<MarkTarget> result = new ArrayList<>();

        if (actor.admin()) {
            List<Section> sections = sectionRepository.findBySchoolClassIdOrderByName(exam.getSchoolClass().getId());
            for (int i = 0; i < sections.size(); i++) {
                Section section = sections.get(i);
                if (!section.isActive()) {
                    continue;
                }
                for (int j = 0; j < subjects.size(); j++) {
                    result.add(target(section, subjects.get(j)));
                }
            }
            return result;
        }

        Teacher teacher = access.activeTeacher(actor);
        Map<Long, ExamSubject> bySubject = new HashMap<>();
        for (int i = 0; i < subjects.size(); i++) {
            ExamSubject es = subjects.get(i);
            bySubject.put(es.getSubject().getId(), es);
        }

        List<TeacherAssignment> assignments = assignmentRepository.findAllForTeacher(teacher.getId(), exam.getSession().getId());
        for (int i = 0; i < assignments.size(); i++) {
            TeacherAssignment ta = assignments.get(i);
            ExamSubject es = bySubject.get(ta.getSubject().getId());
            boolean sameClass = ta.getSection().getSchoolClass().getId().equals(exam.getSchoolClass().getId());
            if (es != null && sameClass) {
                result.add(target(ta.getSection(), es));
            }
        }
        return result;
    }

    // ---------- মার্কসের খাতা (দেখা) ----------
    @Transactional(readOnly = true)
    public MarkSheet sheet(Actor actor, Long examId, Long sectionId, Long subjectId) {
        Exam exam = findExam(examId);
        ExamSubject es = findExamSubject(examId, subjectId);
        Section section = findSection(sectionId);
        requireSectionInExamClass(exam, section);
        requireEntryAccess(actor, exam, section.getId(), subjectId);

        Map<Long, Mark> saved = savedByEnrollment(es.getId(), section.getId());
        List<MarkRow> rows = new ArrayList<>();
        List<Enrollment> roster = sectionRoster(exam, section.getId());
        for (int i = 0; i < roster.size(); i++) {
            Enrollment e = roster.get(i);
            Mark mark = saved.get(e.getId());
            rows.add(new MarkRow(
                    e.getId(), e.getStudent().getId(), e.getStudent().getStudentCode(), e.getStudent().getFullName(),
                    e.getRollNumber(),
                    mark == null ? null : mark.getMarksObtained(),
                    mark == null ? null : mark.getMcqMarks(),
                    mark == null ? null : mark.getCqMarks(),
                    mark == null ? null : mark.getCaMarks(),
                    mark == null ? null : mark.getPracticalMarks(),
                    mark != null && mark.isAbsent(), mark != null));
        }

        boolean sessionLocked = exam.getSession().isLocked();
        boolean examLocked = exam.isLocked();
        boolean published = exam.getStatus() == ExamStatus.PUBLISHED;
        MarkSubmission submission = submissionRepository
                .findByExamSubjectIdAndSectionId(es.getId(), section.getId()).orElse(null);
        boolean submitted = submission != null && submission.getReopenedAt() == null;
        boolean editable = !sessionLocked && !examLocked && (!published || actor.admin()) && !submitted;
        String lock = null;
        if (sessionLocked) {
            lock = "এই শিক্ষাবর্ষ লক করা আছে; মার্কস পরিবর্তন করা যাবে না।";
        } else if (examLocked) {
            lock = "পরীক্ষাটি সম্পূর্ণ লক করা আছে। মার্কস পরিবর্তন করতে আগে আনলক করুন।";
        } else if (published && !actor.admin()) {
            lock = "ফল প্রকাশিত হয়ে গেছে। মার্কস বদলাতে Admin-কে বলুন।";
        } else if (submitted) {
            lock = "মার্কস জমা দেওয়া হয়েছে। বদলাতে Admin আগে পুনরায় খুলুন।";
        }
        return new MarkSheet(
                exam.getId(), exam.getName(), exam.getStatus(),
                section.getId(), section.getName(), section.getSchoolClass().getName(),
                es.getSubject().getId(), es.getSubject().getName(), es.getFullMarks(), es.getPassMarks(), es.isOptional(),
                es.isHasComponents(), es.getMcqFull(), es.getCqFull(), es.getCaFull(), es.getPracticalFull(),
                editable, lock, published, rows,
                submitted, submitted ? submission.getSubmittedAt() : null);
    }

    // ---------- মার্কস সেভ ও সংশোধন ----------
    @Transactional
    public SaveMarksResult save(Actor actor, SaveMarksRequest request) {
        Exam exam = findExam(request.examId());
        ExamSubject es = findExamSubject(exam.getId(), request.subjectId());
        Section section = findSection(request.sectionId());
        requireSectionInExamClass(exam, section);

        // (১) মালিকানা: এই শিক্ষকের কি এই সেকশনের এই বিষয়ে বরাদ্দ আছে?
        requireEntryAccess(actor, exam, section.getId(), request.subjectId());

        if (exam.getSession().isLocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "এই শিক্ষাবর্ষ লক করা আছে; মার্কস পরিবর্তন করা যাবে না");
        }
        if (exam.isLocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "পরীক্ষাটি সম্পূর্ণ লক করা হয়েছে। মার্কস পরিবর্তন করতে আগে আনলক করুন");
        }

        // (২) প্রকাশের পর শুধু Admin
        boolean published = exam.getStatus() == ExamStatus.PUBLISHED;
        if (published && !actor.admin()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ফল প্রকাশিত হয়ে গেছে। মার্কস বদলাতে Admin-কে বলুন");
        }

        // (২ক) জমা দেওয়া মার্কস বদলানো যাবে না; Admin আগে reopen করবেন
        MarkSubmission submission = submissionRepository
                .findByExamSubjectIdAndSectionId(es.getId(), section.getId()).orElse(null);
        if (submission != null && submission.getReopenedAt() == null) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "মার্কস জমা দেওয়া হয়েছে। বদলাতে Admin আগে পুনরায় খুলুন");
        }

        // (৩) যাদের মার্কস পাঠানো হলো তারা কি সত্যিই এই সেকশনের চলমান শিক্ষার্থী? নম্বর কি ঠিক?
        Map<Long, Enrollment> roster = new HashMap<>();
        List<Enrollment> rosterList = sectionRoster(exam, section.getId());
        for (int i = 0; i < rosterList.size(); i++) {
            Enrollment e = rosterList.get(i);
            roster.put(e.getId(), e);
        }
        Set<Long> seen = new HashSet<>();
        List<MarkEntryRequest> entries = new ArrayList<>(request.entries().size());
        for (int i = 0; i < request.entries().size(); i++) {
            MarkEntryRequest entry = normalizeAndValidateEntry(request.entries().get(i), es);
            if (!roster.containsKey(entry.enrollmentId())) {
                throw bad("তালিকার বাইরের একজন শিক্ষার্থীর মার্কস পাঠানো হয়েছে");
            }
            if (!seen.add(entry.enrollmentId())) {
                throw bad("একই শিক্ষার্থীর মার্কস দুবার পাঠানো হয়েছে");
            }
            entries.add(entry);
        }

        // (৪) প্রকাশের পর যেকোনো বদল বা নতুন এন্ট্রিতে কারণ লাগবে
        Map<Long, Mark> saved = savedByEnrollment(es.getId(), section.getId());
        boolean anyChange = false;
        for (int i = 0; i < entries.size(); i++) {
            MarkEntryRequest entry = entries.get(i);
            Mark existing = saved.get(entry.enrollmentId());
            if (existing == null || differs(existing, entry)) {
                anyChange = true;
                break;
            }
        }
        String reason = request.reason() == null ? "" : request.reason().trim();
        if (published && anyChange && reason.length() < MIN_REASON_LENGTH) {
            throw bad("প্রকাশিত ফলের মার্কস বদলাতে কারণ লিখতে হবে (কমপক্ষে " + MIN_REASON_LENGTH + " অক্ষর)");
        }

        // (৫) সেভ ও অডিট
        List<Mark> toCreate = new ArrayList<>();
        int changed = 0;
        int unchanged = 0;
        for (int i = 0; i < entries.size(); i++) {
            MarkEntryRequest entry = entries.get(i);
            Enrollment enrollment = roster.get(entry.enrollmentId());
            Mark existing = saved.get(entry.enrollmentId());
            if (existing == null) {
                Mark mark = new Mark();
                mark.setExamSubject(es);
                mark.setEnrollment(enrollment);
                apply(mark, entry, actor);
                toCreate.add(mark);
                if (published) {
                    auditService.log("MARKS_CORRECTED", "EXAM", exam.getId(),
                            describe(enrollment, es, "নেই", entry) + " | কারণ: " + reason);
                }
            } else if (differs(existing, entry)) {
                String line = describe(enrollment, es, valueText(existing), entry);
                apply(existing, entry, actor);
                changed++;
                if (published) {
                    auditService.log("MARKS_CORRECTED", "EXAM", exam.getId(), line + " | কারণ: " + reason);
                }
            } else {
                unchanged++;
            }
        }

        try {
            markRepository.saveAll(toCreate);
            markRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "একই সময়ে অন্য কেউ এই বিষয়ের মার্কস দিয়েছেন। পাতা রিফ্রেশ করে আবার চেষ্টা করুন।");
        }

        if (!published && (!toCreate.isEmpty() || changed > 0)) {
            auditService.log("MARKS_SAVED", "EXAM", exam.getId(),
                    exam.getName() + " | " + section.getSchoolClass().getName() + " " + section.getName()
                            + " | " + es.getSubject().getName() + " | নতুন " + toCreate.size() + ", বদল " + changed);
        }
        if (published && (!toCreate.isEmpty() || changed > 0)) {
            resultService.recalculate(exam);
        }
        return new SaveMarksResult(toCreate.size(), changed, unchanged);
    }

    // ---------- মার্কস জমা (Submit) ও Admin-এর reopen ----------
    @Transactional
    public void submit(Actor actor, MarksActionRequest request) {
        Exam exam = findExam(request.examId());
        ExamSubject es = findExamSubject(exam.getId(), request.subjectId());
        Section section = findSection(request.sectionId());
        requireSectionInExamClass(exam, section);
        requireEntryAccess(actor, exam, section.getId(), request.subjectId());

        if (exam.getSession().isLocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "এই শিক্ষাবর্ষ লক করা আছে; মার্কস জমা দেওয়া যাবে না");
        }
        if (exam.isLocked()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "পরীক্ষাটি সম্পূর্ণ লক করা আছে; মার্কস জমা দেওয়া যাবে না");
        }
        if (exam.getStatus() == ExamStatus.PUBLISHED && !actor.admin()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ফল প্রকাশিত হয়ে গেছে। মার্কস জমা দেওয়া যাবে না");
        }

        MarkSubmission existing = submissionRepository
                .findByExamSubjectIdAndSectionId(es.getId(), section.getId()).orElse(null);
        if (existing != null && existing.getReopenedAt() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "এই বিষয়ের মার্কস ইতিমধ্যে জমা দেওয়া হয়েছে");
        }

        List<Enrollment> roster = sectionRoster(exam, section.getId());
        if (roster.isEmpty()) {
            throw bad("এই সেকশনে কোনো চলমান শিক্ষার্থী নেই, তাই জমা দেওয়া যাবে না");
        }
        Map<Long, Mark> saved = savedByEnrollment(es.getId(), section.getId());
        int pending = 0;
        for (int i = 0; i < roster.size(); i++) {
            if (!saved.containsKey(roster.get(i).getId())) {
                pending++;
            }
        }
        if (pending > 0) {
            throw bad("সব শিক্ষার্থীর নম্বর দেওয়া হয়নি; আরও " + pending
                    + " জনের নম্বর বা অনুপস্থিতি দিতে হবে");
        }

        MarkSubmission submission = existing != null ? existing : new MarkSubmission();
        if (submission.getExamSubject() == null) {
            submission.setExamSubject(es);
            submission.setSection(section);
        }
        submission.setSubmittedBy(actor.userId());
        submission.setSubmittedAt(Instant.now());
        submission.setReopenedBy(null);
        submission.setReopenedAt(null);
        submissionRepository.save(submission);

        auditService.log("MARKS_SUBMITTED", "EXAM", exam.getId(),
                exam.getName() + " | " + section.getSchoolClass().getName() + " " + section.getName()
                        + " | " + es.getSubject().getName() + " | " + roster.size() + " জনের মার্কস জমা");
    }

    @Transactional
    public void reopen(Actor actor, MarksActionRequest request) {
        if (actor == null || !actor.admin()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "মার্কস পুনরায় খোলা শুধু Admin পারবেন");
        }
        Exam exam = findExam(request.examId());
        ExamSubject es = findExamSubject(exam.getId(), request.subjectId());
        Section section = findSection(request.sectionId());
        requireSectionInExamClass(exam, section);

        MarkSubmission submission = submissionRepository
                .findByExamSubjectIdAndSectionId(es.getId(), section.getId()).orElse(null);
        if (submission == null || submission.getReopenedAt() != null) {
            throw bad("এই বিষয়ের মার্কস জমা করা নেই");
        }
        submission.setReopenedBy(actor.userId());
        submission.setReopenedAt(Instant.now());
        submissionRepository.save(submission);

        auditService.log("MARKS_REOPENED", "EXAM", exam.getId(),
                exam.getName() + " | " + section.getSchoolClass().getName() + " " + section.getName()
                        + " | " + es.getSubject().getName() + " | Admin পুনরায় খুলেছেন");
    }

    // ---------- ভেতরের সাহায্যকারী ----------
    private void requireEntryAccess(Actor actor, Exam exam, Long sectionId, Long subjectId) {
        // ARC-03: অনুমতি-যাচাই এখন এক জায়গায় (AttendanceAccess)
        access.requireSectionSubject(actor, exam.getSession().getId(), sectionId, subjectId,
                "এই সেকশনের এই বিষয়ে মার্কস দেওয়ার অনুমতি আপনার নেই");
    }

    private static void requireSectionInExamClass(Exam exam, Section section) {
        if (!section.getSchoolClass().getId().equals(exam.getSchoolClass().getId())) {
            throw bad("এই সেকশন এই পরীক্ষার ক্লাসের নয়");
        }
    }

    private static MarkEntryRequest normalizeAndValidateEntry(MarkEntryRequest entry, ExamSubject es) {
        if (entry.absent()) {
            if (entry.marks() != null || hasAnyComponent(entry)) {
                throw bad("অনুপস্থিত হলে নম্বর দেওয়া যাবে না");
            }
            return entry;
        }
        if (es.isHasComponents() && hasAnyComponent(entry)) {
            BigDecimal mcq = validateComponent(entry.mcqMarks(), es.getMcqFull(), "MCQ");
            BigDecimal cq = validateComponent(entry.cqMarks(), es.getCqFull(), "CQ");
            BigDecimal ca = validateComponent(entry.caMarks(), es.getCaFull(), "CA");
            BigDecimal prc = validateComponent(entry.practicalMarks(), es.getPracticalFull(), "Practical");
            BigDecimal sum = mcq.add(cq).add(ca).add(prc);
            if (sum.compareTo(es.getFullMarks()) > 0) {
                throw bad("নম্বর ফুল মার্কস (" + es.getFullMarks().stripTrailingZeros().toPlainString() + ")-এর বেশি হতে পারে না");
            }
            return new MarkEntryRequest(entry.enrollmentId(), sum, false, mcq, cq, ca, prc);
        }
        validateEntry(entry, es.getFullMarks());
        return entry;
    }

    private static boolean hasAnyComponent(MarkEntryRequest e) {
        return e.mcqMarks() != null || e.cqMarks() != null || e.caMarks() != null || e.practicalMarks() != null;
    }

    private static BigDecimal validateComponent(BigDecimal value, BigDecimal max, String label) {
        BigDecimal v = value == null ? BigDecimal.ZERO : value;
        if (v.signum() < 0) {
            throw bad(label + " নম্বর ঋণাত্মক হতে পারে না");
        }
        BigDecimal cap = max == null ? BigDecimal.ZERO : max;
        if (v.compareTo(cap) > 0) {
            throw bad(label + " নম্বর সর্বোচ্চ (" + cap.stripTrailingZeros().toPlainString() + ")-এর বেশি হতে পারে না");
        }
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private static void validateEntry(MarkEntryRequest entry, BigDecimal fullMarks) {
        if (entry.absent()) {
            if (entry.marks() != null) {
                throw bad("অনুপস্থিত হলে নম্বর দেওয়া যাবে না");
            }
            return;
        }
        if (entry.marks() == null) {
            throw bad("নম্বর দিন, অথবা অনুপস্থিত চিহ্ন দিন");
        }
        if (entry.marks().signum() < 0) {
            throw bad("নম্বর ঋণাত্মক হতে পারে না");
        }
        if (entry.marks().compareTo(fullMarks) > 0) {
            throw bad("নম্বর ফুল মার্কস (" + fullMarks.stripTrailingZeros().toPlainString() + ")-এর বেশি হতে পারে না");
        }
    }

    private static boolean differs(Mark existing, MarkEntryRequest entry) {
        if (existing.isAbsent() != entry.absent()) {
            return true;
        }
        if (entry.absent()) {
            return false;
        }
        if (existing.getMarksObtained().compareTo(entry.marks()) != 0) {
            return true;
        }
        return !sameDec(existing.getMcqMarks(), entry.mcqMarks())
                || !sameDec(existing.getCqMarks(), entry.cqMarks())
                || !sameDec(existing.getCaMarks(), entry.caMarks())
                || !sameDec(existing.getPracticalMarks(), entry.practicalMarks());
    }

    private static boolean sameDec(BigDecimal a, BigDecimal b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        return a.compareTo(b) == 0;
    }

    private static void apply(Mark mark, MarkEntryRequest entry, Actor actor) {
        mark.setAbsent(entry.absent());
        if (entry.absent()) {
            mark.setMarksObtained(null);
            mark.setMcqMarks(null);
            mark.setCqMarks(null);
            mark.setCaMarks(null);
            mark.setPracticalMarks(null);
        } else {
            mark.setMarksObtained(entry.marks().setScale(2, RoundingMode.HALF_UP));
            mark.setMcqMarks(entry.mcqMarks());
            mark.setCqMarks(entry.cqMarks());
            mark.setCaMarks(entry.caMarks());
            mark.setPracticalMarks(entry.practicalMarks());
        }
        mark.setEnteredBy(actor.userId());
    }

    private static String valueText(Mark mark) {
        return mark.isAbsent() ? "অনুপস্থিত" : mark.getMarksObtained().stripTrailingZeros().toPlainString();
    }

    private static String describe(Enrollment e, ExamSubject es, String oldText, MarkEntryRequest entry) {
        String newText = entry.absent() ? "অনুপস্থিত" : entry.marks().stripTrailingZeros().toPlainString();
        return "রোল " + e.getRollNumber() + " (" + e.getStudent().getStudentCode() + ") "
                + es.getSubject().getName() + ": " + oldText + " → " + newText;
    }

    private MarkTarget target(Section section, ExamSubject es) {
        return new MarkTarget(
                section.getId(), section.getName(), section.getSchoolClass().getName(),
                es.getSubject().getId(), es.getSubject().getName(), es.getSubject().getCode(),
                es.getFullMarks(), es.getPassMarks(), es.isOptional(),
                es.isHasComponents(), es.getMcqFull(), es.getCqFull(), es.getCaFull(), es.getPracticalFull());
    }

    private List<Enrollment> sectionRoster(Exam exam, Long sectionId) {
        return enrollmentRepository.findInClassAndSession(
                        exam.getSession().getId(), exam.getSchoolClass().getId(), EnrollmentStatus.ACTIVE).stream()
                .filter(e -> e.getSection().getId().equals(sectionId))
                .toList();
    }

    private Map<Long, Mark> savedByEnrollment(Long examSubjectId, Long sectionId) {
        Map<Long, Mark> map = new HashMap<>();
        List<Mark> marks = markRepository.findForSectionAndExamSubject(examSubjectId, sectionId);
        for (int i = 0; i < marks.size(); i++) {
            Mark mark = marks.get(i);
            map.put(mark.getEnrollment().getId(), mark);
        }
        return map;
    }

    // ---------- মার্কস এন্ট্রি অগ্রগতি (Progress / Status) ----------
    @Transactional(readOnly = true)
    public com.sms.studentmanagement.dto.MarkDtos.ExamMarksProgressResponse progress(Actor actor, Long examId) {
        Exam exam = findExam(examId);
        requireExamAccess(actor, exam);
        List<ExamSubject> examSubjects = examSubjectRepository.findAllWithSubject(exam.getId());
        List<Section> sections = sectionRepository.findBySchoolClassIdOrderByName(exam.getSchoolClass().getId());

        // শিক্ষক শুধু নিজের বরাদ্দ সেকশন-বিষয়ের অগ্রগতি দেখেন
        Set<String> allowed = null;
        if (actor != null && !actor.admin()) {
            allowed = new HashSet<>();
            List<MarkTarget> myTargets = targets(actor, examId);
            for (int i = 0; i < myTargets.size(); i++) {
                MarkTarget t = myTargets.get(i);
                allowed.add(t.sectionId() + ":" + t.subjectId());
            }
        }

        List<com.sms.studentmanagement.dto.MarkDtos.SubjectMarksProgress> progressList = new ArrayList<>();
        int totalSheets = 0;
        int completedSheets = 0;
        int totalExpectedMarks = 0;
        int totalEnteredMarks = 0;

        for (int i = 0; i < sections.size(); i++) {
            Section section = sections.get(i);
            if (!section.isActive()) {
                continue;
            }

            List<Enrollment> roster = sectionRoster(exam, section.getId());
            int studentCount = roster.size();

            for (int j = 0; j < examSubjects.size(); j++) {
                ExamSubject es = examSubjects.get(j);
                if (allowed != null && !allowed.contains(section.getId() + ":" + es.getSubject().getId())) {
                    continue;
                }
                totalSheets++;

                Map<Long, Mark> saved = savedByEnrollment(es.getId(), section.getId());
                int entered = 0;
                int absent = 0;

                for (int k = 0; k < roster.size(); k++) {
                    Mark m = saved.get(roster.get(k).getId());
                    if (m != null) {
                        if (m.isAbsent()) {
                            absent++;
                        } else {
                            entered++;
                        }
                    }
                }

                int totalRecorded = entered + absent;
                int pending = Math.max(0, studentCount - totalRecorded);
                totalExpectedMarks += studentCount;
                totalEnteredMarks += totalRecorded;

                BigDecimal percentage = BigDecimal.ZERO;
                if (studentCount > 0) {
                    percentage = BigDecimal.valueOf(totalRecorded)
                            .multiply(BigDecimal.valueOf(100))
                            .divide(BigDecimal.valueOf(studentCount), 2, RoundingMode.HALF_UP);
                }

                String status = (totalRecorded == studentCount && studentCount > 0) ? "COMPLETED" :
                        (totalRecorded > 0 ? "PARTIAL" : "NOT_STARTED");
                if ("COMPLETED".equals(status)) {
                    completedSheets++;
                }

                String teacherName = "অনির্ধারিত";
                java.util.Optional<TeacherAssignment> ta = assignmentRepository
                        .findBySessionIdAndSectionIdAndSubjectId(exam.getSession().getId(), section.getId(), es.getSubject().getId());
                if (ta.isPresent()) {
                    teacherName = ta.get().getTeacher().getFullName();
                }

                progressList.add(new com.sms.studentmanagement.dto.MarkDtos.SubjectMarksProgress(
                        section.getId(),
                        section.getName(),
                        es.getSubject().getId(),
                        es.getSubject().getName(),
                        es.getSubject().getCode(),
                        teacherName,
                        studentCount,
                        entered,
                        absent,
                        pending,
                        percentage,
                        status));
            }
        }

        BigDecimal overallPercentage = BigDecimal.ZERO;
        if (totalExpectedMarks > 0) {
            overallPercentage = BigDecimal.valueOf(totalEnteredMarks)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(totalExpectedMarks), 2, RoundingMode.HALF_UP);
        }

        return new com.sms.studentmanagement.dto.MarkDtos.ExamMarksProgressResponse(
                exam.getId(),
                exam.getName(),
                exam.getSchoolClass().getName(),
                exam.getSession().getName(),
                totalSheets,
                completedSheets,
                totalExpectedMarks,
                totalEnteredMarks,
                overallPercentage,
                progressList);
    }

    /** Admin সব পরীক্ষার মার্কস দেখেন; শিক্ষক শুধু নিজের বরাদ্দ ক্লাস-সেশনের পরীক্ষার মার্কস দেখেন। */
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
            throw new ApiException(HttpStatus.FORBIDDEN, "এই পরীক্ষার মার্কস দেখার অনুমতি নেই");
        }
    }

    private Exam findExam(Long id) {
        return examRepository.findWithRefs(id).orElseThrow(() -> new NotFoundException("পরীক্ষা পাওয়া যায়নি"));
    }

    private ExamSubject findExamSubject(Long examId, Long subjectId) {
        return examSubjectRepository.findByExamIdAndSubjectId(examId, subjectId)
                .orElseThrow(() -> new NotFoundException("এই বিষয় এই পরীক্ষায় নেই"));
    }

    private Section findSection(Long id) {
        return sectionRepository.findById(id).orElseThrow(() -> new NotFoundException("সেকশন পাওয়া যায়নি"));
    }

    private static ApiException bad(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }
}