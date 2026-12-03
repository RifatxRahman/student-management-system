package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.config.AttendanceProperties;
import com.sms.studentmanagement.dto.RoutineDtos.TimeSlotRequest;
import com.sms.studentmanagement.dto.RoutineDtos.TimeSlotResponse;
import com.sms.studentmanagement.entity.AcademicEvent;
import com.sms.studentmanagement.entity.TimeSlot;
import com.sms.studentmanagement.repository.AcademicEventRepository;
import com.sms.studentmanagement.repository.HolidayRepository;
import com.sms.studentmanagement.repository.TimeSlotRepository;
import com.sms.studentmanagement.repository.TimetableRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AcademicStep3Test {

    @Test
    void attendanceCalendarTreatsHolidayAcademicEventsAsClosed() {
        HolidayRepository holidayRepo = mock(HolidayRepository.class);
        AcademicEventRepository eventRepo = mock(AcademicEventRepository.class);
        AttendanceProperties props = new AttendanceProperties();
        props.setWeeklyOffDays(Set.of(DayOfWeek.FRIDAY));

        LocalDate date = LocalDate.of(2026, 12, 16); // Wednesday
        AcademicEvent victoryDay = new AcademicEvent();
        victoryDay.setTitle("বিজয় দিবস");
        victoryDay.setStartDate(date);
        victoryDay.setEndDate(date);
        victoryDay.setHoliday(true);

        when(holidayRepo.findByHolidayDate(date)).thenReturn(Optional.empty());
        when(eventRepo.findInRangeWithSession(date, date)).thenReturn(List.of(victoryDay));
        when(holidayRepo.findByHolidayDateBetweenOrderByHolidayDate(date, date)).thenReturn(List.of());

        AttendanceCalendar calendar = new AttendanceCalendar(holidayRepo, eventRepo, props);
        String reason = calendar.closedReason(date);
        assertNotNull(reason);
        assertTrue(reason.contains("বিজয় দিবস"));
        assertEquals(0L, calendar.workingDays(date, date));
    }

    @Test
    void timeSlotPersistsBreakFlag() {
        TimeSlotRepository slotRepo = mock(TimeSlotRepository.class);
        TimetableRepository timetableRepo = mock(TimetableRepository.class);
        AuditService audit = mock(AuditService.class);

        when(slotRepo.existsByName("টিফিন বিরতি")).thenReturn(false);
        when(slotRepo.findAllByOrderByStartTime()).thenReturn(List.of());
        when(slotRepo.save(any(TimeSlot.class))).thenAnswer(inv -> inv.getArgument(0));

        TimeSlotService service = new TimeSlotService(slotRepo, timetableRepo, audit);
        TimeSlotResponse resp = service.create(new TimeSlotRequest(
                "টিফিন বিরতি", LocalTime.of(13, 0), LocalTime.of(13, 30), true, true));
        assertTrue(resp.breakSlot());
    }
}
