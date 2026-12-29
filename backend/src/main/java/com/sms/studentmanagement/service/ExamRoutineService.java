package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.StudentPortalDtos.ExamRoutineItem;
import com.sms.studentmanagement.dto.StudentPortalDtos.ExamRoutineSubject;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.ExamStatus;
import com.sms.studentmanagement.entity.ExamSubject;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.TeacherAssignment;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.ExamSubjectRepository;
import com.sms.studentmanagement.repository.TeacherAssignmentRepository;
import com.sms.studentmanagement.security.Actor;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** পরীক্ষার তারিখ-ভিত্তিক রুটিন (প্রিন্ট ও ওয়েবসাইটে দেখানোর জন্য)। */
@Service
@RequiredArgsConstructor
public class ExamRoutineService {

    private final ExamRepository examRepository;
    private final ExamSubjectRepository examSubjectRepository;
    private final AcademicSessionRepository sessionRepository;
    private final TeacherAssignmentRepository assignmentRepository;
    private final AttendanceAccess access;

    /** Admin সব পরীক্ষা দেখেন; শিক্ষক শুধু নিজের বরাদ্দ ক্লাসের পরীক্ষা দেখেন। */
    @Transactional(readOnly = true)
    public List<ExamRoutineItem> listForStaff(Actor actor, Long classId) {
        Long sessionId = sessionRepository.findByActiveTrue().map(AcademicSession::getId).orElse(null);
        if (sessionId == null) {
            return List.of();
        }
        List<Exam> exams = examRepository.search(sessionId, classId);
        if (actor != null && !actor.admin()) {
            Teacher teacher = access.activeTeacher(actor);
            Set<Long> allowedClassIds = new HashSet<>();
            List<TeacherAssignment> assignments = assignmentRepository.findAllForTeacher(teacher.getId(), sessionId);
            for (int i = 0; i < assignments.size(); i++) {
                allowedClassIds.add(assignments.get(i).getSection().getSchoolClass().getId());
            }
            List<Exam> filtered = new ArrayList<>();
            for (int i = 0; i < exams.size(); i++) {
                if (allowedClassIds.contains(exams.get(i).getSchoolClass().getId())) {
                    filtered.add(exams.get(i));
                }
            }
            exams = filtered;
        }
        return build(exams);
    }

    /** একটি শ্রেণির প্রকাশিত পরীক্ষার রুটিন — শিক্ষার্থী ও অভিভাবক পোর্টালের জন্য; DRAFT দেখানো হয় না। */
    @Transactional(readOnly = true)
    public List<ExamRoutineItem> forClass(Long sessionId, Long classId) {
        if (sessionId == null || classId == null) {
            return List.of();
        }
        List<Exam> exams = examRepository.search(sessionId, classId);
        List<Exam> published = new ArrayList<>();
        for (int i = 0; i < exams.size(); i++) {
            if (exams.get(i).getStatus() == ExamStatus.PUBLISHED) {
                published.add(exams.get(i));
            }
        }
        return build(published);
    }

    private List<ExamRoutineItem> build(List<Exam> exams) {
        List<ExamRoutineItem> result = new ArrayList<>();
        for (int i = 0; i < exams.size(); i++) {
            Exam exam = exams.get(i);
            List<ExamSubject> rows = examSubjectRepository.findAllWithSubject(exam.getId());
            if (rows.isEmpty()) {
                continue;
            }
            List<ExamRoutineSubject> subjects = new ArrayList<>();
            for (int j = 0; j < rows.size(); j++) {
                ExamSubject es = rows.get(j);
                subjects.add(new ExamRoutineSubject(
                        es.getId(),
                        es.getSubject().getName(),
                        es.getSubject().getCode(),
                        es.getExamDate(),
                        es.getExamTime(),
                        es.getFullMarks(),
                        es.getPassMarks(),
                        es.isOptional(),
                        es.getSubjectOrder()));
            }
            result.add(new ExamRoutineItem(
                    exam.getId(),
                    exam.getName(),
                    exam.getExamType().name(),
                    exam.getSchoolClass().getName(),
                    exam.getSession().getName(),
                    exam.getStartDate(),
                    exam.getEndDate(),
                    subjects));
        }
        return result;
    }
}
