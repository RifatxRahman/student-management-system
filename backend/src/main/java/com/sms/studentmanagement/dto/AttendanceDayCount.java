package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.entity.AttendanceStatus;
import java.time.LocalDate;

/** PERF-03: দিনভিত্তিক হাজিরার গণনা — এক কুয়েরিতেই সব দিন (প্রতিদিন আলাদা কুয়েরি নয়)। */
public record AttendanceDayCount(LocalDate date, AttendanceStatus status, long count) {
}
