package com.sms.studentmanagement.service;

import com.sms.studentmanagement.config.AttendanceProperties;
import com.sms.studentmanagement.entity.AcademicEvent;
import com.sms.studentmanagement.entity.Holiday;
import com.sms.studentmanagement.repository.AcademicEventRepository;
import com.sms.studentmanagement.repository.HolidayRepository;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class AttendanceCalendar {

    private final HolidayRepository holidayRepository;
    private final AcademicEventRepository academicEventRepository;
    private final AttendanceProperties properties;

    public AttendanceCalendar(HolidayRepository holidayRepository, AttendanceProperties properties) {
        this(holidayRepository, null, properties);
    }

    @Autowired
    public AttendanceCalendar(
            HolidayRepository holidayRepository,
            AcademicEventRepository academicEventRepository,
            AttendanceProperties properties) {
        this.holidayRepository = holidayRepository;
        this.academicEventRepository = academicEventRepository;
        this.properties = properties;
    }

    /** দিনটা বন্ধ হলে কারণ ফেরায়, খোলা (কর্মদিবস) হলে null। */
    public String closedReason(LocalDate date) {
        if (properties.getWeeklyOffDays().contains(date.getDayOfWeek())) {
            return "সাপ্তাহিক ছুটির দিন";
        }
        String holidayReason = holidayRepository.findByHolidayDate(date)
                .map(h -> "ছুটি: " + h.getName())
                .orElse(null);
        if (holidayReason != null) {
            return holidayReason;
        }
        if (academicEventRepository != null) {
            List<AcademicEvent> events = academicEventRepository.findInRangeWithSession(date, date);
            for (AcademicEvent event : events) {
                if (event.isHoliday()) {
                    return "ছুটি (ক্যালেন্ডার): " + event.getTitle();
                }
            }
        }
        return null;
    }

    /**
     * PERF-03: [from, to] রেঞ্জের বন্ধ দিনগুলো একবারেই বের করে।
     * প্রতিদিন আলাদা করে closedReason() ডাকলে দিনে ২টি কুয়েরি লাগে — ড্যাশবোর্ডে সেটাই ছিল বড় খরচ।
     */
    public Set<LocalDate> closedDays(LocalDate from, LocalDate to) {
        Set<LocalDate> closed = new HashSet<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            if (properties.getWeeklyOffDays().contains(day.getDayOfWeek())) {
                closed.add(day);
            }
        }
        for (Holiday h : holidayRepository.findByHolidayDateBetweenOrderByHolidayDate(from, to)) {
            closed.add(h.getHolidayDate());
        }
        if (academicEventRepository != null) {
            for (AcademicEvent event : academicEventRepository.findInRangeWithSession(from, to)) {
                if (!event.isHoliday()) {
                    continue;
                }
                LocalDate start = event.getStartDate().isBefore(from) ? from : event.getStartDate();
                LocalDate end = event.getEndDate().isAfter(to) ? to : event.getEndDate();
                for (LocalDate day = start; !day.isAfter(end); day = day.plusDays(1)) {
                    closed.add(day);
                }
            }
        }
        return closed;
    }

    /** [from, to] সময়ে সাপ্তাহিক ছুটি, Admin-এর দেওয়া ছুটি ও ক্যালেন্ডারের ছুটির ইভেন্ট বাদ দিয়ে কত দিন কর্মদিবস। */
    public long workingDays(LocalDate from, LocalDate to) {
        Set<LocalDate> holidays = new HashSet<>();
        for (Holiday h : holidayRepository.findByHolidayDateBetweenOrderByHolidayDate(from, to)) {
            holidays.add(h.getHolidayDate());
        }
        if (academicEventRepository != null) {
            for (AcademicEvent event : academicEventRepository.findInRangeWithSession(from, to)) {
                if (event.isHoliday()) {
                    LocalDate start = event.getStartDate().isBefore(from) ? from : event.getStartDate();
                    LocalDate end = event.getEndDate().isAfter(to) ? to : event.getEndDate();
                    for (LocalDate d = start; !d.isAfter(end); d = d.plusDays(1)) {
                        holidays.add(d);
                    }
                }
            }
        }
        long count = 0;
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            boolean weeklyOff = properties.getWeeklyOffDays().contains(day.getDayOfWeek());
            if (!weeklyOff && !holidays.contains(day)) {
                count++;
            }
        }
        return count;
    }
}