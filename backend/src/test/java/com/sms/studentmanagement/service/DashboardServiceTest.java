package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.AttendanceDayCount;
import com.sms.studentmanagement.dto.DashboardDtos.DashboardSummaryResponse;
import com.sms.studentmanagement.entity.AttendanceStatus;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.AttendanceRepository;
import com.sms.studentmanagement.repository.AuditLogRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.FeePaymentRepository;
import com.sms.studentmanagement.repository.HolidayRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.TeacherAssignmentRepository;
import com.sms.studentmanagement.repository.TeacherRepository;
import com.sms.studentmanagement.util.DhakaTime;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * PERF-03: ড্যাশবোর্ডের ট্রেন্ড এখন এক কুয়েরিতেই আসে।
 * পুরনো পথ (প্রতিদিন আলাদা countSchoolWideOnDate) আর ডাকা হয় না।
 */
@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    StudentRepository studentRepository;

    @Mock
    TeacherRepository teacherRepository;

    @Mock
    SchoolClassRepository schoolClassRepository;

    @Mock
    AcademicSessionRepository academicSessionRepository;

    @Mock
    AttendanceRepository attendanceRepository;

    @Mock
    HolidayRepository holidayRepository;

    @Mock
    AuditLogRepository auditLogRepository;

    @Mock
    AttendanceCalendar calendar;

    @Mock
    EnrollmentRepository enrollmentRepository;

    @Mock
    FeePaymentRepository feePaymentRepository;

    @Mock
    SectionRepository sectionRepository;

    @Mock
    TeacherAssignmentRepository assignmentRepository;

    @InjectMocks
    DashboardService service;

    @Test
    void summaryReadsAttendanceOnceForWholeTrend() {
        LocalDate today = DhakaTime.today();
        LocalDate yesterday = today.minusDays(1);

        when(studentRepository.count()).thenReturn(120L);
        when(teacherRepository.count()).thenReturn(9L);
        when(schoolClassRepository.count()).thenReturn(6L);
        when(academicSessionRepository.findByActiveTrue()).thenReturn(Optional.empty());
        when(calendar.closedDays(any(), any())).thenReturn(Set.of());
        when(attendanceRepository.countDailyByStatusBetween(any(), any())).thenReturn(List.of(
                new AttendanceDayCount(today, AttendanceStatus.PRESENT, 100L),
                new AttendanceDayCount(today, AttendanceStatus.ABSENT, 20L),
                new AttendanceDayCount(yesterday, AttendanceStatus.PRESENT, 80L),
                new AttendanceDayCount(yesterday, AttendanceStatus.ABSENT, 40L)));
        when(auditLogRepository.findTop5ByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(holidayRepository.findTop5ByHolidayDateGreaterThanEqualOrderByHolidayDateAsc(any()))
                .thenReturn(List.of());
        when(enrollmentRepository.findStartingBetween(any(), any())).thenReturn(List.of());
        when(feePaymentRepository.findActiveByPaymentDateRange(any(), any())).thenReturn(List.of());

        DashboardSummaryResponse res = service.getSummary(null);

        assertEquals(120L, res.stats().totalStudents());
        assertEquals(100L, res.stats().todayPresent());
        assertEquals(20L, res.stats().todayAbsent());
        assertEquals(false, res.stats().isHolidayToday());

        assertEquals(7, res.attendanceTrend().size());
        assertEquals(yesterday, res.attendanceTrend().get(5).date());
        assertEquals(80L, res.attendanceTrend().get(5).present());
        assertEquals(40L, res.attendanceTrend().get(5).absent());
        assertEquals(today, res.attendanceTrend().get(6).date());
        assertEquals(100L, res.attendanceTrend().get(6).present());

        assertEquals(6, res.admissionTrend().size());
        assertEquals(6, res.collectionTrend().size());
        assertEquals(java.time.YearMonth.from(today).toString(), res.admissionTrend().get(5).month());

        verify(attendanceRepository).countDailyByStatusBetween(any(), any());
        verify(attendanceRepository, never()).countSchoolWideOnDate(any());
    }

    @Test
    void branchFilterUsesOnlyThatBranchsSections() {
        LocalDate today = DhakaTime.today();
        com.sms.studentmanagement.entity.Institution branch = new com.sms.studentmanagement.entity.Institution();
        branch.setId(7L);
        com.sms.studentmanagement.entity.SchoolClass cls = new com.sms.studentmanagement.entity.SchoolClass();
        cls.setId(4L);
        com.sms.studentmanagement.entity.Section sec = new com.sms.studentmanagement.entity.Section();
        sec.setId(11L);
        sec.setSchoolClass(cls);
        sec.setInstitution(branch);

        com.sms.studentmanagement.entity.AcademicSession session = new com.sms.studentmanagement.entity.AcademicSession();
        session.setId(1L);
        session.setName("2026");

        when(sectionRepository.searchOrdered(null)).thenReturn(List.of(sec));
        when(academicSessionRepository.findByActiveTrue()).thenReturn(Optional.of(session));
        when(enrollmentRepository.countActiveInSections(any(), any(), any())).thenReturn(15L);
        when(assignmentRepository.countDistinctTeachersBySectionIds(any())).thenReturn(3L);
        when(attendanceRepository.countDailyByStatusBetweenForSections(any(), any(), any())).thenReturn(List.of(
                new AttendanceDayCount(today, AttendanceStatus.PRESENT, 12L),
                new AttendanceDayCount(today, AttendanceStatus.ABSENT, 3L)));
        when(calendar.closedDays(any(), any())).thenReturn(Set.of());
        when(auditLogRepository.findTop5ByOrderByCreatedAtDesc()).thenReturn(List.of());
        when(holidayRepository.findTop5ByHolidayDateGreaterThanEqualOrderByHolidayDateAsc(any()))
                .thenReturn(List.of());
        when(enrollmentRepository.findStartingBetween(any(), any())).thenReturn(List.of());
        when(feePaymentRepository.findActiveByPaymentDateRange(any(), any())).thenReturn(List.of());

        DashboardSummaryResponse res = service.getSummary(null, 7L);

        assertEquals(15L, res.stats().totalStudents());
        assertEquals(3L, res.stats().totalTeachers());
        assertEquals(1L, res.stats().totalClasses());
        assertEquals(12L, res.stats().todayPresent());
        assertEquals(3L, res.stats().todayAbsent());
        verify(attendanceRepository).countDailyByStatusBetweenForSections(any(), any(), any());
        verify(attendanceRepository, never()).countDailyByStatusBetween(any(), any());
    }
}
