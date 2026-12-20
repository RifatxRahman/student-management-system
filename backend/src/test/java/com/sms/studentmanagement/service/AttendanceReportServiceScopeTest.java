package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.AttendanceDtos.StudentHistory;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.AttendanceRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.security.Actor;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class AttendanceReportServiceScopeTest {

    private static final String DENIED = "এই শিক্ষার্থীর হাজিরা দেখার অনুমতি আপনার নেই";

    @Mock SectionRepository sectionRepository;
    @Mock EnrollmentRepository enrollmentRepository;
    @Mock AttendanceRepository attendanceRepository;
    @Mock AttendanceAccess access;
    @Mock AttendanceCalendar calendar;

    AttendanceReportService service;

    final Actor teacherActor = new Actor(10L, false);
    final LocalDate from = LocalDate.of(2026, 1, 1);
    final LocalDate to = LocalDate.of(2026, 12, 31);

    @BeforeEach
    void setUp() {
        service = new AttendanceReportService(
                sectionRepository, enrollmentRepository, attendanceRepository, access, calendar);
    }

    private Enrollment enrollment() {
        AcademicSession session = new AcademicSession();
        session.setId(1L);

        SchoolClass cls = new SchoolClass();
        cls.setId(4L);
        cls.setName("Play");

        Section section = new Section();
        section.setId(10L);
        section.setName("A");

        Student student = new Student();
        student.setId(6L);
        student.setStudentCode("2026-00006");
        student.setFullName("Sakib");

        Enrollment enrollment = new Enrollment();
        enrollment.setId(77L);
        enrollment.setSession(session);
        enrollment.setSchoolClass(cls);
        enrollment.setSection(section);
        enrollment.setStudent(student);
        enrollment.setRollNumber(3);
        return enrollment;
    }

    @Test
    void studentHistoryChecksAssignmentInEnrollmentsSessionAndSection() {
        Enrollment enrollment = enrollment();
        when(enrollmentRepository.findById(77L)).thenReturn(Optional.of(enrollment));
        when(attendanceRepository.findByEnrollmentAndRange(77L, from, to)).thenReturn(List.of());

        StudentHistory result = service.studentHistory(teacherActor, 77L, from, to);

        verify(access).requireSection(teacherActor, 1L, 10L, DENIED);
        assertEquals(6L, result.studentId());
        assertEquals("Sakib", result.studentName());
        assertEquals("Play", result.className());
        assertEquals("A", result.sectionName());
        assertEquals(3, result.rollNumber());
    }

    @Test
    void studentHistoryDeniedDoesNotReadAttendance() {
        Enrollment enrollment = enrollment();
        when(enrollmentRepository.findById(77L)).thenReturn(Optional.of(enrollment));
        doThrow(new ApiException(HttpStatus.FORBIDDEN, DENIED))
                .when(access).requireSection(teacherActor, 1L, 10L, DENIED);

        ApiException error = assertThrows(ApiException.class,
                () -> service.studentHistory(teacherActor, 77L, from, to));

        assertEquals(HttpStatus.FORBIDDEN, error.getStatus());
        verify(attendanceRepository, never()).findByEnrollmentAndRange(anyLong(), any(), any());
    }
}
