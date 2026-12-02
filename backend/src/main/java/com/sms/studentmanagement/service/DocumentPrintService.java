package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.AttendanceCountRow;
import com.sms.studentmanagement.dto.DocumentPrintDtos.AdmitBundleResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.AdmitStudentRow;
import com.sms.studentmanagement.dto.DocumentPrintDtos.MarksheetBundleResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.MarksheetStudentRow;
import com.sms.studentmanagement.dto.ExamDtos.ExamDetail;
import com.sms.studentmanagement.dto.InstitutionDtos.DocumentTemplateResponse;
import com.sms.studentmanagement.dto.InstitutionDtos.InstitutionResponse;
import com.sms.studentmanagement.dto.ResultDtos.ResultRow;
import com.sms.studentmanagement.entity.AttendanceStatus;
import com.sms.studentmanagement.entity.DocumentType;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.GuardianRelation;
import com.sms.studentmanagement.entity.Institution;
import com.sms.studentmanagement.entity.ResultSubject;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.AttendanceRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.ResultSubjectRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.TeacherAssignmentRepository;
import com.sms.studentmanagement.security.Actor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
    private final ResultSubjectRepository resultSubjectRepository;
    private final StudentRepository studentRepository;
    private final StudentGuardianRepository studentGuardianRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final SectionRepository sectionRepository;
    private final AttendanceRepository attendanceRepository;
    private final TeacherAssignmentRepository assignmentRepository;
    private final AttendanceAccess access;

    @Transactional(readOnly = true)
    public MarksheetBundleResponse getMarksheetBundle(
            Actor actor, Long examId, Long sectionId, Long institutionId, Long templateId) {
        List<ResultRow> rawRows = resultService.results(actor, examId, sectionId);
        ExamDetail examDetail = examService.get(examId);
        Exam examEntity = examRepository.findById(examId)
                .orElseThrow(() -> new NotFoundException("পরীক্ষা পাওয়া যায়নি"));

        Institution institution = resolveInstitutionForSection(institutionId, sectionId);
        DocumentTemplateResponse template = templateService.resolveTemplate(
                institution.getId(), DocumentType.MARKSHEET, templateId);

        Map<Long, BigDecimal> highestBySubject = computeHighestMarks(examId);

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
                    row.subjects());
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
        if (!actor.admin()) {
            if (sectionId == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "সেকশন বাছুন");
            }
            Teacher teacher = access.activeTeacher(actor);
            if (!assignmentRepository.existsByTeacherIdAndSessionIdAndSectionId(
                    teacher.getId(), exam.getSession().getId(), sectionId)) {
                throw new ApiException(HttpStatus.FORBIDDEN, "এই সেকশনের তথ্য দেখার অনুমতি আপনার নেই");
            }
        }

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
                            e.getRollNumber());
                })
                .toList();

        return new AdmitBundleResponse(
                InstitutionResponse.from(institution),
                template,
                examDetail.exam(),
                examDetail.subjects(),
                students);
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

    private Map<Long, BigDecimal> computeHighestMarks(Long examId) {
        Map<Long, BigDecimal> highest = new HashMap<>();
        for (ResultSubject rs : resultSubjectRepository.findAllForExam(examId)) {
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
}
