package com.sms.studentmanagement.service;

import com.sms.studentmanagement.config.ResultProperties;
import com.sms.studentmanagement.dto.ExamDtos.ExamResponse;
import com.sms.studentmanagement.dto.ResultDtos.ExamResultAnalysis;
import com.sms.studentmanagement.dto.ResultDtos.GradeDistributionRow;
import com.sms.studentmanagement.dto.ResultDtos.MissingMark;
import com.sms.studentmanagement.dto.ResultDtos.PublishResult;
import com.sms.studentmanagement.dto.ResultDtos.ResultPreview;
import com.sms.studentmanagement.dto.ResultDtos.ResultRow;
import com.sms.studentmanagement.dto.ResultDtos.ResultSubjectRow;
import com.sms.studentmanagement.dto.ResultDtos.SubjectAnalysisRow;
import com.sms.studentmanagement.entity.ClassSubject;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.ExamResult;
import com.sms.studentmanagement.entity.ExamStatus;
import com.sms.studentmanagement.entity.ExamSubject;
import com.sms.studentmanagement.entity.Mark;
import com.sms.studentmanagement.entity.ResultSubject;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.TeacherAssignment;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.ClassSubjectRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.ExamResultRepository;
import com.sms.studentmanagement.repository.ExamSubjectRepository;
import com.sms.studentmanagement.repository.MarkRepository;
import com.sms.studentmanagement.repository.ResultSubjectRepository;
import com.sms.studentmanagement.repository.TeacherAssignmentRepository;
import com.sms.studentmanagement.security.Actor;
import com.sms.studentmanagement.util.GradeBand;
import com.sms.studentmanagement.util.MeritRanker;
import com.sms.studentmanagement.util.ResultCalculator;
import com.sms.studentmanagement.util.ResultCalculator.SubjectInput;
import com.sms.studentmanagement.util.ResultCalculator.SubjectResult;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ResultService {

    private static final int MAX_MISSING_SHOWN = 20;

    private final ExamRepository examRepository;
    private final ExamSubjectRepository examSubjectRepository;
    private final ClassSubjectRepository classSubjectRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final MarkRepository markRepository;
    private final ExamResultRepository resultRepository;
    private final ResultSubjectRepository resultSubjectRepository;
    private final TeacherAssignmentRepository assignmentRepository;
    private final GradeScaleService gradeScaleService;
    private final ResultProperties properties;
    private final AttendanceAccess access;
    private final AuditService auditService;

    private record Computed(Enrollment enrollment, ResultCalculator.Result result) {
    }

    private record Plan(
            List<ExamSubject> subjects,
            List<Computed> computed,
            List<MissingMark> missing,
            Map<String, Mark> markByKey) {
    }

    private record Positions(Map<Long, Integer> inClass, Map<Long, Integer> inSection) {
    }

    // ---------- প্রকাশের আগে প্রিভিউ (শুধু Admin, Controller-এ তালা) ----------
    @Transactional(readOnly = true)
    public ResultPreview preview(Long examId) {
        Exam exam = findExam(examId);
        if (exam.getStatus() != ExamStatus.DRAFT) {
            throw conflict("এই পরীক্ষার ফল প্রকাশিত হয়ে গেছে। ফলাফল পাতা থেকে দেখুন");
        }
        List<Enrollment> roster = activeRoster(exam);
        Plan plan = plan(exam, roster);
        Positions positions = positions(plan.computed());
        Map<Long, ExamSubject> subjectById = plan.subjects().stream()
                .collect(Collectors.toMap(ExamSubject::getId, s -> s));

        List<ResultRow> rows = plan.computed().stream()
                .map(c -> previewRow(c, subjectById, positions))
                .sorted(rowOrder(false))
                .toList();
        List<MissingMark> shown = plan.missing().stream().limit(MAX_MISSING_SHOWN).toList();
        return new ResultPreview(ExamResponse.from(exam), roster.size(), plan.computed().size(),
                shown, plan.missing().size(), rows);
    }

    // ---------- প্রকাশ ----------
    @Transactional
    public PublishResult publish(Long examId) {
        Exam exam = findExam(examId);
        if (exam.getStatus() != ExamStatus.DRAFT) {
            throw conflict("এই পরীক্ষার ফল আগেই প্রকাশিত হয়েছে");
        }
        List<Enrollment> roster = activeRoster(exam);
        if (roster.isEmpty()) {
            throw bad("এই ক্লাসে এই সেশনে কোনো চলমান শিক্ষার্থী নেই");
        }
        Plan plan = plan(exam, roster);
        if (!plan.missing().isEmpty()) {
            String sample = plan.missing().stream().limit(3)
                    .map(m -> m.studentName() + " (" + m.subjectName() + ")")
                    .collect(Collectors.joining(", "));
            throw conflict(plan.missing().size() + "টা মার্কস এন্ট্রি বাকি, তাই প্রকাশ করা যাচ্ছে না। যেমন: " + sample);
        }

        store(exam, plan);
        exam.setStatus(ExamStatus.PUBLISHED);
        exam.setPublishedAt(Instant.now());

        int passed = (int) plan.computed().stream().filter(c -> c.result().passed()).count();
        int failed = plan.computed().size() - passed;
        auditService.log("EXAM_PUBLISHED", "EXAM", exam.getId(),
                exam.getName() + " | " + exam.getSchoolClass().getName() + " | "
                        + plan.computed().size() + " জন, পাস " + passed + ", ফেল " + failed);
        return new PublishResult(plan.computed().size(), passed, failed);
    }

    /** প্রকাশের পর মার্কস সংশোধন হলে MarksService এটা ডাকে। যারা আগে ফলের তালিকায় ছিল শুধু তাদের হিসাব। */
    @Transactional
    public void recalculate(Exam exam) {
        List<Enrollment> roster = resultRepository.findAllForExam(exam.getId()).stream()
                .map(ExamResult::getEnrollment)
                .toList();
        Plan plan = plan(exam, roster);
        if (!plan.missing().isEmpty()) {
            throw conflict("ফল নতুন করে হিসাব করা যায়নি: কিছু মার্কস পাওয়া যাচ্ছে না");
        }
        store(exam, plan);
        // QUA-04: মার্কস সংশোধনের পর ফলের পুনঃহিসাবও অডিটে থাকবে
        auditService.log("RESULT_RECALCULATED", "EXAM", exam.getId(),
                exam.getName() + " | " + exam.getSchoolClass().getName() + " | "
                        + plan.computed().size() + " জনের ফল নতুন করে হিসাব হয়েছে");
    }

    // ---------- প্রকাশিত ফল দেখা ----------
    @Transactional(readOnly = true)
    public List<ResultRow> results(Actor actor, Long examId, Long sectionId) {
        Exam exam = findExam(examId);
        if (!actor.admin()) {
            if (sectionId == null) {
                throw bad("সেকশন বাছুন");
            }
            Teacher teacher = access.activeTeacher(actor);
            List<TeacherAssignment> assignments =
                    assignmentRepository.findAllForTeacher(teacher.getId(), exam.getSession().getId());
            boolean allowed = false;
            for (int i = 0; i < assignments.size(); i++) {
                TeacherAssignment ta = assignments.get(i);
                if (ta.getSection().getId().equals(sectionId)
                        && ta.getSection().getSchoolClass().getId().equals(exam.getSchoolClass().getId())) {
                    allowed = true;
                    break;
                }
            }
            if (!allowed) {
                throw new ApiException(HttpStatus.FORBIDDEN, "এই সেকশনের ফল দেখার অনুমতি আপনার নেই");
            }
        }
        if (exam.getStatus() != ExamStatus.PUBLISHED) {
            throw conflict("এই পরীক্ষার ফল এখনো প্রকাশিত হয়নি");
        }

        Map<Long, List<ResultSubject>> subjectsByResult = resultSubjectRepository.findAllForExam(examId).stream()
                .collect(Collectors.groupingBy(rs -> rs.getResult().getId()));
        return resultRepository.findAllForExam(examId).stream()
                .filter(r -> sectionId == null || r.getEnrollment().getSection().getId().equals(sectionId))
                .map(r -> storedRow(r, subjectsByResult.getOrDefault(r.getId(), List.of())))
                .sorted(rowOrder(sectionId != null))
                .toList();
    }

    // ---------- ফলাফল বিশ্লেষণ (Result Analysis) ----------
    @Transactional(readOnly = true)
    public ExamResultAnalysis analyze(Actor actor, Long examId, Long sectionId) {
        List<ResultRow> rows = results(actor, examId, sectionId);
        if (rows.isEmpty()) {
            return new ExamResultAnalysis(
                    0, 0, 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, List.of(), List.of());
        }

        int total = rows.size();
        int passed = (int) rows.stream().filter(ResultRow::passed).count();
        int failed = total - passed;
        BigDecimal passRate = BigDecimal.valueOf(passed * 100.0 / total).setScale(2, RoundingMode.HALF_UP);

        BigDecimal highest = rows.stream()
                .map(ResultRow::totalMarks)
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
        BigDecimal lowest = rows.stream()
                .map(ResultRow::totalMarks)
                .min(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);
        BigDecimal gpaSum = rows.stream().map(ResultRow::gpa).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal avgGpa = gpaSum.divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);

        Map<String, Integer> gradeCounts = new java.util.LinkedHashMap<>();
        for (GradeBand band : gradeScaleService.currentBands()) {
            gradeCounts.put(band.grade(), 0);
        }
        for (ResultRow row : rows) {
            gradeCounts.merge(row.grade(), 1, Integer::sum);
        }
        List<GradeDistributionRow> gradeDist = gradeCounts.entrySet().stream()
                .map(entry -> new GradeDistributionRow(
                        entry.getKey(),
                        entry.getValue(),
                        BigDecimal.valueOf(entry.getValue() * 100.0 / total).setScale(2, RoundingMode.HALF_UP)))
                .toList();

        List<ExamSubject> subjects = examSubjectRepository.findAllWithSubject(examId);
        Map<Long, List<ResultSubjectRow>> bySubject = new HashMap<>();
        for (ResultRow row : rows) {
            for (ResultSubjectRow sub : row.subjects()) {
                bySubject.computeIfAbsent(sub.examSubjectId(), k -> new ArrayList<>()).add(sub);
            }
        }

        List<SubjectAnalysisRow> subjectAnalysis = new ArrayList<>();
        for (ExamSubject es : subjects) {
            List<ResultSubjectRow> list = bySubject.getOrDefault(es.getId(), List.of());
            if (list.isEmpty()) {
                continue;
            }
            int absentCount = (int) list.stream().filter(ResultSubjectRow::absent).count();
            int appeared = list.size() - absentCount;
            int subPassed = (int) list.stream().filter(ResultSubjectRow::passed).count();
            int subFailed = list.size() - subPassed;
            BigDecimal subPassRate = BigDecimal.valueOf(subPassed * 100.0 / list.size())
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal subHighest = list.stream()
                    .filter(s -> !s.absent() && s.marks() != null)
                    .map(ResultSubjectRow::marks)
                    .max(Comparator.naturalOrder())
                    .orElse(BigDecimal.ZERO);
            BigDecimal subSum = list.stream()
                    .filter(s -> !s.absent() && s.marks() != null)
                    .map(ResultSubjectRow::marks)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal subAvg = appeared > 0
                    ? subSum.divide(BigDecimal.valueOf(appeared), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            subjectAnalysis.add(new SubjectAnalysisRow(
                    es.getId(),
                    es.getSubject().getName(),
                    es.isOptional(),
                    es.getFullMarks(),
                    appeared,
                    absentCount,
                    subPassed,
                    subFailed,
                    subPassRate,
                    subHighest,
                    subAvg));
        }

        return new ExamResultAnalysis(
                total, passed, failed, passRate, highest, lowest, avgGpa, gradeDist, subjectAnalysis);
    }

    // ---------- ভেতরের হিসাব ----------
    private Plan plan(Exam exam, List<Enrollment> roster) {
        List<ExamSubject> subjects = examSubjectRepository.findAllWithSubject(exam.getId());
        if (subjects.stream().noneMatch(s -> !s.isOptional())) {
            throw bad("পরীক্ষায় কমপক্ষে একটা আবশ্যিক বিষয় লাগবে");
        }
        Map<String, Mark> markByKey = new HashMap<>();
        List<Mark> allMarks = markRepository.findAllForExam(exam.getId());
        for (int i = 0; i < allMarks.size(); i++) {
            Mark mark = allMarks.get(i);
            markByKey.put(mark.getEnrollment().getId() + ":" + mark.getExamSubject().getId(), mark);
        }
        List<GradeBand> bands = gradeScaleService.currentBands();
        Map<Long, String> groupBySubjectId = new HashMap<>();
        for (ClassSubject cs : classSubjectRepository.findAllWithSubject(exam.getSchoolClass().getId())) {
            groupBySubjectId.putIfAbsent(cs.getSubject().getId(), normalizeGroup(cs.getSubjectGroup()));
        }

        List<Computed> computed = new ArrayList<>();
        List<MissingMark> missing = new ArrayList<>();
        for (int i = 0; i < roster.size(); i++) {
            Enrollment enrollment = roster.get(i);
            String studentGroup = normalizeGroup(
                    enrollment.getGroupName() != null
                            ? enrollment.getGroupName()
                            : enrollment.getSection().getGroupName());
            List<SubjectInput> inputs = new ArrayList<>();
            boolean complete = true;
            for (int j = 0; j < subjects.size(); j++) {
                ExamSubject es = subjects.get(j);
                Mark mark = markByKey.get(enrollment.getId() + ":" + es.getId());
                String subjectGroup = groupBySubjectId.getOrDefault(es.getSubject().getId(), "COMMON");
                boolean groupMismatch = !"COMMON".equals(subjectGroup)
                        && !"COMMON".equals(studentGroup)
                        && !subjectGroup.equals(studentGroup);
                if (groupMismatch && mark == null) {
                    continue;
                }
                if (mark == null && !es.isOptional()) {
                    complete = false;
                    missing.add(new MissingMark(enrollment.getId(), enrollment.getStudent().getFullName(),
                            enrollment.getRollNumber(), enrollment.getSection().getName(), es.getSubject().getName()));
                }
                inputs.add(new SubjectInput(
                        es.getId(), es.getFullMarks(), es.getPassMarks(), es.isOptional(),
                        mark != null, mark != null && mark.isAbsent(), mark == null ? null : mark.getMarksObtained(),
                        es.getSubject().getId(),
                        es.getCombinedPairSubject() != null ? es.getCombinedPairSubject().getId() : null,
                        es.getCqPass(), es.getMcqPass(), es.getPracticalPass(),
                        mark == null ? null : mark.getCqMarks(),
                        mark == null ? null : mark.getMcqMarks(),
                        mark == null ? null : mark.getPracticalMarks()));
            }
            if (complete) {
                computed.add(new Computed(enrollment, ResultCalculator.calculate(
                        inputs, bands, properties.getOptionalBaseGpa(), properties.getMaxGpa())));
            }
        }
        return new Plan(subjects, computed, missing, markByKey);
    }

    private Positions positions(List<Computed> computed) {
        Map<Long, Integer> inClass = MeritRanker.rank(entries(computed));
        Map<Long, Integer> inSection = new HashMap<>();
        Map<Long, List<Computed>> bySection = computed.stream()
                .collect(Collectors.groupingBy(c -> c.enrollment().getSection().getId()));
        List<List<Computed>> groups = new ArrayList<>(bySection.values());
        for (int i = 0; i < groups.size(); i++) {
            inSection.putAll(MeritRanker.rank(entries(groups.get(i))));
        }
        return new Positions(inClass, inSection);
    }

    private static List<MeritRanker.Entry> entries(List<Computed> list) {
        return list.stream()
                .map(c -> new MeritRanker.Entry(
                        c.enrollment().getId(), c.result().passed(), c.result().gpa(), c.result().totalMarks()))
                .toList();
    }

    /** আগের ফল মুছে নতুন করে সেভ (প্রকাশ ও সংশোধনের পর হিসাব, দুই জায়গাতেই) */
    private void store(Exam exam, Plan plan) {
        Positions positions = positions(plan.computed());
        Map<Long, ExamSubject> subjectById = plan.subjects().stream()
                .collect(Collectors.toMap(ExamSubject::getId, s -> s));

        resultSubjectRepository.deleteByResultExamId(exam.getId());
        resultSubjectRepository.flush();
        resultRepository.deleteByExamId(exam.getId());
        resultRepository.flush();

        List<ResultSubject> subjectRows = new ArrayList<>();
        for (int i = 0; i < plan.computed().size(); i++) {
            Computed c = plan.computed().get(i);
            ResultCalculator.Result calc = c.result();
            ExamResult row = new ExamResult();
            row.setExam(exam);
            row.setEnrollment(c.enrollment());
            row.setTotalMarks(calc.totalMarks().setScale(2, RoundingMode.HALF_UP));
            row.setTotalFullMarks(calc.totalFullMarks().setScale(2, RoundingMode.HALF_UP));
            row.setAverageMarks(calc.averageMarks());
            row.setGpa(calc.gpa());
            row.setGrade(calc.grade());
            row.setPassed(calc.passed());
            row.setPositionInClass(positions.inClass().get(c.enrollment().getId()));
            row.setPositionInSection(positions.inSection().get(c.enrollment().getId()));
            resultRepository.save(row);

            List<SubjectResult> subResults = calc.subjects();
            for (int j = 0; j < subResults.size(); j++) {
                SubjectResult sr = subResults.get(j);
                if (!sr.counted()) {
                    continue;
                }
                ResultSubject rs = new ResultSubject();
                rs.setResult(row);
                rs.setExamSubject(subjectById.get(sr.examSubjectId()));
                rs.setMarksObtained(sr.marks());
                Mark mark = plan.markByKey().get(c.enrollment().getId() + ":" + sr.examSubjectId());
                if (mark != null && !sr.absent()) {
                    rs.setMcqMarks(mark.getMcqMarks());
                    rs.setCqMarks(mark.getCqMarks());
                    rs.setCaMarks(mark.getCaMarks());
                    rs.setPracticalMarks(mark.getPracticalMarks());
                }
                rs.setAbsent(sr.absent());
                rs.setGrade(sr.grade());
                rs.setGradePoint(sr.gradePoint());
                rs.setPassed(sr.passed());
                subjectRows.add(rs);
            }
        }
        resultSubjectRepository.saveAll(subjectRows);
    }

    // ---------- ResultRow বানানো ----------
    private ResultRow previewRow(Computed c, Map<Long, ExamSubject> subjectById, Positions positions) {
        Enrollment e = c.enrollment();
        ResultCalculator.Result r = c.result();
        List<ResultSubjectRow> subjects = r.subjects().stream()
                .filter(SubjectResult::counted)
                .map(sr -> {
                    ExamSubject es = subjectById.get(sr.examSubjectId());
                    return new ResultSubjectRow(
                            es.getId(), es.getSubject().getName(), es.getSubject().getCode(), es.isOptional(),
                            es.getFullMarks(), es.getPassMarks(), sr.marks(), sr.absent(),
                            sr.grade(), sr.gradePoint(), sr.passed());
                })
                .sorted(Comparator.comparing(ResultSubjectRow::subjectName))
                .toList();
        return new ResultRow(
                null, e.getId(), e.getStudent().getId(), e.getStudent().getStudentCode(), e.getStudent().getFullName(),
                e.getSection().getId(), e.getSection().getName(), e.getRollNumber(),
                r.totalMarks(), r.totalFullMarks(), r.averageMarks(), r.gpa(), r.grade(), r.passed(),
                positions.inClass().get(e.getId()), positions.inSection().get(e.getId()), subjects);
    }

    private ResultRow storedRow(ExamResult r, List<ResultSubject> storedSubjects) {
        Enrollment e = r.getEnrollment();
        List<ResultSubjectRow> subjects = storedSubjects.stream()
                .map(rs -> {
                    ExamSubject es = rs.getExamSubject();
                    return new ResultSubjectRow(
                            es.getId(), es.getSubject().getName(), es.getSubject().getCode(), es.isOptional(),
                            es.getFullMarks(), es.getPassMarks(), rs.getMarksObtained(), rs.isAbsent(),
                            rs.getGrade(), rs.getGradePoint(), rs.isPassed(),
                            rs.getMcqMarks(), rs.getCqMarks(), rs.getCaMarks(), rs.getPracticalMarks());
                })
                .sorted(Comparator.comparing(ResultSubjectRow::subjectName))
                .toList();
        return new ResultRow(
                r.getId(), e.getId(), e.getStudent().getId(), e.getStudent().getStudentCode(), e.getStudent().getFullName(),
                e.getSection().getId(), e.getSection().getName(), e.getRollNumber(),
                r.getTotalMarks(), r.getTotalFullMarks(), r.getAverageMarks(), r.getGpa(), r.getGrade(), r.isPassed(),
                r.getPositionInClass(), r.getPositionInSection(), subjects);
    }

    /** পাস করারা আগে (অবস্থান অনুযায়ী), ফেলরা পরে (রোল অনুযায়ী) */
    private static Comparator<ResultRow> rowOrder(boolean bySection) {
        return Comparator.comparing((ResultRow r) -> !r.passed())
                .thenComparing(
                        (ResultRow r) -> bySection ? r.positionInSection() : r.positionInClass(),
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparingInt(ResultRow::rollNumber);
    }

    private List<Enrollment> activeRoster(Exam exam) {
        return enrollmentRepository.findInClassAndSession(
                exam.getSession().getId(), exam.getSchoolClass().getId(), EnrollmentStatus.ACTIVE);
    }

    private Exam findExam(Long id) {
        return examRepository.findWithRefs(id).orElseThrow(() -> new NotFoundException("পরীক্ষা পাওয়া যায়নি"));
    }

    private static String normalizeGroup(String raw) {
        if (raw == null || raw.isBlank()) {
            return "COMMON";
        }
        String u = raw.trim().toUpperCase(java.util.Locale.ROOT);
        if ("SCIENCE".equals(u) || "বিজ্ঞান".equals(raw.trim())) {
            return "SCIENCE";
        }
        if ("ARTS".equals(u) || "HUMANITIES".equals(u) || "মানবিক".equals(raw.trim())) {
            return "HUMANITIES";
        }
        if ("COMMERCE".equals(u) || "BUSINESS".equals(u) || "BUSINESS_STUDIES".equals(u)
                || "ব্যবসায় শিক্ষা".equals(raw.trim())) {
            return "BUSINESS_STUDIES";
        }
        return "COMMON";
    }

    private static ApiException bad(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }

    private static ApiException conflict(String message) {
        return new ApiException(HttpStatus.CONFLICT, message);
    }
}