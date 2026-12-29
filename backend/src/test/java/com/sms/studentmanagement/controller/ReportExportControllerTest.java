package com.sms.studentmanagement.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sms.studentmanagement.service.ReportExportService;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class ReportExportControllerTest {

    private ReportExportService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = mock(ReportExportService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ReportExportController(service)).build();
    }

    @Test
    void teachersExportReturnsXlsxAttachment() throws Exception {
        when(service.exportTeachers()).thenReturn(new byte[] {1, 2, 3});

        mvc.perform(get("/api/reports/export/teachers"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("teachers.xlsx")));
    }

    @Test
    void dueListExportPassesFiltersAndOnlyWithDueFlag() throws Exception {
        when(service.exportDueList(1L, 4L, 3L, "2026", true)).thenReturn(new byte[] {1});

        mvc.perform(get("/api/reports/export/due-list")
                        .param("sessionId", "1")
                        .param("classId", "4")
                        .param("sectionId", "3")
                        .param("yearFilter", "2026")
                        .param("onlyWithDue", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("due_list.xlsx")));
        verify(service).exportDueList(1L, 4L, 3L, "2026", true);

        when(service.exportDueList(1L, 4L, null, null, false)).thenReturn(new byte[] {1});
        mvc.perform(get("/api/reports/export/due-list")
                        .param("sessionId", "1")
                        .param("classId", "4"))
                .andExpect(status().isOk());
        verify(service).exportDueList(1L, 4L, null, null, false);

        mvc.perform(get("/api/reports/export/due-list")).andExpect(status().isBadRequest());
    }

    @Test
    void monthlyStatementPassesDates() throws Exception {
        when(service.exportMonthlyStatement(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(new byte[] {1});

        mvc.perform(get("/api/reports/export/monthly-statement")
                        .param("startDate", "2026-12-01")
                        .param("endDate", "2026-12-31"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        containsString("monthly_income_expense.xlsx")));
        verify(service).exportMonthlyStatement(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
    }
}
