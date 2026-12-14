package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.PromotionDtos.PromotionAction;
import com.sms.studentmanagement.dto.PromotionDtos.PromotionExecuteRequest;
import com.sms.studentmanagement.dto.PromotionDtos.PromotionExecuteResponse;
import com.sms.studentmanagement.dto.PromotionDtos.PromotionPreviewItem;
import com.sms.studentmanagement.dto.PromotionDtos.PromotionPreviewResponse;
import com.sms.studentmanagement.dto.PromotionDtos.StudentPromotionItem;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.ExamResult;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentStatus;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.ExamResultRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.util.DhakaTime;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentPromotionService {

    private final AcademicSessionRepository sessionRepository;
    private final SchoolClassRepository classRepository;
    private final SectionRepository sectionRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final ExamResultRepository examResultRepository;
    private final ExamRepository examRepository;
    private final StudentRepository studentRepository;
    private final AuditService auditService;

    /**
     * প্রমোশন প্রিভিউ তৈরি: রেজাল্ট, মেধা ও পরবর্তী শ্রেণি অনুযায়ী প্রমোশন খসড়া
     */
    @Transactional(readOnly = true)
    public PromotionPreviewResponse preview(
            Long sourceSessionId,
            Long sourceClassId,
            Long sourceSectionId,
            Long targetSessionId,
            Long targetClassId,
            Long finalExamId,
            boolean meritRoll) {

        AcademicSession sourceSession = sessionRepository.findById(sourceSessionId)
                .orElseThrow(() -> new NotFoundException("পূর্ববর্তী সেশন পাওয়া যায়নি"));
        AcademicSession targetSession = sessionRepository.findById(targetSessionId)
                .orElseThrow(() -> new NotFoundException("পরবর্তী সেশন পাওয়া যায়নি"));
        SchoolClass sourceClass = classRepository.findById(sourceClassId)
                .orElseThrow(() -> new NotFoundException("পূর্ববর্তী শ্রেণি পাওয়া যায়নি"));
        validateDifferentSessions(sourceSession, targetSession);
        validateTargetSession(targetSession);
        if (sourceSectionId != null) {
            Section sourceSection = sectionRepository.findById(sourceSectionId)
                    .orElseThrow(() -> new NotFoundException("পূর্ববর্তী সেকশন পাওয়া যায়নি"));
            if (!sourceSection.getSchoolClass().getId().equals(sourceClassId)) {
                throw bad("পূর্ববর্তী সেকশন নির্বাচিত শ্রেণির অন্তর্ভুক্ত নয়");
            }
        }

        // পরবর্তী শ্রেণি নির্ধারণ (যদি ইউজার সরাসরি না দেন, তাহলে ডিসপ্লে অর্ডার অনুযায়ী পরের শ্রেণি)
        List<SchoolClass> allOrderedClasses = classRepository.findAllByOrderByDisplayOrderAsc();
        SchoolClass targetClass = null;
        if (targetClassId != null) {
            targetClass = classRepository.findById(targetClassId)
                    .orElseThrow(() -> new NotFoundException("পরবর্তী শ্রেণি পাওয়া যায়নি"));
        } else {
            int currentIndex = -1;
            for (int i = 0; i < allOrderedClasses.size(); i++) {
                if (allOrderedClasses.get(i).getId().equals(sourceClassId)) {
                    currentIndex = i;
                    break;
                }
            }
            if (currentIndex >= 0 && currentIndex + 1 < allOrderedClasses.size()) {
                targetClass = allOrderedClasses.get(currentIndex + 1);
            }
        }

        // পূর্ববর্তী সেশনের সক্রিয় শিক্ষার্থীদের ভর্তি তথ্য
        List<Enrollment> sourceEnrollments;
        if (sourceSectionId != null) {
            sourceEnrollments = enrollmentRepository.findBySessionIdAndSectionIdAndStatus(
                    sourceSessionId, sourceSectionId, EnrollmentStatus.ACTIVE);
        } else {
            sourceEnrollments = enrollmentRepository.findInClassAndSession(
                    sourceSessionId, sourceClassId, EnrollmentStatus.ACTIVE);
        }

        // পরীক্ষার ফলাফল ম্যাপিং (যদি ফাইনাল পরীক্ষার আইডি দেওয়া থাকে)
        Map<Long, ExamResult> resultsByEnrollmentId = new HashMap<>();
        if (finalExamId != null) {
            Exam exam = examRepository.findWithRefs(finalExamId)
                    .orElseThrow(() -> new NotFoundException("চূড়ান্ত পরীক্ষা পাওয়া যায়নি"));
            if (!exam.getSession().getId().equals(sourceSessionId)
                    || !exam.getSchoolClass().getId().equals(sourceClassId)) {
                throw bad("চূড়ান্ত পরীক্ষা নির্বাচিত পূর্ববর্তী সেশন ও শ্রেণির নয়");
            }
            List<ExamResult> results = examResultRepository.findAllForExam(finalExamId);
            for (int i = 0; i < results.size(); i++) {
                ExamResult r = results.get(i);
                resultsByEnrollmentId.put(r.getEnrollment().getId(), r);
            }
        }

        // পরবর্তী ক্লাসের সেকশন তালিকা
        List<Section> targetSections = targetClass != null
                ? sectionRepository.findBySchoolClassIdOrderByName(targetClass.getId())
                : List.of();
        List<PromotionPreviewItem> items = new ArrayList<>();
        int passedCount = 0;
        int failedCount = 0;

        for (int i = 0; i < sourceEnrollments.size(); i++) {
            Enrollment e = sourceEnrollments.get(i);
            Student s = e.getStudent();
            Long sId = s.getId();

            boolean alreadyEnrolledInTarget = enrollmentRepository.existsByStudentIdAndSessionIdAndStatus(
                    sId, targetSessionId, EnrollmentStatus.ACTIVE);

            ExamResult res = resultsByEnrollmentId.get(e.getId());
            BigDecimal gpa = res != null ? res.getGpa() : null;
            String grade = res != null ? res.getGrade() : null;
            Boolean passed = res != null ? res.isPassed() : null;
            Integer meritPos = res != null ? (res.getPositionInClass() != null ? res.getPositionInClass() : res.getPositionInSection()) : null;

            if (passed != null) {
                if (passed) {
                    passedCount++;
                } else {
                    failedCount++;
                }
            }

            // প্রস্তাবিত অ্যাকশন ও টার্গেট ক্লাস/সেকশন নির্ধারণ
            PromotionAction action;
            Long suggestedClassId = null;
            String suggestedClassName = null;
            Long suggestedSecId = null;
            String suggestedSecName = null;

            if (alreadyEnrolledInTarget) {
                action = PromotionAction.SKIP;
            } else if (targetClass == null) {
                // সর্বোচ্চ ক্লাস উত্তীর্ণ হলে গ্র্যাজুয়েট
                action = PromotionAction.GRADUATE;
            } else if (passed != null && !passed) {
                // ফেল করলে একই ক্লাসে রিটেইন
                action = PromotionAction.RETAIN;
                suggestedClassId = sourceClass.getId();
                suggestedClassName = sourceClass.getName();
                suggestedSecId = e.getSection() != null ? e.getSection().getId() : null;
                suggestedSecName = e.getSection() != null ? e.getSection().getName() : null;
            } else {
                // পাস বা ফলাফল ছাড়া সাধারণ প্রমোশন
                action = PromotionAction.PROMOTE;
                suggestedClassId = targetClass.getId();
                suggestedClassName = targetClass.getName();

                // শাখা ম্যাপিং: বর্তমান শাখার একই নামের শাখা থাকলে সেটি, নয়তো ১ম শাখা
                String curSecName = e.getSection() != null ? e.getSection().getName() : "";
                Section matchedTargetSec = null;
                for (int j = 0; j < targetSections.size(); j++) {
                    Section sec = targetSections.get(j);
                    if (sec.getName().equalsIgnoreCase(curSecName)) {
                        matchedTargetSec = sec;
                        break;
                    }
                }
                if (matchedTargetSec == null && !targetSections.isEmpty()) {
                    matchedTargetSec = targetSections.get(0);
                }
                if (matchedTargetSec != null) {
                    suggestedSecId = matchedTargetSec.getId();
                    suggestedSecName = matchedTargetSec.getName();
                }
            }

            int suggestedRoll = e.getRollNumber();

            items.add(new PromotionPreviewItem(
                    sId,
                    s.getStudentCode(),
                    s.getFullName(),
                    e.getId(),
                    e.getSection() != null ? e.getSection().getId() : null,
                    e.getSection() != null ? e.getSection().getName() : "—",
                    e.getRollNumber(),
                    gpa,
                    grade,
                    passed,
                    meritPos,
                    alreadyEnrolledInTarget,
                    action,
                    suggestedClassId,
                    suggestedClassName,
                    suggestedSecId,
                    suggestedSecName,
                    suggestedRoll
            ));
        }

        // যদি মেধা রোল অপশন চালু থাকে এবং মেধা পজিশন থাকে, তবে রোল পুনরায় সাজানো
        if (meritRoll && !items.isEmpty()) {
            // প্রমোট হওয়া শিক্ষার্থীদের মেধা অবস্থান অনুযায়ী সাজিয়ে রোল ১, ২, ৩... দেওয়া
            List<PromotionPreviewItem> passingList = new ArrayList<>();
            for (int i = 0; i < items.size(); i++) {
                PromotionPreviewItem itm = items.get(i);
                if (itm.suggestedAction() == PromotionAction.PROMOTE && itm.meritPosition() != null) {
                    passingList.add(itm);
                }
            }
            passingList.sort(Comparator.comparingInt(PromotionPreviewItem::meritPosition));

            Map<Long, Integer> newRollMap = new HashMap<>();
            for (int i = 0; i < passingList.size(); i++) {
                newRollMap.put(passingList.get(i).studentId(), i + 1);
            }

            for (int i = 0; i < items.size(); i++) {
                PromotionPreviewItem itm = items.get(i);
                if (newRollMap.containsKey(itm.studentId())) {
                    items.set(i, new PromotionPreviewItem(
                            itm.studentId(),
                            itm.studentCode(),
                            itm.fullName(),
                            itm.currentEnrollmentId(),
                            itm.currentSectionId(),
                            itm.currentSectionName(),
                            itm.currentRollNumber(),
                            itm.gpa(),
                            itm.grade(),
                            itm.passed(),
                            itm.meritPosition(),
                            itm.alreadyEnrolledInTarget(),
                            itm.suggestedAction(),
                            itm.suggestedTargetClassId(),
                            itm.suggestedTargetClassName(),
                            itm.suggestedTargetSectionId(),
                            itm.suggestedTargetSectionName(),
                            newRollMap.get(itm.studentId())
                    ));
                }
            }
        }

        return new PromotionPreviewResponse(
                sourceSession.getId(),
                sourceSession.getName(),
                sourceClass.getId(),
                sourceClass.getName(),
                targetSession.getId(),
                targetSession.getName(),
                targetClass != null ? targetClass.getId() : null,
                targetClass != null ? targetClass.getName() : "সমাপ্ত/গ্র্যাজুয়েট",
                items.size(),
                passedCount,
                failedCount,
                items
        );
    }

    /**
     * প্রমোশন কার্যকরকরণ: শিক্ষার্থী স্থানান্তর, আগের সেশনের স্থিতি আপডেট ও নতুন ক্লাসে ভর্তি তৈরি
     */
    @Transactional
    public PromotionExecuteResponse execute(PromotionExecuteRequest request) {
        if (request == null || request.sourceSessionId() == null || request.targetSessionId() == null
                || request.students() == null || request.students().isEmpty()) {
            throw bad("প্রমোশনের জন্য সেশন ও শিক্ষার্থী নির্বাচন আবশ্যক");
        }

        AcademicSession sourceSession = sessionRepository.findById(request.sourceSessionId())
                .orElseThrow(() -> new NotFoundException("পূর্ববর্তী সেশন পাওয়া যায়নি"));
        AcademicSession targetSession = sessionRepository.findById(request.targetSessionId())
                .orElseThrow(() -> new NotFoundException("পরবর্তী সেশন পাওয়া যায়নি"));
        validateDifferentSessions(sourceSession, targetSession);
        validateTargetSession(targetSession);

        LocalDate today = DhakaTime.today();
        LocalDate startDate = targetSession.getStartDate();

        // Validate every requested action and placement before changing any entities.
        List<StudentPromotionItem> studentList = request.students();
        Set<Long> studentIds = new HashSet<>();
        Set<String> requestedRolls = new HashSet<>();
        Map<Long, Enrollment> sourceEnrollmentsByStudent = new HashMap<>();
        Map<Long, Student> studentsById = new HashMap<>();
        Map<Integer, SchoolClass> classesByItem = new HashMap<>();
        Map<Integer, Section> sectionsByItem = new HashMap<>();
        int generatedRollIndex = 0;
        for (int i = 0; i < studentList.size(); i++) {
            StudentPromotionItem item = studentList.get(i);
            if (item == null || item.studentId() == null || item.action() == null
                    || !studentIds.add(item.studentId())) {
                throw bad("শিক্ষার্থী তালিকায় খালি, অবৈধ বা পুনরাবৃত্ত আইটেম রয়েছে");
            }
            PromotionAction action = item.action();
            if (action == PromotionAction.SKIP) {
                continue;
            }
            if (action != PromotionAction.PROMOTE && action != PromotionAction.RETAIN
                    && action != PromotionAction.GRADUATE) {
                throw bad("অবৈধ প্রমোশন অ্যাকশন");
            }

            List<Enrollment> activeEnrollments = enrollmentRepository.findByStudentAndSessionAndStatus(
                    item.studentId(), sourceSession.getId(), EnrollmentStatus.ACTIVE);
            if (activeEnrollments.size() != 1) {
                throw bad("প্রতিটি শিক্ষার্থীর নির্বাচিত পূর্ববর্তী সেশনে ঠিক একটি সক্রিয় ভর্তি থাকতে হবে");
            }
            sourceEnrollmentsByStudent.put(item.studentId(), activeEnrollments.get(0));
            Student student = studentRepository.findById(item.studentId())
                    .orElseThrow(() -> new NotFoundException("শিক্ষার্থী পাওয়া যায়নি"));
            studentsById.put(item.studentId(), student);

            if (action == PromotionAction.GRADUATE) {
                continue;
            }

            if (item.targetClassId() == null || item.targetSectionId() == null) {
                throw bad("PROMOTE বা RETAIN অ্যাকশনে গন্তব্য শ্রেণি ও সেকশন আবশ্যক");
            }
            SchoolClass targetClass = classRepository.findById(item.targetClassId())
                    .orElseThrow(() -> new NotFoundException("পরবর্তী শ্রেণি পাওয়া যায়নি"));
            Section targetSection = sectionRepository.findById(item.targetSectionId())
                    .orElseThrow(() -> new NotFoundException("পরবর্তী সেকশন পাওয়া যায়নি"));
            if (!targetClass.isActive() || !targetSection.isActive()) {
                throw bad("নিষ্ক্রিয় শ্রেণি বা সেকশনে প্রমোশন করা যাবে না");
            }
            if (targetSection.getSchoolClass() == null
                    || !targetClass.getId().equals(targetSection.getSchoolClass().getId())) {
                throw bad("নির্বাচিত সেকশনটি গন্তব্য শ্রেণির নয়");
            }
            Integer roll = item.newRollNumber();
            if (roll != null && roll <= 0) {
                throw bad("রোল নম্বর ধনাত্মক হতে হবে");
            }
            if (roll == null) {
                roll = enrollmentRepository.maxRoll(targetSession.getId(), targetSection.getId(), EnrollmentStatus.ACTIVE)
                        + 1 + generatedRollIndex;
                generatedRollIndex++;
            }
            String rollKey = targetSection.getId() + ":" + roll;
            if (!requestedRolls.add(rollKey)
                    || enrollmentRepository.existsBySessionIdAndSectionIdAndRollNumberAndStatus(
                            targetSession.getId(), targetSection.getId(), roll, EnrollmentStatus.ACTIVE)) {
                throw new ApiException(HttpStatus.CONFLICT, "টার্গেট সেকশনে রোল নম্বরটি আগে থেকেই ব্যবহৃত বা পুনরাবৃত্ত");
            }
            if (enrollmentRepository.existsByStudentIdAndSessionIdAndStatus(
                    item.studentId(), targetSession.getId(), EnrollmentStatus.ACTIVE)) {
                throw new ApiException(HttpStatus.CONFLICT, "শিক্ষার্থী আগে থেকেই টার্গেট সেশনে সক্রিয়ভাবে ভর্তি আছে");
            }
            classesByItem.put(i, targetClass);
            sectionsByItem.put(i, targetSection);
        }

        int promotedCount = 0;
        int retainedCount = 0;
        int graduatedCount = 0;
        int skippedCount = 0;
        for (int i = 0; i < studentList.size(); i++) {
            StudentPromotionItem item = studentList.get(i);
            PromotionAction action = item.action();
            if (action == PromotionAction.SKIP) {
                skippedCount++;
                continue;
            }
            Enrollment sourceEnrollment = sourceEnrollmentsByStudent.get(item.studentId());
            sourceEnrollment.setStatus(EnrollmentStatus.COMPLETED);
            sourceEnrollment.setEndDate(today.isBefore(sourceEnrollment.getStartDate())
                    ? sourceEnrollment.getStartDate() : today);
            enrollmentRepository.save(sourceEnrollment);

            Student student = studentsById.get(item.studentId());
            if (action == PromotionAction.GRADUATE) {
                student.setStatus(StudentStatus.GRADUATED);
                studentRepository.save(student);
                graduatedCount++;
                continue;
            }

            SchoolClass targetClass = classesByItem.get(i);
            Section targetSection = sectionsByItem.get(i);
            int roll = item.newRollNumber() != null ? item.newRollNumber()
                    : enrollmentRepository.maxRoll(targetSession.getId(), targetSection.getId(), EnrollmentStatus.ACTIVE) + 1;
            Enrollment newEnrollment = new Enrollment();
            newEnrollment.setStudent(student);
            newEnrollment.setSession(targetSession);
            newEnrollment.setSchoolClass(targetClass);
            newEnrollment.setSection(targetSection);
            newEnrollment.setRollNumber(roll);
            newEnrollment.setStartDate(startDate);
            newEnrollment.setStatus(EnrollmentStatus.ACTIVE);
            enrollmentRepository.save(newEnrollment);

            if (action == PromotionAction.PROMOTE) {
                promotedCount++;
            } else {
                retainedCount++;
            }
        }

        int total = promotedCount + retainedCount + graduatedCount + skippedCount;
        auditService.log("SESSION_PROMOTION_EXECUTED", "ACADEMIC", targetSession.getId(),
                String.format("সেশন %s থেকে %s এ প্রমোশন: মোট %d জন (উত্তীর্ণ: %d, রিটেইন: %d, গ্র্যাজুয়েট: %d)",
                        sourceSession.getName(), targetSession.getName(), total, promotedCount, retainedCount, graduatedCount));

        return new PromotionExecuteResponse(
                total,
                promotedCount,
                retainedCount,
                graduatedCount,
                skippedCount,
                String.format("প্রমোশন সফলভাবে সম্পন্ন হয়েছে! উত্তীর্ণ: %d জন, একই ক্লাসে বহাল: %d জন, সমাপ্ত/গ্র্যাজুয়েট: %d জন।",
                        promotedCount, retainedCount, graduatedCount)
        );
    }

    private void validateDifferentSessions(AcademicSession sourceSession, AcademicSession targetSession) {
        if (sourceSession.getId().equals(targetSession.getId())) {
            throw bad("পূর্ববর্তী ও পরবর্তী সেশন আলাদা হতে হবে");
        }
    }

    private void validateTargetSession(AcademicSession targetSession) {
        if (!targetSession.isActive() || targetSession.isLocked()) {
            throw bad("নিষ্ক্রিয় বা লক করা টার্গেট সেশনে প্রমোশন করা যাবে না");
        }
        LocalDate today = DhakaTime.today();
        if (targetSession.getStartDate() == null || targetSession.getEndDate() == null
                || today.isBefore(targetSession.getStartDate()) || today.isAfter(targetSession.getEndDate())) {
            throw bad("টার্গেট সেশনটি বর্তমান তারিখের জন্য কার্যকর নয়");
        }
    }

    private static ApiException bad(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }
}
