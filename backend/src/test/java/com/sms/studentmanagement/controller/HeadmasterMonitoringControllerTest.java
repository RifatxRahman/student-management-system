package com.sms.studentmanagement.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.controller.HeadmasterMonitoringController.HeadmasterMonitoringResponse;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.LeaveStatus;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.AttendanceRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.ExamRepository;
import com.sms.studentmanagement.repository.InstitutionRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.LeaveApplicationRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.TeacherAttendanceRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class HeadmasterMonitoringControllerTest {

    @Test
    void returnsMonitoringOverviewWithTeacherAndDuesSummary() {
        AcademicSessionRepository sessRepo = mock(AcademicSessionRepository.class);
        SectionRepository secRepo = mock(SectionRepository.class);
        EnrollmentRepository enRepo = mock(EnrollmentRepository.class);
        AttendanceRepository attRepo = mock(AttendanceRepository.class);
        TeacherRepository tRepo = mock(TeacherRepository.class);
        TeacherAttendanceRepository taRepo = mock(TeacherAttendanceRepository.class);
        LeaveApplicationRepository leaveRepo = mock(LeaveApplicationRepository.class);
        ExamRepository exRepo = mock(ExamRepository.class);
        InvoiceRepository invRepo = mock(InvoiceRepository.class);
        InstitutionRepository instRepo = mock(InstitutionRepository.class);

        AcademicSession sess = new AcademicSession();
        sess.setId(1L);
        sess.setName("2026");
        sess.setActive(true);

        Teacher t = new Teacher();
        t.setId(5L);
        t.setActive(true);

        when(sessRepo.findAll()).thenReturn(List.of(sess));
        when(secRepo.findAll()).thenReturn(List.of());
        when(tRepo.findAll()).thenReturn(List.of(t));
        when(taRepo.findByAttendanceDateWithTeacher(any())).thenReturn(List.of());
        when(leaveRepo.findByStatusWithTeacher(LeaveStatus.PENDING)).thenReturn(List.of());
        when(invRepo.sumTotalUnpaidDues()).thenReturn(new BigDecimal("1500.00"));
        when(invRepo.findUnpaidForAging()).thenReturn(List.of());
        when(instRepo.findAllByOrderByDefaultInstitutionDescIdAsc()).thenReturn(List.of());
        when(exRepo.search(null, null)).thenReturn(List.of());

        HeadmasterMonitoringController controller = new HeadmasterMonitoringController(
                sessRepo, secRepo, enRepo, attRepo, tRepo, taRepo, leaveRepo, exRepo, invRepo, instRepo);
        HeadmasterMonitoringResponse res = controller.overview();

        assertEquals("2026", res.activeSessionName());
        assertEquals(1, res.teacherSummary().totalActive());
        assertEquals(1, res.teacherSummary().notMarked());
        assertEquals(new BigDecimal("1500.00"), res.totalUnpaidDues());
    }
}
