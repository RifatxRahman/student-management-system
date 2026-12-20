package com.sms.studentmanagement.service;

import com.sms.studentmanagement.config.ResultProperties;
import com.sms.studentmanagement.dto.AttendanceCountRow;
import com.sms.studentmanagement.dto.DocumentPrintDtos.AdmitBundleResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.AdmitStudentRow;
import com.sms.studentmanagement.dto.DocumentPrintDtos.CombinedExamSummaryRow;
import com.sms.studentmanagement.dto.DocumentPrintDtos.CombinedMarksheetBundleResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.CombinedStudentRow;
import com.sms.studentmanagement.dto.DocumentPrintDtos.CombinedSubjectExamPart;
import com.sms.studentmanagement.dto.DocumentPrintDtos.CombinedSubjectRow;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListStudentRow;
import com.sms.studentmanagement.dto.DocumentPrintDtos.FeeReceiptBundleResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.GenderCount;
import com.sms.studentmanagement.dto.DocumentPrintDtos.IdCardBundleResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.IdCardStudentRow;
import com.sms.studentmanagement.dto.DocumentPrintDtos.MarksheetBundleResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.MarksheetStudentRow;
import com.sms.studentmanagement.dto.DocumentPrintDtos.ResultSummaryClassRow;
import com.sms.studentmanagement.dto.DocumentPrintDtos.ResultSummaryResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.TeacherMonthlyReportResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.TeacherMonthlyReportRow;
import com.sms.studentmanagement.dto.ExamDtos.ExamDetail;
import com.sms.studentmanagement.dto.ExamDtos.ExamResponse;
import com.sms.studentmanagement.dto.FeeCollectionDtos.InvoiceItemResponse;
import com.sms.studentmanagement.dto.FeeCollectionDtos.InvoiceResponse;
import com.sms.studentmanagement.dto.FeeCollectionDtos.PaymentReceiptResponse;
import com.sms.studentmanagement.dto.GradeScaleDtos.GradeBandResponse;
import com.sms.studentmanagement.dto.InstitutionDtos.DocumentTemplateResponse;
import com.sms.studentmanagement.dto.InstitutionDtos.InstitutionResponse;
import com.sms.studentmanagement.dto.ResultDtos.ResultRow;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.AttendanceStatus;
import com.sms.studentmanagement.entity.DocumentType;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.ExamResult;
import com.sms.studentmanagement.entity.ExamSeatPlan;
import com.sms.studentmanagement.entity.ExamStatus;
import com.sms.studentmanagement.entity.ExamSubject;
import com.sms.studentmanagement.entity.ExamType;
import com.sms.studentmanagement.entity.FeePayment;
import com.sms.studentmanagement.entity.Gender;
import com.sms.studentmanagement.entity.GuardianRelation;
import com.sms.studentmanagement.entity.Holiday;
import com.sms.studentmanagement.entity.Institution;
import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.entity.InvoiceStatus;
import com.sms.studentmanagement.entity.ResultSubject;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.TeacherAttendance;
import com.sms.studentmanagement.entity.TeacherAttendanceStatus;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.AttendanceRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.ExamResultRepository;
import com.sms.studentmanagement.repository.ExamSeatPlanRepository;
import com.sms.studentmanagement.repository.ExamSubjectRepository;
import com.sms.studentmanagement.repository.FeePaymentRepository;
import com.sms.studentmanagement.repository.HolidayRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.ResultSubjectRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.TeacherAttendanceRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import com.sms.studentmanagement.security.Actor;
import com.sms.studentmanagement.util.GradeBand;
import com.sms.studentmanagement.util.MeritRanker;
import com.sms.studentmanagement.util.QrCodeSvg;
import com.sms.studentmanagement.util.QrCodeSvg.QrData;
import com.sms.studentmanagement.util.ResultCalculator;
import com.sms.studentmanagement.util.ResultCalculator.SubjectInput;
import com.sms.studentmanagement.util.ResultCalculator.SubjectResult;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DocumentPrintService {

    private final ResultService resultService;
    private final ExamService examService;
    private final GradeScaleService gradeScaleService;
    private final InstitutionService institutionService;
    private final DocumentTemplateService templateService;
    private final ExamRepository examRepository;
    private final ExamSubjectRepository examSubjectRepository;
    private final ExamResultRepository examResultRepository;
    private final ExamSeatPlanRepository examSeatPlanRepository;
    private final ResultSubjectRepository resultSubjectRepository;
    private final AcademicSessionRepository sessionRepository;
    private final SchoolClassRepository classRepository;
    private final ResultProperties resultProperties;
    private final StudentRepository studentRepository;
    private final StudentGuardianRepository studentGuardianRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final SectionRepository sectionRepository;
    private final AttendanceRepository attendanceRepository;
    private final InvoiceRepository invoiceRepository;
    private final FeePaymentRepository feePaymentRepository;
    private final TeacherRepository teacherRepository;
    private final TeacherAttendanceRepository teacherAttendanceRepository;
    private final HolidayRepository holidayRepository;
    private final AttendanceAccess access;
    private final ActorNameResolver actorNameResolver;

    private static final Pattern BILLING_MONTH_PATTERN = Pattern.compile("^(\\d{4})-(\\d{2})$");
    private static final LocalTime EARLY_OUT_CUTOFF = LocalTime.of(15, 0);

    @Transactional(readOnly = true)
    public MarksheetBundleResponse getMarksheetBundle(
            Actor actor, Long examId, Long sectionId, Long institutionId, Long templateId) {
        ExamDetail examDetail = examService.get(actor, examId);
        List<ResultRow> rawRows = resultService.results(actor, examId, sectionId);
        Exam examEntity = examRepository.findById(examId)
                .orElseThrow(() -> new NotFoundException("পরীক্ষা পাওয়া যায়নি"));

        Institution institution = resolveInstitutionForSection(institutionId, sectionId);
        DocumentTemplateResponse template = templateService.resolveTemplate(
                institution.getId(), DocumentType.MARKSHEET, templateId);

        // শিক্ষক শুধু নিজের সেকশনের ফল থেকে সর্বোচ্চ নম্বর দেখেন; Admin পুরো পরীক্ষার।
        Set<Long> highestScopeSections = actor.admin()
                ? null
                : rawRows.stream().map(ResultRow::sectionId).collect(Collectors.toSet());
        Map<Long, BigDecimal> highestBySubject = computeHighestMarks(examId, highestScopeSections);

        if (rawRows.isEmpty()) {
            return new MarksheetBundleResponse(
                    InstitutionResponse.from(institution),
                    template,
                    examDetail.exam(),
                    gradeScaleService.get(),
                    highestBySubject,
                    List.of());
        }

        List<Long> studentIds = rawRows.stream().map(ResultRow::studentId).distinct().toList();
        List<Long> enrollmentIds = rawRows.stream().map(ResultRow::enrollmentId).distinct().toList();
        Set<Long> sectionIds = rawRows.stream().map(ResultRow::sectionId).collect(Collectors.toSet());
        // বকেয়া ফি শুধু Admin দেখেন; শিক্ষকের মার্কশিটে ফি-তথ্য যায় না।
        Map<Long, BigDecimal> duesByStudent = actor.admin() ? loadOutstandingDues(studentIds) : Map.of();

        Map<Long, Student> studentMap = studentRepository.findAllById(studentIds).stream()
                .collect(Collectors.toMap(Student::getId, s -> s));
        Map<Long, Enrollment> enrollmentMap = enrollmentRepository.findAllById(enrollmentIds).stream()
                .collect(Collectors.toMap(Enrollment::getId, e -> e));
        Map<Long, Parents> parentsMap = loadParents(studentIds);

        LocalDate fromDate = examEntity.getSession().getStartDate();
        LocalDate toDate = examEntity.getSession().getEndDate().isBefore(LocalDate.now())
                ? examEntity.getSession().getEndDate()
                : LocalDate.now();
        if (toDate.isBefore(fromDate)) {
            toDate = fromDate;
        }

        Map<Long, Long> workingDaysBySection = new HashMap<>();
        Map<Long, long[]> attendanceByEnrollment = new HashMap<>();
        for (Long secId : sectionIds) {
            long working = attendanceRepository.countMarkedDays(secId, fromDate, toDate);
            workingDaysBySection.put(secId, working);
            for (AttendanceCountRow countRow : attendanceRepository.countByEnrollmentAndStatus(secId, fromDate, toDate)) {
                long[] counts = attendanceByEnrollment.computeIfAbsent(countRow.enrollmentId(), k -> new long[2]);
                if (countRow.status() == AttendanceStatus.PRESENT || countRow.status() == AttendanceStatus.LATE) {
                    counts[0] += countRow.count();
                } else if (countRow.status() == AttendanceStatus.ABSENT) {
                    counts[1] += countRow.count();
                }
            }
        }

        List<MarksheetStudentRow> enriched = rawRows.stream().map(row -> {
            Student st = studentMap.get(row.studentId());
            Enrollment en = enrollmentMap.get(row.enrollmentId());
            Section sec = en != null ? en.getSection() : null;
            Parents parents = parentsMap.getOrDefault(row.studentId(), new Parents(null, null));

            String medium = sec != null && sec.getMedium() != null ? sec.getMedium() : institution.getDefaultMedium();
            String shift = sec != null && sec.getShift() != null ? sec.getShift() : institution.getDefaultShift();
            String group = en != null && en.getGroupName() != null
                    ? en.getGroupName()
                    : (sec != null ? sec.getGroupName() : null);

            int failedSubjects = (int) row.subjects().stream().filter(s -> !s.passed()).count();
            long workingDays = workingDaysBySection.getOrDefault(row.sectionId(), 0L);
            long[] att = attendanceByEnrollment.getOrDefault(row.enrollmentId(), new long[2]);

            return new MarksheetStudentRow(
                    row.resultId(),
                    row.enrollmentId(),
                    row.studentId(),
                    row.studentCode(),
                    row.studentName(),
                    st != null && st.getPhotoPath() != null && !st.getPhotoPath().isBlank(),
                    parents.father(),
                    parents.mother(),
                    st != null ? st.getDateOfBirth() : null,
                    st != null && st.getGender() != null ? st.getGender().name() : null,
                    row.sectionId(),
                    row.sectionName(),
                    medium,
                    shift,
                    group,
                    row.rollNumber(),
                    row.totalMarks(),
                    row.totalFullMarks(),
                    row.averageMarks(),
                    row.gpa(),
                    row.grade(),
                    row.passed(),
                    failedSubjects,
                    row.positionInClass(),
                    row.positionInSection(),
                    workingDays,
                    att[0],
                    att[1],
                    row.subjects(),
                    actor.admin()
                            ? duesByStudent.getOrDefault(row.studentId(), BigDecimal.ZERO)
                            : null);
        }).toList();

        return new MarksheetBundleResponse(
                InstitutionResponse.from(institution),
                template,
                examDetail.exam(),
                gradeScaleService.get(),
                highestBySubject,
                enriched);
    }

    @Transactional(readOnly = true)
    public AdmitBundleResponse getAdmitBundle(
            Actor actor, Long examId, Long sectionId, Long institutionId, Long templateId, DocumentType docType) {
        Exam exam = examRepository.findById(examId)
                .orElseThrow(() -> new NotFoundException("পরীক্ষা পাওয়া যায়নি"));
        if (!actor.admin() && sectionId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "সেকশন বাছুন");
        }
        // ARC-03: অনুমতি-যাচাই এক জায়গায়
        access.requireSection(actor, exam.getSession().getId(), sectionId, "এই সেকশনের তথ্য দেখার অনুমতি আপনার নেই");

        DocumentType effectiveType = docType == DocumentType.SEAT_PLAN
                ? DocumentType.SEAT_PLAN
                : DocumentType.ADMIT_CARD;
        Institution institution = resolveInstitutionForSection(institutionId, sectionId);
        DocumentTemplateResponse template = templateService.resolveTemplate(
                institution.getId(), effectiveType, templateId);
        ExamDetail examDetail = examService.get(examId);

        List<Enrollment> enrollments = sectionId != null
                ? enrollmentRepository.findBySessionIdAndSectionIdAndStatus(
                        exam.getSession().getId(), sectionId, EnrollmentStatus.ACTIVE)
                : enrollmentRepository.findInClassAndSession(
                        exam.getSession().getId(), exam.getSchoolClass().getId(), EnrollmentStatus.ACTIVE);

        List<Long> studentIds = enrollments.stream().map(e -> e.getStudent().getId()).distinct().toList();
        Map<Long, Parents> parentsMap = studentIds.isEmpty() ? Map.of() : loadParents(studentIds);
        Map<Long, BigDecimal> duesByStudent = loadOutstandingDues(studentIds);
        Map<Long, ExamSeatPlan> seatPlanByEnrollment = new HashMap<>();
        for (ExamSeatPlan sp : examSeatPlanRepository.findAllByExamId(examId)) {
            seatPlanByEnrollment.put(sp.getEnrollment().getId(), sp);
        }

        List<AdmitStudentRow> students = enrollments.stream()
                .sorted(Comparator.comparing((Enrollment e) -> e.getSection().getName())
                        .thenComparingInt(Enrollment::getRollNumber))
                .map(e -> {
                    Student st = e.getStudent();
                    Section sec = e.getSection();
                    Parents parents = parentsMap.getOrDefault(st.getId(), new Parents(null, null));
                    String medium = sec.getMedium() != null ? sec.getMedium() : institution.getDefaultMedium();
                    String shift = sec.getShift() != null ? sec.getShift() : institution.getDefaultShift();
                    String group = e.getGroupName() != null ? e.getGroupName() : sec.getGroupName();
                    ExamSeatPlan sp = seatPlanByEnrollment.get(e.getId());
                    return new AdmitStudentRow(
                            e.getId(),
                            st.getId(),
                            st.getStudentCode(),
                            st.getFullName(),
                            st.getPhotoPath() != null && !st.getPhotoPath().isBlank(),
                            parents.father(),
                            parents.mother(),
                            st.getGender() != null ? st.getGender().name() : null,
                            exam.getSchoolClass().getName(),
                            sec.getId(),
                            sec.getName(),
                            medium,
                            shift,
                            group,
                            e.getRollNumber(),
                            duesByStudent.getOrDefault(st.getId(), BigDecimal.ZERO),
                            sp != null ? sp.getRoomName() : null,
                            sp != null ? sp.getBenchNumber() : null,
                            sp != null ? sp.getSeatPosition() : null);
                })
                .toList();

        return new AdmitBundleResponse(
                InstitutionResponse.from(institution),
                template,
                examDetail.exam(),
                examDetail.subjects(),
                students);
    }

    // ---------- Phase 2: Combined / Grand Final Marksheet ----------
    @Transactional(readOnly = true)
    public CombinedMarksheetBundleResponse getCombinedMarksheetBundle(
            Actor actor, Long sessionId, Long classId, Long sectionId,
            List<Long> examIds, Long institutionId, Long templateId) {
        if (!actor.admin() && sectionId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "সেকশন বাছুন");
        }
        access.requireSectionInClass(actor, sessionId, sectionId, classId,
                "এই সেকশনের তথ্য দেখার অনুমতি আপনার নেই");

        AcademicSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException("সেশন পাওয়া যায়নি"));
        SchoolClass schoolClass = classRepository.findById(classId)
                .orElseThrow(() -> new NotFoundException("ক্লাস পাওয়া যায়নি"));

        Institution institution = resolveInstitutionForSection(institutionId, sectionId);
        DocumentTemplateResponse template = templateService.resolveTemplate(
                institution.getId(), DocumentType.COMBINED_MARKSHEET, templateId);
        List<GradeBandResponse> gradeScaleDtos = gradeScaleService.get();
        List<GradeBand> bands = gradeScaleService.currentBands();

        List<Exam> allPublished = examRepository.search(sessionId, classId).stream()
                .filter(e -> e.getStatus() == ExamStatus.PUBLISHED)
                .sorted(Comparator.comparing(Exam::getId))
                .toList();

        List<Exam> selectedExams;
        if (examIds != null && !examIds.isEmpty()) {
            Map<Long, Exam> byId = allPublished.stream().collect(Collectors.toMap(Exam::getId, e -> e));
            selectedExams = examIds.stream().map(byId::get).filter(java.util.Objects::nonNull).toList();
        } else {
            selectedExams = allPublished;
        }

        if (selectedExams.isEmpty()) {
            return new CombinedMarksheetBundleResponse(
                    InstitutionResponse.from(institution), template, session.getName(), schoolClass.getName(),
                    gradeScaleDtos, List.of(), List.of());
        }

        List<Enrollment> classRoster = enrollmentRepository.findInClassAndSession(
                sessionId, classId, EnrollmentStatus.ACTIVE);
        if (classRoster.isEmpty()) {
            return new CombinedMarksheetBundleResponse(
                    InstitutionResponse.from(institution), template, session.getName(), schoolClass.getName(),
                    gradeScaleDtos, selectedExams.stream().map(ExamResponse::from).toList(), List.of());
        }

        // প্রতিটি পরীক্ষার বিষয় ও প্রকাশিত ফল লোড
        Map<Long, List<ExamSubject>> subjectsByExam = new HashMap<>();
        Map<Long, Map<Long, ExamResult>> resultsByExamAndEnroll = new HashMap<>();
        Map<Long, Map<Long, List<ResultSubject>>> subResultsByExamAndEnroll = new HashMap<>();

        record SubjectMeta(Long subjectId, String name, String code, boolean optional, BigDecimal fullMarks, BigDecimal passMarks) {}
        Map<Long, SubjectMeta> unifiedSubjects = new LinkedHashMap<>();

        for (Exam ex : selectedExams) {
            List<ExamSubject> exSubs = examSubjectRepository.findAllWithSubject(ex.getId());
            subjectsByExam.put(ex.getId(), exSubs);
            for (ExamSubject es : exSubs) {
                unifiedSubjects.putIfAbsent(es.getSubject().getId(), new SubjectMeta(
                        es.getSubject().getId(), es.getSubject().getName(), es.getSubject().getCode(),
                        es.isOptional(), es.getFullMarks(), es.getPassMarks()));
            }
            Map<Long, ExamResult> resMap = new HashMap<>();
            for (ExamResult r : examResultRepository.findAllForExam(ex.getId())) {
                resMap.put(r.getEnrollment().getId(), r);
            }
            resultsByExamAndEnroll.put(ex.getId(), resMap);

            Map<Long, List<ResultSubject>> rsMap = new HashMap<>();
            for (ResultSubject rs : resultSubjectRepository.findAllForExam(ex.getId())) {
                rsMap.computeIfAbsent(rs.getResult().getEnrollment().getId(), k -> new ArrayList<>()).add(rs);
            }
            subResultsByExamAndEnroll.put(ex.getId(), rsMap);
        }

        List<SubjectMeta> orderedSubjects = unifiedSubjects.values().stream()
                .sorted(Comparator.comparing(SubjectMeta::name))
                .toList();

        // প্রতি শিক্ষার্থীর Grand Final হিসাব
        record ComputedStudent(
                Enrollment enrollment,
                List<CombinedSubjectRow> subjectRows,
                List<CombinedExamSummaryRow> examSummaries,
                ResultCalculator.Result grandResult) {}

        List<ComputedStudent> computedStudents = new ArrayList<>();
        for (Enrollment en : classRoster) {
            List<CombinedSubjectRow> sRows = new ArrayList<>();
            List<SubjectInput> grandInputs = new ArrayList<>();

            for (SubjectMeta meta : orderedSubjects) {
                List<CombinedSubjectExamPart> perExam = new ArrayList<>();
                BigDecimal sumMcq = BigDecimal.ZERO;
                BigDecimal sumCq = BigDecimal.ZERO;
                BigDecimal sumCa = BigDecimal.ZERO;
                BigDecimal sumPrc = BigDecimal.ZERO;
                BigDecimal sumTotal = BigDecimal.ZERO;
                int presentExamCountForSub = 0;

                for (Exam ex : selectedExams) {
                    boolean offeredInExam = subjectsByExam.getOrDefault(ex.getId(), List.of()).stream()
                            .anyMatch(es -> es.getSubject().getId().equals(meta.subjectId()));
                    ResultSubject foundRs = subResultsByExamAndEnroll
                            .getOrDefault(ex.getId(), Map.of())
                            .getOrDefault(en.getId(), List.of())
                            .stream()
                            .filter(rs -> rs.getExamSubject().getSubject().getId().equals(meta.subjectId()))
                            .findFirst()
                            .orElse(null);

                    if (offeredInExam) {
                        presentExamCountForSub++;
                    }
                    if (foundRs != null) {
                        BigDecimal val = foundRs.isAbsent() || foundRs.getMarksObtained() == null
                                ? BigDecimal.ZERO : foundRs.getMarksObtained();
                        BigDecimal mcq = valOrZero(foundRs.getMcqMarks());
                        BigDecimal cq = valOrZero(foundRs.getCqMarks());
                        BigDecimal ca = valOrZero(foundRs.getCaMarks());
                        BigDecimal prc = valOrZero(foundRs.getPracticalMarks());
                        sumMcq = sumMcq.add(mcq);
                        sumCq = sumCq.add(cq);
                        sumCa = sumCa.add(ca);
                        sumPrc = sumPrc.add(prc);
                        sumTotal = sumTotal.add(val);
                        perExam.add(new CombinedSubjectExamPart(
                                ex.getId(), mcq, cq, ca, prc, val, foundRs.isAbsent(), true));
                    } else {
                        perExam.add(new CombinedSubjectExamPart(
                                ex.getId(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                                BigDecimal.ZERO, false, false));
                    }
                }

                boolean anyCounted = perExam.stream().anyMatch(CombinedSubjectExamPart::counted);
                if (!anyCounted) {
                    continue;
                }
                int divisor = Math.max(1, presentExamCountForSub);
                BigDecimal avgMarks = sumTotal.divide(BigDecimal.valueOf(divisor), 2, RoundingMode.HALF_UP);

                grandInputs.add(new SubjectInput(
                        meta.subjectId(), meta.fullMarks(), meta.passMarks(), meta.optional(),
                        true, false, avgMarks));

                sRows.add(new CombinedSubjectRow(
                        meta.subjectId(), meta.name(), meta.code(), meta.optional(), meta.fullMarks(),
                        perExam, sumMcq, sumCq, sumCa, sumPrc, avgMarks, "", BigDecimal.ZERO, true));
            }

            if (grandInputs.stream().noneMatch(i -> !i.optional())) {
                continue;
            }
            ResultCalculator.Result grandCalc = ResultCalculator.calculate(
                    grandInputs, bands, resultProperties.getOptionalBaseGpa(), resultProperties.getMaxGpa());

            Map<Long, SubjectResult> bySubId = grandCalc.subjects().stream()
                    .collect(Collectors.toMap(SubjectResult::examSubjectId, sr -> sr));
            List<CombinedSubjectRow> finalSRows = sRows.stream().map(r -> {
                SubjectResult sr = bySubId.get(r.subjectId());
                if (sr == null) return r;
                return new CombinedSubjectRow(
                        r.subjectId(), r.subjectName(), r.subjectCode(), r.optional(), r.fullMarks(),
                        r.perExam(), r.combinedMcq(), r.combinedCq(), r.combinedCa(), r.combinedPrc(),
                        r.combinedTotalMarks(), sr.grade(), sr.gradePoint(), sr.passed());
            }).toList();

            List<CombinedExamSummaryRow> examSummaries = new ArrayList<>();
            for (Exam ex : selectedExams) {
                ExamResult er = resultsByExamAndEnroll.getOrDefault(ex.getId(), Map.of()).get(en.getId());
                List<ResultSubject> rsList = subResultsByExamAndEnroll.getOrDefault(ex.getId(), Map.of())
                        .getOrDefault(en.getId(), List.of());
                int failed = (int) rsList.stream().filter(s -> !s.isPassed()).count();
                if (er != null) {
                    examSummaries.add(new CombinedExamSummaryRow(
                            ex.getId(), ex.getName(), er.getTotalMarks(), er.getGrade(), er.getGpa(),
                            er.isPassed(), er.getPositionInClass(), failed));
                } else {
                    examSummaries.add(new CombinedExamSummaryRow(
                            ex.getId(), ex.getName(), BigDecimal.ZERO, "—", BigDecimal.ZERO,
                            false, null, 0));
                }
            }

            computedStudents.add(new ComputedStudent(en, finalSRows, examSummaries, grandCalc));
        }

        // Grand Final র‍্যাংকিং (শ্রেণি ও শাখা)
        Map<Long, Integer> grandInClass = MeritRanker.rank(computedStudents.stream()
                .map(c -> new MeritRanker.Entry(c.enrollment().getId(), c.grandResult().passed(),
                        c.grandResult().gpa(), c.grandResult().totalMarks()))
                .toList());
        Map<Long, Integer> grandInSection = new HashMap<>();
        Map<Long, List<ComputedStudent>> bySection = computedStudents.stream()
                .collect(Collectors.groupingBy(c -> c.enrollment().getSection().getId()));
        for (List<ComputedStudent> group : bySection.values()) {
            grandInSection.putAll(MeritRanker.rank(group.stream()
                    .map(c -> new MeritRanker.Entry(c.enrollment().getId(), c.grandResult().passed(),
                            c.grandResult().gpa(), c.grandResult().totalMarks()))
                    .toList()));
        }

        List<ComputedStudent> filtered = computedStudents.stream()
                .filter(c -> sectionId == null || c.enrollment().getSection().getId().equals(sectionId))
                .sorted(Comparator.comparing((ComputedStudent c) -> c.enrollment().getSection().getName())
                        .thenComparingInt(c -> c.enrollment().getRollNumber()))
                .toList();

        List<Long> studentIds = filtered.stream().map(c -> c.enrollment().getStudent().getId()).distinct().toList();
        Map<Long, Parents> parentsMap = studentIds.isEmpty() ? Map.of() : loadParents(studentIds);

        LocalDate fromDate = session.getStartDate();
        LocalDate toDate = session.getEndDate().isBefore(LocalDate.now()) ? session.getEndDate() : LocalDate.now();
        if (toDate.isBefore(fromDate)) toDate = fromDate;

        Set<Long> sectionIds = filtered.stream().map(c -> c.enrollment().getSection().getId()).collect(Collectors.toSet());
        Map<Long, Long> workingDaysBySection = new HashMap<>();
        Map<Long, long[]> attendanceByEnrollment = new HashMap<>();
        for (Long secId : sectionIds) {
            workingDaysBySection.put(secId, attendanceRepository.countMarkedDays(secId, fromDate, toDate));
            for (AttendanceCountRow cr : attendanceRepository.countByEnrollmentAndStatus(secId, fromDate, toDate)) {
                long[] counts = attendanceByEnrollment.computeIfAbsent(cr.enrollmentId(), k -> new long[2]);
                if (cr.status() == AttendanceStatus.PRESENT || cr.status() == AttendanceStatus.LATE) {
                    counts[0] += cr.count();
                } else if (cr.status() == AttendanceStatus.ABSENT) {
                    counts[1] += cr.count();
                }
            }
        }

        List<CombinedStudentRow> rows = filtered.stream().map(c -> {
            Enrollment en = c.enrollment();
            Student st = en.getStudent();
            Section sec = en.getSection();
            Parents p = parentsMap.getOrDefault(st.getId(), new Parents(null, null));
            String medium = sec.getMedium() != null ? sec.getMedium() : institution.getDefaultMedium();
            String shift = sec.getShift() != null ? sec.getShift() : institution.getDefaultShift();
            String group = en.getGroupName() != null ? en.getGroupName() : sec.getGroupName();
            int failed = (int) c.subjectRows().stream().filter(s -> !s.passed()).count();
            long[] att = attendanceByEnrollment.getOrDefault(en.getId(), new long[2]);

            return new CombinedStudentRow(
                    en.getId(), st.getId(), st.getStudentCode(), st.getFullName(),
                    st.getPhotoPath() != null && !st.getPhotoPath().isBlank(),
                    p.father(), p.mother(), schoolClass.getName(), sec.getId(), sec.getName(),
                    medium, shift, group, en.getRollNumber(),
                    workingDaysBySection.getOrDefault(sec.getId(), 0L), att[0], att[1],
                    c.subjectRows(), c.examSummaries(),
                    c.grandResult().totalMarks(), c.grandResult().gpa(), c.grandResult().grade(),
                    c.grandResult().passed(),
                    grandInClass.get(en.getId()), grandInSection.get(en.getId()), failed);
        }).toList();

        return new CombinedMarksheetBundleResponse(
                InstitutionResponse.from(institution),
                template,
                session.getName(),
                schoolClass.getName(),
                gradeScaleDtos,
                selectedExams.stream().map(ExamResponse::from).toList(),
                rows);
    }

    // ---------- Phase 2: Result Summary (Boys / Girls Grade Matrix) ----------
    @Transactional(readOnly = true)
    public ResultSummaryResponse getResultSummary(
            Actor actor, Long sessionId, ExamType examType, String examName, Long institutionId, Long templateId) {
        AcademicSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException("সেশন পাওয়া যায়নি"));
        Institution institution = institutionService.resolveOrDefault(institutionId);
        DocumentTemplateResponse template = templateService.resolveTemplate(
                institution.getId(), DocumentType.RESULT_SUMMARY, templateId);

        List<String> gradeCols = gradeScaleService.get().stream()
                .map(GradeBandResponse::grade)
                .toList();
        if (gradeCols.isEmpty()) {
            gradeCols = List.of("A+", "A", "A-", "B", "C", "D", "F");
        }

        List<Exam> matchingExams = examRepository.search(sessionId, null).stream()
                .filter(e -> e.getStatus() == ExamStatus.PUBLISHED)
                .filter(e -> examType == null || e.getExamType() == examType)
                .filter(e -> examName == null || examName.isBlank()
                        || e.getName().toLowerCase().contains(examName.trim().toLowerCase()))
                .toList();
        Map<Long, List<Exam>> examsByClass = matchingExams.stream()
                .collect(Collectors.groupingBy(e -> e.getSchoolClass().getId()));

        Set<Long> allowedClassIds = access.assignedClassIds(actor, sessionId);
        Set<Long> allowedSectionIds = access.assignedSectionIds(actor, sessionId);
        List<SchoolClass> classes = classRepository.findAllByOrderByDisplayOrderAsc().stream()
                .filter(cls -> allowedClassIds == null || allowedClassIds.contains(cls.getId()))
                .toList();
        List<ResultSummaryClassRow> rows = new ArrayList<>();

        int totBoys = 0, totGirls = 0, totAll = 0;
        int presBoys = 0, presGirls = 0, presAll = 0;
        int absBoys = 0, absGirls = 0, absAll = 0;
        Map<String, int[]> totGrades = new LinkedHashMap<>();
        for (String g : gradeCols) {
            totGrades.put(g, new int[3]);
        }

        for (SchoolClass cls : classes) {
            List<Enrollment> enrolled = enrollmentRepository.findInClassAndSession(
                    sessionId, cls.getId(), EnrollmentStatus.ACTIVE).stream()
                    .filter(en -> allowedSectionIds == null
                            || allowedSectionIds.contains(en.getSection().getId()))
                    .toList();
            List<Exam> clsExams = examsByClass.getOrDefault(cls.getId(), List.of());
            if (enrolled.isEmpty() && clsExams.isEmpty()) {
                continue;
            }

            int eBoys = 0, eGirls = 0;
            for (Enrollment en : enrolled) {
                if (en.getStudent().getGender() == Gender.FEMALE) eGirls++;
                else eBoys++;
            }

            // সর্বশেষ বা প্রথম ম্যাচিং পরীক্ষা থেকে ওই ক্লাসের রেজাল্ট নেওয়া
            Map<Long, ExamResult> resultByEnroll = new HashMap<>();
            Map<Long, List<ResultSubject>> subByResult = new HashMap<>();
            if (!clsExams.isEmpty()) {
                Exam chosen = clsExams.get(0);
                for (ExamResult r : examResultRepository.findAllForExam(chosen.getId())) {
                    resultByEnroll.put(r.getEnrollment().getId(), r);
                }
                for (ResultSubject rs : resultSubjectRepository.findAllForExam(chosen.getId())) {
                    subByResult.computeIfAbsent(rs.getResult().getId(), k -> new ArrayList<>()).add(rs);
                }
            }

            int pBoys = 0, pGirls = 0;
            Map<String, int[]> gradeMap = new LinkedHashMap<>();
            for (String g : gradeCols) {
                gradeMap.put(g, new int[3]);
            }

            for (ExamResult er : resultByEnroll.values()) {
                if (allowedSectionIds != null
                        && !allowedSectionIds.contains(er.getEnrollment().getSection().getId())) {
                    continue;
                }
                boolean isGirl = er.getEnrollment().getStudent().getGender() == Gender.FEMALE;
                List<ResultSubject> subs = subByResult.getOrDefault(er.getId(), List.of());
                boolean allAbsent = !subs.isEmpty() && subs.stream().allMatch(ResultSubject::isAbsent);
                if (!allAbsent) {
                    if (isGirl) pGirls++;
                    else pBoys++;

                    int[] bucket = gradeMap.computeIfAbsent(er.getGrade(), k -> new int[3]);
                    if (isGirl) bucket[1]++;
                    else bucket[0]++;
                    bucket[2]++;
                }
            }

            int eTotal = enrolled.size();
            int pTotal = pBoys + pGirls;
            int aBoys = Math.max(0, eBoys - pBoys);
            int aGirls = Math.max(0, eGirls - pGirls);
            int aTotal = Math.max(0, eTotal - pTotal);

            Map<String, GenderCount> dtoGrades = new LinkedHashMap<>();
            for (String g : gradeCols) {
                int[] b = gradeMap.get(g);
                dtoGrades.put(g, new GenderCount(b[0], b[1], b[2]));
                int[] tg = totGrades.get(g);
                tg[0] += b[0];
                tg[1] += b[1];
                tg[2] += b[2];
            }

            totBoys += eBoys; totGirls += eGirls; totAll += eTotal;
            presBoys += pBoys; presGirls += pGirls; presAll += pTotal;
            absBoys += aBoys; absGirls += aGirls; absAll += aTotal;

            rows.add(new ResultSummaryClassRow(
                    cls.getId(), cls.getName(),
                    new GenderCount(eBoys, eGirls, eTotal),
                    new GenderCount(pBoys, pGirls, pTotal),
                    new GenderCount(aBoys, aGirls, aTotal),
                    dtoGrades));
        }

        Map<String, GenderCount> totalGradesDto = new LinkedHashMap<>();
        for (String g : gradeCols) {
            int[] tg = totGrades.get(g);
            totalGradesDto.put(g, new GenderCount(tg[0], tg[1], tg[2]));
        }

        ResultSummaryClassRow totals = new ResultSummaryClassRow(
                null, "সর্বমোট",
                new GenderCount(totBoys, totGirls, totAll),
                new GenderCount(presBoys, presGirls, presAll),
                new GenderCount(absBoys, absGirls, absAll),
                totalGradesDto);

        String examLabel = examName != null && !examName.isBlank()
                ? examName.trim()
                : (examType != null ? examType.name() : "সকল প্রকাশিত পরীক্ষা");

        return new ResultSummaryResponse(
                InstitutionResponse.from(institution),
                template,
                session.getName(),
                examLabel,
                gradeCols,
                rows,
                totals);
    }

    private static BigDecimal valOrZero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    // ---------- Phase 3: 12-Month Due List Matrix (Jan-Dec) ----------
    @Transactional(readOnly = true)
    public DueListResponse getDueList(
            Long sessionId, Long classId, Long sectionId, String yearFilter,
            boolean onlyWithDue, Long institutionId, Long templateId) {
        AcademicSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException("সেশন পাওয়া যায়নি"));
        SchoolClass schoolClass = classRepository.findById(classId)
                .orElseThrow(() -> new NotFoundException("ক্লাস পাওয়া যায়নি"));
        Section section = sectionId != null ? sectionRepository.findById(sectionId).orElse(null) : null;

        Institution institution = resolveInstitutionForSection(institutionId, sectionId);
        DocumentTemplateResponse template = templateService.resolveTemplate(
                institution.getId(), DocumentType.DUE_LIST, templateId);

        List<Enrollment> roster = sectionId != null
                ? enrollmentRepository.findBySessionIdAndSectionIdAndStatus(sessionId, sectionId, EnrollmentStatus.ACTIVE)
                : enrollmentRepository.findInClassAndSession(sessionId, classId, EnrollmentStatus.ACTIVE);

        roster = roster.stream()
                .sorted(Comparator.comparing((Enrollment e) -> e.getSection().getName())
                        .thenComparingInt(Enrollment::getRollNumber))
                .toList();

        List<Invoice> invoices = invoiceRepository.searchInvoices(sessionId, classId, sectionId, null, null, null);
        Map<Long, List<Invoice>> invoicesByStudent = new HashMap<>();
        for (Invoice inv : invoices) {
            if (inv.getStatus() == InvoiceStatus.CANCELLED) continue;
            if (inv.getDueAmount() == null || inv.getDueAmount().signum() <= 0) continue;
            invoicesByStudent.computeIfAbsent(inv.getStudent().getId(), k -> new ArrayList<>()).add(inv);
        }

        List<Long> studentIds = roster.stream().map(e -> e.getStudent().getId()).distinct().toList();
        Map<Long, String> primaryPhoneByStudent = new HashMap<>();
        if (!studentIds.isEmpty()) {
            for (StudentGuardian sg : studentGuardianRepository.findAllWithGuardianByStudentIds(studentIds)) {
                primaryPhoneByStudent.putIfAbsent(sg.getStudent().getId(), sg.getGuardian().getPhone());
            }
        }

        String trimmedYear = yearFilter != null && !yearFilter.isBlank() ? yearFilter.trim() : null;
        BigDecimal[] colTotals = new BigDecimal[12];
        for (int i = 0; i < 12; i++) colTotals[i] = BigDecimal.ZERO;
        BigDecimal grandTotal = BigDecimal.ZERO;

        List<DueListStudentRow> rows = new ArrayList<>();
        for (Enrollment en : roster) {
            Student st = en.getStudent();
            BigDecimal[] months = new BigDecimal[12];
            for (int i = 0; i < 12; i++) months[i] = BigDecimal.ZERO;
            BigDecimal otherDue = BigDecimal.ZERO;

            for (Invoice inv : invoicesByStudent.getOrDefault(st.getId(), List.of())) {
                String bm = inv.getBillingMonth() == null ? "" : inv.getBillingMonth().trim();
                Matcher m = BILLING_MONTH_PATTERN.matcher(bm);
                if (m.matches() && (trimmedYear == null || m.group(1).equals(trimmedYear))) {
                    int monthIdx = Integer.parseInt(m.group(2)) - 1;
                    if (monthIdx >= 0 && monthIdx < 12) {
                        months[monthIdx] = months[monthIdx].add(inv.getDueAmount());
                        continue;
                    }
                }
                if (trimmedYear == null || bm.startsWith(trimmedYear)) {
                    otherDue = otherDue.add(inv.getDueAmount());
                }
            }

            BigDecimal studentTotal = otherDue;
            for (int i = 0; i < 12; i++) {
                studentTotal = studentTotal.add(months[i]);
            }
            if (onlyWithDue && studentTotal.signum() <= 0) {
                continue;
            }

            for (int i = 0; i < 12; i++) {
                colTotals[i] = colTotals[i].add(months[i]);
            }
            grandTotal = grandTotal.add(studentTotal);

            String phone = st.getPhone() != null && !st.getPhone().isBlank()
                    ? st.getPhone()
                    : primaryPhoneByStudent.getOrDefault(st.getId(), "—");

            rows.add(new DueListStudentRow(
                    st.getId(),
                    st.getStudentCode(),
                    st.getFullName(),
                    st.getPhotoPath() != null && !st.getPhotoPath().isBlank(),
                    phone,
                    en.getSection().getName(),
                    en.getRollNumber(),
                    List.of(months),
                    otherDue,
                    studentTotal));
        }

        String medium = section != null && section.getMedium() != null
                ? section.getMedium() : institution.getDefaultMedium();
        String shift = section != null && section.getShift() != null
                ? section.getShift() : institution.getDefaultShift();

        return new DueListResponse(
                InstitutionResponse.from(institution),
                template,
                session.getName(),
                schoolClass.getName(),
                section != null ? section.getName() : "সব শাখা",
                medium,
                shift,
                trimmedYear != null ? trimmedYear : session.getName(),
                rows,
                List.of(colTotals),
                grandTotal);
    }

    // ---------- Phase 3: Official Printable Fee Receipt ----------
    @Transactional(readOnly = true)
    public FeeReceiptBundleResponse getFeeReceiptBundle(Long invoiceId, Long institutionId, Long templateId) {
        Invoice inv = invoiceRepository.findByIdWithDetails(invoiceId)
                .orElseThrow(() -> new NotFoundException("ইনভয়েস পাওয়া যায়নি"));
        Long secId = inv.getSection() != null ? inv.getSection().getId() : null;
        Institution institution = resolveInstitutionForSection(institutionId, secId);
        DocumentTemplateResponse template = templateService.resolveTemplate(
                institution.getId(), DocumentType.FEE_RECEIPT, templateId);

        List<FeePayment> payments = feePaymentRepository.findByInvoiceId(invoiceId);
        List<PaymentReceiptResponse> paymentDtos = payments.stream()
                .map(p -> PaymentReceiptResponse.from(p, actorNameResolver::resolve))
                .toList();
        List<InvoiceItemResponse> itemDtos = inv.getItems() == null ? List.of()
                : inv.getItems().stream().map(InvoiceItemResponse::from).toList();

        InvoiceResponse invDto = new InvoiceResponse(
                inv.getId(),
                inv.getInvoiceNumber(),
                inv.getStudent().getId(),
                inv.getStudent().getStudentCode(),
                inv.getStudent().getFullName(),
                inv.getSession().getId(),
                inv.getSession().getName(),
                inv.getSchoolClass().getId(),
                inv.getSchoolClass().getName(),
                secId,
                inv.getSection() != null ? inv.getSection().getName() : null,
                inv.getTitle(),
                inv.getBillingMonth(),
                inv.getIssueDate(),
                inv.getDueDate(),
                inv.getSubtotalAmount(),
                inv.getWaiverAmount(),
                inv.getFineAmount(),
                inv.getNetAmount(),
                inv.getPaidAmount(),
                inv.getDueAmount(),
                inv.getStatus(),
                inv.getStatus().getBanglaLabel(),
                inv.getNotes(),
                itemDtos,
                paymentDtos);

        Student st = inv.getStudent();
        Section sec = inv.getSection();
        List<Enrollment> enrollments = enrollmentRepository.findForStudents(
                List.of(st.getId()), inv.getSession().getId(), EnrollmentStatus.ACTIVE);
        Enrollment en = enrollments.isEmpty() ? null : enrollments.get(0);

        String medium = sec != null && sec.getMedium() != null ? sec.getMedium() : institution.getDefaultMedium();
        String shift = sec != null && sec.getShift() != null ? sec.getShift() : institution.getDefaultShift();
        String group = en != null && en.getGroupName() != null ? en.getGroupName() : (sec != null ? sec.getGroupName() : null);

        return new FeeReceiptBundleResponse(
                InstitutionResponse.from(institution),
                template,
                invDto,
                st.getPhotoPath() != null && !st.getPhotoPath().isBlank(),
                medium,
                shift,
                group,
                en != null ? en.getRollNumber() : null);
    }

    // ---------- Phase 3: Teacher Attendance Monthly Report Details ----------
    @Transactional(readOnly = true)
    public TeacherMonthlyReportResponse getTeacherMonthlyReport(
            int year, int month, Long institutionId, Long templateId) {
        Institution institution = institutionService.resolveOrDefault(institutionId);
        DocumentTemplateResponse template = templateService.resolveTemplate(
                institution.getId(), DocumentType.TEACHER_ATTENDANCE_REPORT, templateId);

        LocalDate start = LocalDate.of(year, month, 1);
        LocalDate end = start.plusMonths(1).minusDays(1);
        int totalDays = end.getDayOfMonth();

        Set<LocalDate> holidayDates = new HashSet<>();
        for (Holiday h : holidayRepository.findByHolidayDateBetweenOrderByHolidayDate(start, end)) {
            holidayDates.add(h.getHolidayDate());
        }

        int workingDays = 0;
        for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
            if (d.getDayOfWeek() != DayOfWeek.FRIDAY && !holidayDates.contains(d)) {
                workingDays++;
            }
        }
        int dayOffDays = Math.max(0, totalDays - workingDays);

        List<TeacherAttendance> allAtt = teacherAttendanceRepository.findByAttendanceDateBetween(start, end);
        Map<Long, List<TeacherAttendance>> byTeacher = allAtt.stream()
                .collect(Collectors.groupingBy(a -> a.getTeacher().getId()));

        List<Teacher> teachers = teacherRepository.findAllWithUser().stream()
                .filter(Teacher::isActive)
                .sorted(Comparator.comparing(Teacher::getEmployeeId, Comparator.nullsLast(String::compareTo)))
                .toList();

        List<TeacherMonthlyReportRow> rows = new ArrayList<>();
        for (Teacher t : teachers) {
            int present = 0, absent = 0, leave = 0, late = 0, earlyOut = 0, halfDay = 0;
            for (TeacherAttendance ta : byTeacher.getOrDefault(t.getId(), List.of())) {
                switch (ta.getStatus()) {
                    case PRESENT -> present++;
                    case LATE -> {
                        present++;
                        late++;
                    }
                    case ABSENT -> absent++;
                    case LEAVE -> leave++;
                    case HALF_DAY -> halfDay++;
                }
                if (ta.getStatus() == TeacherAttendanceStatus.HALF_DAY
                        || (ta.getOutTime() != null && ta.getOutTime().isBefore(EARLY_OUT_CUTOFF))) {
                    earlyOut++;
                }
            }

            BigDecimal pct;
            if (workingDays == 0) {
                pct = new BigDecimal("100.00");
            } else {
                BigDecimal attended = BigDecimal.valueOf(present)
                        .add(BigDecimal.valueOf(halfDay).multiply(new BigDecimal("0.5")));
                pct = attended.multiply(new BigDecimal("100"))
                        .divide(BigDecimal.valueOf(workingDays), 2, RoundingMode.HALF_UP);
            }

            BigDecimal payable = BigDecimal.valueOf(present + leave)
                    .add(BigDecimal.valueOf(halfDay).multiply(new BigDecimal("0.5")))
                    .add((present + leave + halfDay) > 0 ? BigDecimal.valueOf(dayOffDays) : BigDecimal.ZERO);

            rows.add(new TeacherMonthlyReportRow(
                    t.getId(),
                    t.getEmployeeId(),
                    t.getFullName(),
                    t.getDesignation(),
                    workingDays,
                    dayOffDays,
                    present,
                    absent,
                    leave,
                    late,
                    earlyOut,
                    halfDay,
                    payable,
                    pct));
        }

        return new TeacherMonthlyReportResponse(
                InstitutionResponse.from(institution),
                template,
                year,
                month,
                totalDays,
                workingDays,
                dayOffDays,
                rows);
    }

    @Transactional(readOnly = true)
    public IdCardBundleResponse getIdCardBundle(
            Actor actor,
            boolean isStaff,
            Long sessionId,
            Long classId,
            Long sectionId,
            Long studentId,
            Long institutionId,
            Long templateId) {
        if (studentId != null && (sessionId == null || classId == null)) {
            Enrollment activeEnrollment = enrollmentRepository.findByStudentAndStatus(studentId, EnrollmentStatus.ACTIVE)
                    .stream()
                    .findFirst()
                    .orElseThrow(() -> new NotFoundException("এই শিক্ষার্থীর কোনো সক্রিয় ভর্তি (Enrollment) নেই"));
            sessionId = activeEnrollment.getSession().getId();
            classId = activeEnrollment.getSchoolClass().getId();
            sectionId = activeEnrollment.getSection().getId();
        }
        if (sessionId == null || classId == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "সেশন ও শ্রেণি বাছুন");
        }
        if (!isStaff) {
            if (!actor.admin() && sectionId == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "সেকশন বাছুন");
            }
            access.requireSectionInClass(actor, sessionId, sectionId, classId,
                    "এই সেকশনের তথ্য দেখার অনুমতি আপনার নেই");
        }

        AcademicSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new NotFoundException("শিক্ষাবর্ষ পাওয়া যায়নি"));
        SchoolClass schoolClass = classRepository.findById(classId)
                .orElseThrow(() -> new NotFoundException("শ্রেণি পাওয়া যায়নি"));
        Section selectedSection = sectionId != null ? sectionRepository.findById(sectionId).orElse(null) : null;

        Institution institution = resolveInstitutionForSection(institutionId, sectionId);
        DocumentTemplateResponse template = templateService.resolveTemplate(
                institution.getId(), DocumentType.STUDENT_ID_CARD, templateId);

        List<Enrollment> enrollments = sectionId != null
                ? enrollmentRepository.findBySessionIdAndSectionIdAndStatus(
                        sessionId, sectionId, EnrollmentStatus.ACTIVE)
                : enrollmentRepository.findInClassAndSession(
                        sessionId, classId, EnrollmentStatus.ACTIVE);
        if (studentId != null) {
            enrollments = enrollments.stream()
                    .filter(e -> e.getStudent().getId().equals(studentId))
                    .toList();
        }

        List<Long> studentIds = enrollments.stream().map(e -> e.getStudent().getId()).distinct().toList();
        Map<Long, Parents> parentsMap = studentIds.isEmpty() ? Map.of() : loadParents(studentIds);

        List<IdCardStudentRow> rows = enrollments.stream()
                .sorted(Comparator.comparing((Enrollment e) -> e.getSection().getName())
                        .thenComparingInt(Enrollment::getRollNumber))
                .map(e -> {
                    Student st = e.getStudent();
                    Section sec = e.getSection();
                    Parents parents = parentsMap.getOrDefault(st.getId(), new Parents(null, null));
                    String medium = sec.getMedium() != null ? sec.getMedium() : institution.getDefaultMedium();
                    String shift = sec.getShift() != null ? sec.getShift() : institution.getDefaultShift();
                    String group = e.getGroupName() != null ? e.getGroupName() : sec.getGroupName();
                    QrData qr = QrCodeSvg.generate(st.getStudentCode());
                    return new IdCardStudentRow(
                            e.getId(),
                            st.getId(),
                            st.getStudentCode(),
                            st.getFullName(),
                            st.getPhotoPath() != null && !st.getPhotoPath().isBlank(),
                            parents.father(),
                            parents.mother(),
                            st.getPhone(),
                            st.getDateOfBirth(),
                            st.getAddress(),
                            schoolClass.getName(),
                            sec.getId(),
                            sec.getName(),
                            medium,
                            shift,
                            group,
                            e.getRollNumber(),
                            qr.size(),
                            qr.pathData());
                })
                .toList();

        return new IdCardBundleResponse(
                InstitutionResponse.from(institution),
                template,
                session.getName(),
                schoolClass.getName(),
                selectedSection != null ? selectedSection.getName() : "সকল সেকশন",
                rows);
    }

    /** শিক্ষক শুধু নিজের বরাদ্দ সেকশনের শিক্ষার্থীর ছবি দেখতে পারেন। */
    public void requireStudentPhotoAccess(Actor actor, Long studentId) {
        access.requireStudentAccess(actor, studentId, "এই শিক্ষার্থীর ছবি দেখার অনুমতি আপনার নেই");
    }

    private Institution resolveInstitutionForSection(Long institutionId, Long sectionId) {
        if (institutionId != null) {
            return institutionService.resolveOrDefault(institutionId);
        }
        if (sectionId != null) {
            Section section = sectionRepository.findById(sectionId).orElse(null);
            if (section != null && section.getInstitution() != null) {
                return section.getInstitution();
            }
        }
        return institutionService.resolveOrDefault(null);
    }

    private Map<Long, BigDecimal> computeHighestMarks(Long examId, Set<Long> allowedSectionIds) {
        Map<Long, BigDecimal> highest = new HashMap<>();
        for (ResultSubject rs : resultSubjectRepository.findAllForExam(examId)) {
            if (allowedSectionIds != null && !allowedSectionIds.contains(
                    rs.getResult().getEnrollment().getSection().getId())) {
                continue;
            }
            if (!rs.isAbsent() && rs.getMarksObtained() != null) {
                Long esId = rs.getExamSubject().getId();
                highest.merge(esId, rs.getMarksObtained(), (a, b) -> a.compareTo(b) >= 0 ? a : b);
            }
        }
        return highest;
    }

    private record Parents(String father, String mother) {
    }

    private Map<Long, Parents> loadParents(List<Long> studentIds) {
        Map<Long, String> fathers = new HashMap<>();
        Map<Long, String> mothers = new HashMap<>();
        for (StudentGuardian sg : studentGuardianRepository.findAllWithGuardianByStudentIds(studentIds)) {
            Long sid = sg.getStudent().getId();
            if (sg.getRelation() == GuardianRelation.FATHER && !fathers.containsKey(sid)) {
                fathers.put(sid, sg.getGuardian().getFullName());
            } else if (sg.getRelation() == GuardianRelation.MOTHER && !mothers.containsKey(sid)) {
                mothers.put(sid, sg.getGuardian().getFullName());
            }
        }
        Map<Long, Parents> result = new HashMap<>();
        for (Long sid : studentIds) {
            result.put(sid, new Parents(fathers.get(sid), mothers.get(sid)));
        }
        return result;
    }

    private Map<Long, BigDecimal> loadOutstandingDues(List<Long> studentIds) {
        if (studentIds == null || studentIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, BigDecimal> map = new HashMap<>();
        for (Object[] row : invoiceRepository.sumUnpaidDuesByStudentIds(studentIds)) {
            Long sid = (Long) row[0];
            BigDecimal due = (BigDecimal) row[1];
            map.put(sid, due != null ? due : BigDecimal.ZERO);
        }
        return map;
    }
}
