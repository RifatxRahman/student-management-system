package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildAttendanceBrief;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalNoticeItem;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class StudentPortalDtos {

    private StudentPortalDtos() {
    }

    public record StudentPortalProfile(
            Long studentId,
            String studentCode,
            String fullName,
            String fullNameEn,
            String phone,
            String className,
            String sectionName,
            Integer rollNumber,
            String sessionName,
            String guardianName,
            String guardianPhone) {
    }

    public record StudentPortalMeResponse(
            StudentPortalProfile profile,
            PortalChildAttendanceBrief monthAttendance,
            BigDecimal outstandingDue,
            List<PortalNoticeItem> notices) {
    }

    /** পরীক্ষার রুটিনের একটি বিষয় (তারিখ, সময়সহ)। */
    public record ExamRoutineSubject(
            Long examSubjectId,
            String subjectName,
            String subjectCode,
            LocalDate examDate,
            String examTime,
            BigDecimal fullMarks,
            BigDecimal passMarks,
            boolean optional,
            int subjectOrder) {
    }

    /** একটি পরীক্ষার সম্পূর্ণ রুটিন (শ্রেণি ও সেশনসহ)। */
    public record ExamRoutineItem(
            Long examId,
            String examName,
            String examType,
            String className,
            String sessionName,
            LocalDate startDate,
            LocalDate endDate,
            List<ExamRoutineSubject> subjects) {
    }
}
