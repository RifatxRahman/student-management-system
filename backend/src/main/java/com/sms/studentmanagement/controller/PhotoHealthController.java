package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentStatus;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import com.sms.studentmanagement.service.PhotoStorage;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/photo-health")
@RequiredArgsConstructor
public class PhotoHealthController {

    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final PhotoStorage photoStorage;

    public record PhotoIssueItem(
            String entityType,
            Long id,
            String code,
            String fullName,
            String phone,
            String photoPath,
            String issue) {
    }

    public record PhotoHealthReport(
            int totalStudents,
            int healthyStudents,
            int missingStudentPhotos,
            int brokenStudentFiles,
            int totalTeachers,
            int healthyTeachers,
            int missingTeacherPhotos,
            int brokenTeacherFiles,
            List<PhotoIssueItem> issues) {
    }

    @GetMapping
    public PhotoHealthReport check() {
        List<PhotoIssueItem> issues = new ArrayList<>();

        int totalStudents = 0;
        int healthyStudents = 0;
        int missingStudents = 0;
        int brokenStudents = 0;
        for (Student s : studentRepository.findAll()) {
            if (s.getStatus() != StudentStatus.ACTIVE) {
                continue;
            }
            totalStudents++;
            String path = s.getPhotoPath();
            if (path == null || path.isBlank()) {
                missingStudents++;
                issues.add(new PhotoIssueItem(
                        "STUDENT", s.getId(), s.getStudentCode(), s.getFullName(), s.getPhone(), null, "MISSING_PHOTO"));
            } else if (photoStorage.read(path).isEmpty()) {
                brokenStudents++;
                issues.add(new PhotoIssueItem(
                        "STUDENT", s.getId(), s.getStudentCode(), s.getFullName(), s.getPhone(), path, "BROKEN_FILE"));
            } else {
                healthyStudents++;
            }
        }

        int totalTeachers = 0;
        int healthyTeachers = 0;
        int missingTeachers = 0;
        int brokenTeachers = 0;
        for (Teacher t : teacherRepository.findAll()) {
            if (!t.isActive()) {
                continue;
            }
            totalTeachers++;
            String path = t.getPhotoPath();
            if (path == null || path.isBlank()) {
                missingTeachers++;
                issues.add(new PhotoIssueItem(
                        "TEACHER", t.getId(), t.getEmployeeId(), t.getFullName(), t.getPhone(), null, "MISSING_PHOTO"));
            } else if (photoStorage.read(path).isEmpty()) {
                brokenTeachers++;
                issues.add(new PhotoIssueItem(
                        "TEACHER", t.getId(), t.getEmployeeId(), t.getFullName(), t.getPhone(), path, "BROKEN_FILE"));
            } else {
                healthyTeachers++;
            }
        }

        return new PhotoHealthReport(
                totalStudents,
                healthyStudents,
                missingStudents,
                brokenStudents,
                totalTeachers,
                healthyTeachers,
                missingTeachers,
                brokenTeachers,
                issues);
    }
}
