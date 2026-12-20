package com.sms.studentmanagement.service;

import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.TeacherAssignment;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.TeacherAssignmentRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import com.sms.studentmanagement.security.Actor;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AttendanceAccess {

    private final TeacherRepository teacherRepository;
    private final TeacherAssignmentRepository assignmentRepository;
    private final EnrollmentRepository enrollmentRepository;

    /** শিক্ষকের প্রোফাইল আছে ও সক্রিয়, না হলে 403। */
    public Teacher activeTeacher(Actor actor) {
        Teacher teacher = teacherRepository.findByUserId(actor.userId())
                .orElseThrow(() -> new ApiException(HttpStatus.FORBIDDEN, "আপনার শিক্ষক-প্রোফাইল তৈরি হয়নি"));
        if (!teacher.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "আপনার শিক্ষক-প্রোফাইল নিষ্ক্রিয়");
        }
        return teacher;
    }

    /** Admin হলে ছাড়। শিক্ষক হলে এই সেকশনে তাঁর বরাদ্দ থাকতেই হবে, না হলে 403। */
    public void requireSection(Actor actor, Long sectionId, LocalDate from, LocalDate to) {
        if (actor.admin()) {
            return;
        }
        Teacher teacher = activeTeacher(actor);
        if (assignmentRepository.countCoverage(teacher.getId(), sectionId, from, to) == 0) {
            throw new ApiException(HttpStatus.FORBIDDEN, "এই সেকশনে আপনার হাজিরা নেওয়ার অনুমতি নেই");
        }
    }

    /**
     * ARC-03: সেশন-সেকশনের যেকোনো বিষয়ে বরাদ্দ থাকলেই অনুমতি (রিপোর্ট, প্রবেশপত্র, মার্কশিট ইত্যাদি)।
     * Admin হলে ছাড়; শিক্ষক হলে বরাদ্দ না থাকলে 403।
     */
    public void requireSection(Actor actor, Long sessionId, Long sectionId, String message) {
        if (actor.admin()) {
            return;
        }
        Teacher teacher = activeTeacher(actor);
        if (!assignmentRepository.existsByTeacherIdAndSessionIdAndSectionId(teacher.getId(), sessionId, sectionId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, message);
        }
    }

    /**
     * শিক্ষক হলে এই সেশনে এই সেকশনে বরাদ্দ থাকতে হবে এবং সেকশনটি ওই ক্লাসেরই হতে হবে; না হলে 403।
     */
    public void requireSectionInClass(
            Actor actor, Long sessionId, Long sectionId, Long classId, String message) {
        if (actor.admin()) {
            return;
        }
        if (sectionId == null || classId == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, message);
        }
        Teacher teacher = activeTeacher(actor);
        List<TeacherAssignment> assignments =
                assignmentRepository.findAllForTeacher(teacher.getId(), sessionId);
        for (int i = 0; i < assignments.size(); i++) {
            TeacherAssignment ta = assignments.get(i);
            if (ta.getSection().getId().equals(sectionId)
                    && ta.getSection().getSchoolClass().getId().equals(classId)) {
                return;
            }
        }
        throw new ApiException(HttpStatus.FORBIDDEN, message);
    }

    /** Admin হলে null (সব ক্লাস); শিক্ষক হলে এই সেশনে বরাদ্দ ক্লাসগুলোর আইডি। */
    public Set<Long> assignedClassIds(Actor actor, Long sessionId) {
        if (actor == null || actor.admin()) {
            return null;
        }
        Teacher teacher = activeTeacher(actor);
        Set<Long> ids = new HashSet<>();
        List<TeacherAssignment> assignments =
                assignmentRepository.findAllForTeacher(teacher.getId(), sessionId);
        for (int i = 0; i < assignments.size(); i++) {
            ids.add(assignments.get(i).getSection().getSchoolClass().getId());
        }
        return ids;
    }

    /** Admin হলে null (সব সেকশন); শিক্ষক হলে এই সেশনে বরাদ্দ সেকশনগুলোর আইডি। */
    public Set<Long> assignedSectionIds(Actor actor, Long sessionId) {
        if (actor == null || actor.admin()) {
            return null;
        }
        Teacher teacher = activeTeacher(actor);
        Set<Long> ids = new HashSet<>();
        List<TeacherAssignment> assignments =
                assignmentRepository.findAllForTeacher(teacher.getId(), sessionId);
        for (int i = 0; i < assignments.size(); i++) {
            ids.add(assignments.get(i).getSection().getId());
        }
        return ids;
    }

    /** শিক্ষকের বরাদ্দ সেকশনে সক্রিয় ভর্তি আছে এমন শিক্ষার্থী ছাড়া ছবি/তথ্য নয়। */
    public void requireStudentAccess(Actor actor, Long studentId, String message) {
        if (actor.admin()) {
            return;
        }
        Teacher teacher = activeTeacher(actor);
        List<Enrollment> enrollments =
                enrollmentRepository.findByStudentAndStatus(studentId, EnrollmentStatus.ACTIVE);
        for (int i = 0; i < enrollments.size(); i++) {
            Enrollment en = enrollments.get(i);
            if (assignmentRepository.existsByTeacherIdAndSessionIdAndSectionId(
                    teacher.getId(), en.getSession().getId(), en.getSection().getId())) {
                return;
            }
        }
        throw new ApiException(HttpStatus.FORBIDDEN, message);
    }

    /**
     * ARC-03: মার্কস এন্ট্রি/দেখার জন্য এই সেশন-সেকশনের নির্দিষ্ট বিষয়ে বরাদ্দ থাকতেই হবে।
     * Admin হলে ছাড়; শিক্ষক হলে বরাদ্দ না থাকলে 403।
     */
    public void requireSectionSubject(
            Actor actor, Long sessionId, Long sectionId, Long subjectId, String message) {
        if (actor.admin()) {
            return;
        }
        Teacher teacher = activeTeacher(actor);
        if (!assignmentRepository.existsByTeacherIdAndSessionIdAndSectionIdAndSubjectId(
                teacher.getId(), sessionId, sectionId, subjectId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, message);
        }
    }
}