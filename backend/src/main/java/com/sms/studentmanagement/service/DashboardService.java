package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.AttendanceDayCount;
import com.sms.studentmanagement.dto.DashboardDtos.AttendanceTrendItem;
import com.sms.studentmanagement.dto.DashboardDtos.DashboardSummaryResponse;
import com.sms.studentmanagement.dto.DashboardDtos.MonthlyAdmissionItem;
import com.sms.studentmanagement.dto.DashboardDtos.MonthlyCollectionItem;
import com.sms.studentmanagement.dto.DashboardDtos.RecentActivity;
import com.sms.studentmanagement.dto.DashboardDtos.StatCards;
import com.sms.studentmanagement.dto.DashboardDtos.UpcomingHolidayItem;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.AttendanceStatus;
import com.sms.studentmanagement.entity.AuditLog;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.FeePayment;
import com.sms.studentmanagement.entity.Holiday;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.TeacherAssignment;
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
import com.sms.studentmanagement.security.Actor;
import com.sms.studentmanagement.util.AttendanceMath;
import com.sms.studentmanagement.util.DhakaTime;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final SchoolClassRepository schoolClassRepository;
    private final AcademicSessionRepository academicSessionRepository;
    private final AttendanceRepository attendanceRepository;
    private final HolidayRepository holidayRepository;
    private final AuditLogRepository auditLogRepository;
    private final AttendanceCalendar calendar;
    private final AttendanceAccess access;
    private final TeacherAssignmentRepository assignmentRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final FeePaymentRepository feePaymentRepository;
    private final SectionRepository sectionRepository;

    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary(Actor actor) {
        return getSummary(actor, null);
    }

    /** institutionId দিলে শুধু ওই শাখার (সেকশনের institution_id) তথ্য দেখানো হয়। */
    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary(Actor actor, Long institutionId) {
        LocalDate today = DhakaTime.today();
        LocalDate windowStart = today.minusDays(25);
        boolean teacherScope = actor != null && !actor.admin();
        boolean branchScope = !teacherScope && institutionId != null;
        List<Long> branchSectionIds = new ArrayList<>();
        if (branchScope) {
            List<Section> allSections = sectionRepository.searchOrdered(null);
            for (int i = 0; i < allSections.size(); i++) {
                Section sec = allSections.get(i);
                if (sec.getInstitution() != null && institutionId.equals(sec.getInstitution().getId())) {
                    branchSectionIds.add(sec.getId());
                }
            }
        }

        long totalStudents;
        long totalTeachers;
        long totalClasses;
        String sessionName;
        Map<LocalDate, long[]> countsByDate = new HashMap<>();
        List<AuditLog> auditList;
        Set<LocalDate> closedDays = calendar.closedDays(windowStart, today);

        if (teacherScope) {
            // শিক্ষক শুধু নিজের বরাদ্দ সেকশনের তথ্যই দেখেন
            Teacher teacher = access.activeTeacher(actor);
            java.util.Optional<AcademicSession> activeSession = academicSessionRepository.findByActiveTrue();
            sessionName = activeSession.map(AcademicSession::getName)
                    .orElse("কোনো সক্রিয় সেশন নেই");
            List<TeacherAssignment> assignments = activeSession
                    .map(s -> assignmentRepository.findAllForTeacher(teacher.getId(), s.getId()))
                    .orElse(List.of());
            LinkedHashSet<Long> sectionSet = new LinkedHashSet<>();
            for (int i = 0; i < assignments.size(); i++) {
                sectionSet.add(assignments.get(i).getSection().getId());
            }
            List<Long> mySectionIds = new ArrayList<>(sectionSet);
            totalClasses = mySectionIds.size();
            totalTeachers = 0L;
            totalStudents = (activeSession.isPresent() && !mySectionIds.isEmpty())
                    ? enrollmentRepository.countActiveInSections(
                            activeSession.get().getId(), mySectionIds, EnrollmentStatus.ACTIVE)
                    : 0L;
            List<AttendanceDayCount> scopedCounts = mySectionIds.isEmpty()
                    ? List.of()
                    : attendanceRepository.countDailyByStatusBetweenForSections(
                            windowStart, today, mySectionIds);
            for (int i = 0; i < scopedCounts.size(); i++) {
                AttendanceDayCount row = scopedCounts.get(i);
                long[] counts = countsByDate.computeIfAbsent(row.date(), k -> new long[3]);
                addStatusCount(counts, row);
            }
            auditList = auditLogRepository.findTop5ByActorUserIdOrderByCreatedAtDesc(actor.userId());
        } else if (branchScope) {
            // শাখাভিত্তিক ড্যাশবোর্ড: শুধু ওই শাখার সেকশনে ভর্তি শিক্ষার্থী, হাজিরা ও শিক্ষক
            java.util.Optional<AcademicSession> activeSession = academicSessionRepository.findByActiveTrue();
            sessionName = activeSession.map(AcademicSession::getName)
                    .orElse("কোনো সক্রিয় সেশন নেই");
            java.util.Set<Long> classIds = new java.util.HashSet<>();
            List<Section> allSections = sectionRepository.searchOrdered(null);
            for (int i = 0; i < allSections.size(); i++) {
                Section sec = allSections.get(i);
                if (sec.getInstitution() != null && institutionId.equals(sec.getInstitution().getId())) {
                    classIds.add(sec.getSchoolClass().getId());
                }
            }
            totalClasses = classIds.size();
            totalStudents = (activeSession.isPresent() && !branchSectionIds.isEmpty())
                    ? enrollmentRepository.countActiveInSections(
                            activeSession.get().getId(), branchSectionIds, EnrollmentStatus.ACTIVE)
                    : 0L;
            totalTeachers = branchSectionIds.isEmpty()
                    ? 0L
                    : assignmentRepository.countDistinctTeachersBySectionIds(branchSectionIds);
            if (!branchSectionIds.isEmpty()) {
                List<AttendanceDayCount> scopedCounts = attendanceRepository.countDailyByStatusBetweenForSections(
                        windowStart, today, branchSectionIds);
                for (int i = 0; i < scopedCounts.size(); i++) {
                    AttendanceDayCount row = scopedCounts.get(i);
                    long[] counts = countsByDate.computeIfAbsent(row.date(), k -> new long[3]);
                    addStatusCount(counts, row);
                }
            }
            auditList = auditLogRepository.findTop5ByOrderByCreatedAtDesc();
        } else {
            // PERF-03: গত ২৬ দিনের হাজিরা এক কুয়েরিতেই, প্রতিদিন আলাদা কুয়েরি নয়।
            totalStudents = studentRepository.count();
            totalTeachers = teacherRepository.count();
            totalClasses = schoolClassRepository.count();
            sessionName = academicSessionRepository.findByActiveTrue()
                    .map(AcademicSession::getName)
                    .orElse("কোনো সক্রিয় সেশন নেই");
            List<AttendanceDayCount> allCounts = attendanceRepository.countDailyByStatusBetween(windowStart, today);
            for (int i = 0; i < allCounts.size(); i++) {
                AttendanceDayCount row = allCounts.get(i);
                long[] counts = countsByDate.computeIfAbsent(row.date(), k -> new long[3]);
                addStatusCount(counts, row);
            }
            auditList = auditLogRepository.findTop5ByOrderByCreatedAtDesc();
        }

        // আজকের হাজিরা গণনা
        boolean isHoliday = closedDays.contains(today);
        long[] todayCells = countsByDate.getOrDefault(today, new long[3]);
        long todayPresent = todayCells[0];
        long todayLate = todayCells[1];
        long todayAbsent = todayCells[2];

        BigDecimal todayPercent = AttendanceMath.percentage(todayPresent, todayLate, todayAbsent);

        StatCards stats = new StatCards(
                totalStudents, totalTeachers, totalClasses, sessionName,
                todayPercent, todayPresent, todayAbsent, isHoliday);

        // ২. গত ৭টি কর্মদিবসের হাজিরার ট্রেন্ড (উপরের এক কুয়েরির ফল থেকেই)
        List<AttendanceTrendItem> trend = new ArrayList<>();
        LocalDate checkDate = today;
        int collectedDays = 0;

        while (collectedDays < 7 && !checkDate.isBefore(windowStart)) {
            if (!closedDays.contains(checkDate)) {
                long[] cells = countsByDate.getOrDefault(checkDate, new long[3]);
                BigDecimal pct = AttendanceMath.percentage(cells[0], cells[1], cells[2]);
                String dayName = checkDate.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH);

                trend.add(new AttendanceTrendItem(checkDate, dayName, cells[0], cells[2], pct));
                collectedDays++;
            }
            checkDate = checkDate.minusDays(1);
        }
        Collections.reverse(trend); // তারিখের ক্রমানুসারে সাজানো

        // ৩. সাম্প্রতিক অডিট কার্যক্রম (শেষ ৫টি; শিক্ষকের জন্য শুধু নিজের)
        List<RecentActivity> activities = new ArrayList<>();
        for (int i = 0; i < auditList.size(); i++) {
            AuditLog a = auditList.get(i);
            activities.add(new RecentActivity(
                    a.getId(), a.getAction(), a.getEntityType(),
                    a.getDetails(), a.getActorUserId() != null ? String.valueOf(a.getActorUserId()) : "System",
                    a.getCreatedAt()));
        }

        // ৪. আসন্ন ছুটি (আগামী ৫টি)
        List<Holiday> holidayList = holidayRepository.findTop5ByHolidayDateGreaterThanEqualOrderByHolidayDateAsc(today);
        List<UpcomingHolidayItem> upcoming = new ArrayList<>();
        for (int i = 0; i < holidayList.size(); i++) {
            Holiday h = holidayList.get(i);
            upcoming.add(new UpcomingHolidayItem(h.getId(), h.getHolidayDate(), h.getName()));
        }

        // ৫. শেষ ৬ মাসের ভর্তি ও ফি আদায়ের ধারা (শিক্ষকের ড্যাশবোর্ডে দেখানো হয় না)
        List<MonthlyAdmissionItem> admissionTrend = new ArrayList<>();
        List<MonthlyCollectionItem> collectionTrend = new ArrayList<>();
        if (!teacherScope) {
            ZoneId dhaka = ZoneId.of("Asia/Dhaka");
            YearMonth currentMonth = YearMonth.from(today);
            YearMonth startMonth = currentMonth.minusMonths(5);
            LocalDate monthStartDate = startMonth.atDay(1);
            Instant fromInstant = monthStartDate.atStartOfDay(dhaka).toInstant();
            Instant toInstant = currentMonth.plusMonths(1).atDay(1).atStartOfDay(dhaka).toInstant();

            Map<YearMonth, Long> admissionsByMonth = new HashMap<>();
            List<Enrollment> newEnrollments = branchScope && branchSectionIds.isEmpty()
                    ? List.of()
                    : enrollmentRepository.findStartingBetween(
                            monthStartDate, currentMonth.atEndOfMonth());
            for (int i = 0; i < newEnrollments.size(); i++) {
                Enrollment e = newEnrollments.get(i);
                if (branchScope && (e.getSection() == null
                        || !branchSectionIds.contains(e.getSection().getId()))) {
                    continue;
                }
                if (e.getStartDate() != null) {
                    admissionsByMonth.merge(YearMonth.from(e.getStartDate()), 1L, Long::sum);
                }
            }

            Map<YearMonth, BigDecimal> collectedByMonth = new HashMap<>();
            List<FeePayment> payments = branchScope && branchSectionIds.isEmpty()
                    ? List.of()
                    : feePaymentRepository.findActiveByPaymentDateRange(fromInstant, toInstant);
            for (int i = 0; i < payments.size(); i++) {
                FeePayment p = payments.get(i);
                if (branchScope && (p.getInvoice() == null || p.getInvoice().getSection() == null
                        || !branchSectionIds.contains(p.getInvoice().getSection().getId()))) {
                    continue;
                }
                YearMonth month = YearMonth.from(p.getPaymentDate().atZone(dhaka));
                collectedByMonth.merge(month, p.getAmount(), BigDecimal::add);
            }

            for (YearMonth month = startMonth; !month.isAfter(currentMonth); month = month.plusMonths(1)) {
                admissionTrend.add(new MonthlyAdmissionItem(
                        month.toString(), admissionsByMonth.getOrDefault(month, 0L)));
                BigDecimal amount = collectedByMonth.getOrDefault(month, BigDecimal.ZERO)
                        .setScale(2, RoundingMode.HALF_UP);
                collectionTrend.add(new MonthlyCollectionItem(month.toString(), amount));
            }
        }

        return new DashboardSummaryResponse(
                stats, trend, activities, upcoming, admissionTrend, collectionTrend);
    }

    private static void addStatusCount(long[] counts, AttendanceDayCount row) {
        if (row.status() == AttendanceStatus.PRESENT) {
            counts[0] += row.count();
        } else if (row.status() == AttendanceStatus.LATE) {
            counts[1] += row.count();
        } else if (row.status() == AttendanceStatus.ABSENT) {
            counts[2] += row.count();
        }
    }
}
