package com.sms.studentmanagement.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sms.studentmanagement.security.Actor;
import com.sms.studentmanagement.service.AttendanceReportService;
import com.sms.studentmanagement.service.AttendanceService;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** finalize 204 দেয়, নইলে frontend খালি body-কে JSON ভেবে ভুল দেখায়। */
class AttendanceControllerTest {

    private AttendanceService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(AttendanceService.class);
        AttendanceReportService reportService = mock(AttendanceReportService.class);
        mvc = MockMvcBuilders.standaloneSetup(new AttendanceController(service, reportService)).build();
    }

    private JwtAuthenticationToken auth() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject("10")
                .claim("role", "TEACHER")
                .build();
        return new JwtAuthenticationToken(jwt);
    }

    @Test
    void finalizeReturnsNoContent() throws Exception {
        mvc.perform(post("/api/attendance/finalize")
                        .principal(auth())
                        .param("sectionId", "13")
                        .param("date", "2026-12-17"))
                .andExpect(status().isNoContent());
        verify(service).finalizeAttendance(any(Actor.class), eq(13L), eq(LocalDate.of(2026, 12, 17)));
    }
}
