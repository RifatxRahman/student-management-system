package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.AdminUserDtos.CreatedUserResponse;
import com.sms.studentmanagement.dto.PeopleDtos.StudentPortalCredentialsResponse;
import com.sms.studentmanagement.dto.PeopleDtos.StudentPortalInfo;
import com.sms.studentmanagement.dto.UserResponse;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.exception.ApiException;
import org.springframework.http.HttpStatus;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentStatus;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.GuardianRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.UserRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StudentServiceTest {

    @Mock
    StudentRepository studentRepository;

    @Mock
    GuardianRepository guardianRepository;

    @Mock
    StudentGuardianRepository studentGuardianRepository;

    @Mock
    EnrollmentRepository enrollmentRepository;

    @Mock
    AcademicSessionRepository sessionRepository;

    @Mock
    StudentCodeGenerator codeGenerator;

    @Mock
    AuditService auditService;

    @Mock
    UserRepository userRepository;

    @Mock
    AdminUserService adminUserService;

    StudentService service;
    Student student;

    @BeforeEach
    void setUp() {
        service = new StudentService(
                studentRepository, guardianRepository, studentGuardianRepository,
                enrollmentRepository, sessionRepository, codeGenerator, auditService,
                userRepository, adminUserService);

        student = new Student();
        student.setId(1L);
        student.setStudentCode("2026-00001");
        student.setFullName("Rahim");
        student.setStatus(StudentStatus.ACTIVE);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));
    }

    @Test
    void cannotDeleteStudentWithActiveEnrollment() {
        when(enrollmentRepository.existsByStudentIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(true);

        assertThrows(ApiException.class, () -> service.softDelete(1L));
        assertNull(student.getDeletedAt());
    }

    @Test
    void canDeleteStudentWithoutActiveEnrollment() {
        when(enrollmentRepository.existsByStudentIdAndStatus(1L, EnrollmentStatus.ACTIVE)).thenReturn(false);

        service.softDelete(1L);

        assertNotNull(student.getDeletedAt());
    }

    @Test
    void getPortalAccountReturnsEmptyInfoWhenNoAccount() {
        StudentPortalInfo info = service.getPortalAccount(1L);

        assertNull(info.userId());
        assertNull(info.username());
        assertNull(info.status());
    }

    @Test
    void createPortalAccountRejectsAlreadyLinkedStudent() {
        student.setUser(new User());

        ApiException error = assertThrows(ApiException.class, () -> service.createPortalAccount(1L, null));

        assertEquals(HttpStatus.CONFLICT, error.getStatus());
    }

    @Test
    void createPortalAccountUsesStudentCodeAndCreatesStudentRoleUser() {
        student.setPhone("01711000001");
        User user = new User();
        user.setId(50L);
        user.setUsername("2026-00001");
        user.setFullName("Rahim");
        user.setRole(Role.STUDENT);
        user.setStatus(UserStatus.ACTIVE);
        when(adminUserService.create("2026-00001", "Rahim", Role.STUDENT, "01711000001"))
                .thenReturn(new CreatedUserResponse(UserResponse.from(user), "reveal-token", 120));
        when(userRepository.findById(50L)).thenReturn(Optional.of(user));

        StudentPortalCredentialsResponse response = service.createPortalAccount(1L, null);

        assertEquals("2026-00001", response.username());
        assertEquals("reveal-token", response.revealToken());
        assertEquals(user, student.getUser());
    }

    @Test
    void resetPasswordRequiresExistingPortalAccount() {
        ApiException error = assertThrows(ApiException.class, () -> service.resetPortalPassword(1L));

        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
    }

    @Test
    void togglePortalStatusDeactivatesActiveUser() {
        User user = new User();
        user.setId(50L);
        user.setUsername("2026-00001");
        user.setFullName("Rahim");
        user.setRole(Role.STUDENT);
        user.setStatus(UserStatus.ACTIVE);
        student.setUser(user);
        User deactivated = new User();
        deactivated.setId(50L);
        deactivated.setUsername("2026-00001");
        deactivated.setFullName("Rahim");
        deactivated.setRole(Role.STUDENT);
        deactivated.setStatus(UserStatus.DEACTIVATED);
        when(adminUserService.deactivate(50L, -1L)).thenReturn(UserResponse.from(deactivated));

        StudentPortalInfo info = service.togglePortalStatus(1L);

        assertEquals("DEACTIVATED", info.status());
    }

    @Test
    void graduatingClosesActiveEnrollments() {
        Enrollment enrollment = new Enrollment();
        enrollment.setStatus(EnrollmentStatus.ACTIVE);
        enrollment.setStartDate(LocalDate.of(2020, 1, 1));
        when(enrollmentRepository.findByStudentAndStatus(1L, EnrollmentStatus.ACTIVE))
                .thenReturn(List.of(enrollment));

        service.changeStatus(1L, StudentStatus.GRADUATED);

        assertEquals(StudentStatus.GRADUATED, student.getStatus());
        assertEquals(EnrollmentStatus.COMPLETED, enrollment.getStatus());
        assertNotNull(enrollment.getEndDate());
    }
}