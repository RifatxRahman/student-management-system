package com.sms.studentmanagement.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sms.studentmanagement.config.SecurityConfig;
import com.sms.studentmanagement.controller.ExamRoutineController;
import com.sms.studentmanagement.controller.NotificationController;
import com.sms.studentmanagement.controller.ReportExportController;
import com.sms.studentmanagement.controller.StudentController;
import com.sms.studentmanagement.controller.StudentPortalController;
import com.sms.studentmanagement.dto.PeopleDtos.StudentPortalInfo;
import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import com.sms.studentmanagement.repository.UserRepository;
import com.sms.studentmanagement.service.AuditService;
import com.sms.studentmanagement.service.EnrollmentService;
import com.sms.studentmanagement.service.ExamRoutineService;
import com.sms.studentmanagement.service.NotificationService;
import com.sms.studentmanagement.service.ReportExportService;
import com.sms.studentmanagement.service.SmsAnalyticsService;
import com.sms.studentmanagement.service.StudentPortalService;
import com.sms.studentmanagement.service.StudentService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * নতুন endpoint-গুলোর URL নিরাপত্তা নিয়ম আসল SecurityConfig দিয়ে যাচাই করে।
 * ডেটাবেস ছাড়াই চলে: controller service-গুলো mock, আর অনুরোধে JWT ব্যবহারকারী বসানো হয়।
 */
@WebMvcTest(controllers = {
        StudentPortalController.class,
        ExamRoutineController.class,
        ReportExportController.class,
        NotificationController.class,
        StudentController.class
})
@Import(SecurityConfig.class)
class NewEndpointsSecurityTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    StudentPortalService studentPortalService;

    @MockitoBean
    ExamRoutineService examRoutineService;

    @MockitoBean
    ReportExportService reportExportService;

    @MockitoBean
    NotificationService notificationService;

    @MockitoBean
    SmsAnalyticsService smsAnalyticsService;

    @MockitoBean
    StudentService studentService;

    @MockitoBean
    EnrollmentService enrollmentService;

    @MockitoBean
    TemporaryPasswordStore temporaryPasswordStore;

    @MockitoBean
    UserRepository userRepository;

    @MockitoBean
    AuditService auditService;

    @MockitoBean
    ClientIpResolver clientIpResolver;

    @MockitoBean
    JwtDecoder jwtDecoder;

    @Test
    void anonymousRequestsToNewEndpointsAreRejected() throws Exception {
        mvc.perform(get("/api/student/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/exam-routine")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/reports/export/teachers")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/admin/notifications/analytics")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/students/1/portal-account")).andExpect(status().isUnauthorized());
    }

    @Test
    void studentPortalIsOnlyForStudentRole() throws Exception {
        mvc.perform(get("/api/student/me").with(auth(Role.ADMIN))).andExpect(status().isForbidden());
        mvc.perform(get("/api/student/me").with(auth(Role.TEACHER))).andExpect(status().isForbidden());
        mvc.perform(get("/api/student/me").with(auth(Role.STAFF))).andExpect(status().isForbidden());
        mvc.perform(get("/api/student/me").with(auth(Role.ACCOUNTANT))).andExpect(status().isForbidden());
        mvc.perform(get("/api/student/me").with(auth(Role.GUARDIAN))).andExpect(status().isForbidden());

        when(studentPortalService.getMe(1L)).thenReturn(null);
        mvc.perform(get("/api/student/me").with(auth(Role.STUDENT))).andExpect(status().isOk());
    }

    @Test
    void examRoutineIsOnlyForAdminAndTeacher() throws Exception {
        when(examRoutineService.listForStaff(any(), any())).thenReturn(List.of());

        mvc.perform(get("/api/exam-routine").with(auth(Role.ADMIN))).andExpect(status().isOk());
        mvc.perform(get("/api/exam-routine").with(auth(Role.TEACHER))).andExpect(status().isOk());
        mvc.perform(get("/api/exam-routine").with(auth(Role.STAFF))).andExpect(status().isForbidden());
        mvc.perform(get("/api/exam-routine").with(auth(Role.ACCOUNTANT))).andExpect(status().isForbidden());
        mvc.perform(get("/api/exam-routine").with(auth(Role.GUARDIAN))).andExpect(status().isForbidden());
        mvc.perform(get("/api/exam-routine").with(auth(Role.STUDENT))).andExpect(status().isForbidden());
    }

    @Test
    void reportExportsAreOnlyForAdminAccountantAndStaff() throws Exception {
        when(reportExportService.exportTeachers()).thenReturn(new byte[] {1, 2, 3});

        for (Role role : new Role[] {Role.ADMIN, Role.ACCOUNTANT, Role.STAFF}) {
            mvc.perform(get("/api/reports/export/teachers").with(auth(role)))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.CONTENT_TYPE,
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        }
        mvc.perform(get("/api/reports/export/teachers").with(auth(Role.TEACHER))).andExpect(status().isForbidden());
        mvc.perform(get("/api/reports/export/teachers").with(auth(Role.GUARDIAN))).andExpect(status().isForbidden());
        mvc.perform(get("/api/reports/export/teachers").with(auth(Role.STUDENT))).andExpect(status().isForbidden());
    }

    @Test
    void smsAnalyticsIsAdminOnly() throws Exception {
        mvc.perform(get("/api/admin/notifications/analytics").with(auth(Role.ADMIN))).andExpect(status().isOk());
        mvc.perform(get("/api/admin/notifications/analytics").with(auth(Role.TEACHER))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/notifications/analytics").with(auth(Role.ACCOUNTANT))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/notifications/analytics").with(auth(Role.STAFF))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/notifications/analytics").with(auth(Role.GUARDIAN))).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/notifications/analytics").with(auth(Role.STUDENT))).andExpect(status().isForbidden());
    }

    @Test
    void studentPortalAccountManagementNeedsStudentManageAuthority() throws Exception {
        when(studentService.getPortalAccount(1L)).thenReturn(new StudentPortalInfo(null, null, null));

        mvc.perform(get("/api/students/1/portal-account").with(auth(Role.ADMIN))).andExpect(status().isOk());
        mvc.perform(get("/api/students/1/portal-account").with(auth(Role.STAFF))).andExpect(status().isForbidden());
        mvc.perform(get("/api/students/1/portal-account").with(auth(Role.STAFF, "STUDENT_MANAGE")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/students/1/portal-account").with(auth(Role.TEACHER))).andExpect(status().isForbidden());
        mvc.perform(get("/api/students/1/portal-account").with(auth(Role.GUARDIAN))).andExpect(status().isForbidden());
        mvc.perform(get("/api/students/1/portal-account").with(auth(Role.STUDENT))).andExpect(status().isForbidden());
    }

    private RequestPostProcessor auth(Role role, String... extraAuthorities) {
        User user = new User();
        user.setId(1L);
        user.setUsername("security_test");
        user.setFullName("Security Test");
        user.setRole(role);
        user.setStatus(UserStatus.ACTIVE);
        user.setMustChangePassword(false);
        user.setTokenVersion(0);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        List<String> authorityNames = new ArrayList<>();
        authorityNames.add("ROLE_" + role.name());
        authorityNames.addAll(List.of(extraAuthorities));

        Jwt token = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject("1")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60))
                .claims(c -> c.putAll(Map.of(
                        "role", role.name(),
                        "ver", 0L,
                        "authorities", authorityNames)))
                .build();

        GrantedAuthority[] authorities = authorityNames.stream()
                .map(SimpleGrantedAuthority::new)
                .toArray(GrantedAuthority[]::new);
        return jwt().jwt(token).authorities(authorities);
    }
}
