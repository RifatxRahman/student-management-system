package com.sms.studentmanagement.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.controller.PhotoHealthController.PhotoHealthReport;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentStatus;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import com.sms.studentmanagement.service.PhotoStorage;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PhotoHealthControllerTest {

    @Test
    void detectsMissingAndBrokenPhotosForActiveStudentsAndTeachers() {
        StudentRepository studentRepo = mock(StudentRepository.class);
        TeacherRepository teacherRepo = mock(TeacherRepository.class);
        PhotoStorage storage = mock(PhotoStorage.class);

        Student healthy = new Student();
        healthy.setId(1L);
        healthy.setStudentCode("S-1");
        healthy.setFullName("Amina");
        healthy.setStatus(StudentStatus.ACTIVE);
        healthy.setPhotoPath("ok.jpg");

        Student missing = new Student();
        missing.setId(2L);
        missing.setStudentCode("S-2");
        missing.setFullName("Babu");
        missing.setStatus(StudentStatus.ACTIVE);
        missing.setPhotoPath(null);

        Student broken = new Student();
        broken.setId(3L);
        broken.setStudentCode("S-3");
        broken.setFullName("Choton");
        broken.setStatus(StudentStatus.ACTIVE);
        broken.setPhotoPath("gone.jpg");

        Teacher teacher = new Teacher();
        teacher.setId(10L);
        teacher.setEmployeeId("T-1");
        teacher.setFullName("Karim Sir");
        teacher.setActive(true);
        teacher.setPhotoPath(null);

        when(studentRepo.findAll()).thenReturn(List.of(healthy, missing, broken));
        when(teacherRepo.findAll()).thenReturn(List.of(teacher));
        when(storage.read("ok.jpg")).thenReturn(Optional.of(new byte[] {1, 2}));
        when(storage.read("gone.jpg")).thenReturn(Optional.empty());

        PhotoHealthController controller = new PhotoHealthController(studentRepo, teacherRepo, storage);
        PhotoHealthReport report = controller.check();

        assertEquals(3, report.totalStudents());
        assertEquals(1, report.healthyStudents());
        assertEquals(1, report.missingStudentPhotos());
        assertEquals(1, report.brokenStudentFiles());
        assertEquals(1, report.totalTeachers());
        assertEquals(0, report.healthyTeachers());
        assertEquals(1, report.missingTeacherPhotos());
        assertEquals(3, report.issues().size());
    }
}
