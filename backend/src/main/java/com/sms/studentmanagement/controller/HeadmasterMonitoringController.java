package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Attendance;
import com.sms.studentmanagement.entity.AttendanceStatus;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Exam;
import com.sms.studentmanagement.entity.Institution;
import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.entity.LeaveStatus;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Teacher;
import com.sms.studentmanagement.entity.TeacherAttendance;
import com.sms.studentmanagement.entity.TeacherAttendanceStatus;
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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/monitoring")
@RequiredArgsConstructor
public class HeadmasterMonitoringController {

    private final AcademicSessionRepository sessionRepository;
    private final SectionRepository sectionRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AttendanceRepository attendanceRepository;
    private final TeacherRepository teacherRepository;
    private final TeacherAttendanceRepository teacherAttendanceRepository;
    private final LeaveApplicationRepository leaveRepository;
    private final ExamRepository examRepository;
    private final InvoiceRepository invoiceRepository;
    private final InstitutionRepository institutionRepository;

    public record TeacherTodaySummary(
            int totalActive,
            int present,
            int absent,
            int late,
            int onLeave,
            int notMarked) {
    }

    public record SectionAttendanceToday(
            Long sectionId,
            String className,
            String sectionName,
            int totalEnrolled,
            int present,
            int late,
            int absent,
            boolean marked,
            BigDecimal percentage) {
    }

    public record ExamStatusItem(
            Long id,
            String name,
            String className,
            String status,
            boolean locked) {
    }

    public record BranchComparison(
            Long institutionId,
            String institutionName,
            String institutionCode,
            int activeSections,
            int totalStudents,
            int markedSections,
            BigDecimal todayAttendancePercent,
            BigDecimal dueAmount) {
    }

    public record HeadmasterMonitoringResponse(
            LocalDate date,
            String activeSessionName,
            TeacherTodaySummary teacherSummary,
            int pendingLeaveApplications,
            BigDecimal totalUnpaidDues,
            List<SectionAttendanceToday> sectionAttendances,
            List<ExamStatusItem> recentExams,
            List<BranchComparison> branchComparison) {
    }

    @GetMapping
    @Transactional(readOnly = true)
    public HeadmasterMonitoringResponse overview() {
        LocalDate today = LocalDate.now();

        List<Teacher> activeTeachers = teacherRepository.findAll().stream()
                .filter(Teacher::isActive)
                .toList();
        Map<Long, TeacherAttendance> teacherAttMap = new HashMap<>();
        for (TeacherAttendance ta : teacherAttendanceRepository.findByAttendanceDateWithTeacher(today)) {
            teacherAttMap.put(ta.getTeacher().getId(), ta);
        }

        int tPresent = 0;
        int tAbsent = 0;
        int tLate = 0;
        int tLeave = 0;
        int tNotMarked = 0;
        for (Teacher t : activeTeachers) {
            TeacherAttendance ta = teacherAttMap.get(t.getId());
            if (ta == null) {
                tNotMarked++;
            } else if (ta.getStatus() == TeacherAttendanceStatus.PRESENT) {
                tPresent++;
            } else if (ta.getStatus() == TeacherAttendanceStatus.LATE || ta.getStatus() == TeacherAttendanceStatus.HALF_DAY) {
                tLate++;
            } else if (ta.getStatus() == TeacherAttendanceStatus.LEAVE) {
                tLeave++;
            } else if (ta.getStatus() == TeacherAttendanceStatus.ABSENT) {
                tAbsent++;
            } else {
                tNotMarked++;
            }
        }
        TeacherTodaySummary teacherSummary = new TeacherTodaySummary(
                activeTeachers.size(), tPresent, tAbsent, tLate, tLeave, tNotMarked);

        AcademicSession activeSession = sessionRepository.findAll().stream()
                .filter(AcademicSession::isActive)
                .findFirst()
                .orElse(null);

        List<SectionAttendanceToday> sectionRows = new ArrayList<>();
        List<Section> sections = sectionRepository.findAll().stream()
                .filter(Section::isActive)
                .toList();
        if (activeSession != null) {
            for (Section sec : sections) {
                List<Enrollment> enrollments = enrollmentRepository.findBySessionIdAndSectionIdAndStatus(
                        activeSession.getId(), sec.getId(), EnrollmentStatus.ACTIVE);
                if (enrollments.isEmpty()) {
                    continue;
                }
                List<Attendance> markedList = attendanceRepository.findForSectionOnDate(sec.getId(), today);
                int present = 0;
                int late = 0;
                int absent = 0;
                for (Attendance a : markedList) {
                    if (a.getStatus() == AttendanceStatus.PRESENT) {
                        present++;
                    } else if (a.getStatus() == AttendanceStatus.LATE) {
                        late++;
                    } else if (a.getStatus() == AttendanceStatus.ABSENT) {
                        absent++;
                    }
                }
                boolean isMarked = !markedList.isEmpty();
                BigDecimal pct = BigDecimal.ZERO;
                if (isMarked && !enrollments.isEmpty()) {
                    pct = BigDecimal.valueOf((present + late) * 100.0 / enrollments.size())
                            .setScale(1, RoundingMode.HALF_UP);
                }
                sectionRows.add(new SectionAttendanceToday(
                        sec.getId(),
                        sec.getSchoolClass().getName(),
                        sec.getName(),
                        enrollments.size(),
                        present,
                        late,
                        absent,
                        isMarked,
                        pct));
            }
        }

        int pendingLeaves = leaveRepository.findByStatusWithTeacher(LeaveStatus.PENDING).size();
        BigDecimal totalDues = invoiceRepository.sumTotalUnpaidDues();
        if (totalDues == null) {
            totalDues = BigDecimal.ZERO;
        }

        // শাখা (Institution) অনুযায়ী এক নজরে তুলনা: সেকশনগুলো institution_id দিয়ে যুক্ত
        Map<Long, SectionAttendanceToday> rowBySection = new HashMap<>();
        for (int i = 0; i < sectionRows.size(); i++) {
            rowBySection.put(sectionRows.get(i).sectionId(), sectionRows.get(i));
        }
        Map<Long, BigDecimal> duesBySection = new HashMap<>();
        List<Invoice> unpaidInvoices = invoiceRepository.findUnpaidForAging();
        for (int i = 0; i < unpaidInvoices.size(); i++) {
            Invoice inv = unpaidInvoices.get(i);
            if (inv.getSection() != null && inv.getDueAmount() != null) {
                duesBySection.merge(inv.getSection().getId(), inv.getDueAmount(), BigDecimal::add);
            }
        }
        List<BranchComparison> branchRows = new ArrayList<>();
        List<Institution> institutions = institutionRepository.findAllByOrderByDefaultInstitutionDescIdAsc();
        for (int i = 0; i < institutions.size(); i++) {
            Institution inst = institutions.get(i);
            int activeSectionCount = 0;
            int students = 0;
            int markedSections = 0;
            long presentSum = 0;
            long baseSum = 0;
            BigDecimal dues = BigDecimal.ZERO;
            for (int j = 0; j < sections.size(); j++) {
                Section sec = sections.get(j);
                if (sec.getInstitution() == null || !inst.getId().equals(sec.getInstitution().getId())) {
                    continue;
                }
                activeSectionCount++;
                SectionAttendanceToday row = rowBySection.get(sec.getId());
                if (row != null) {
                    students += row.totalEnrolled();
                    if (row.marked()) {
                        markedSections++;
                        presentSum += row.present() + row.late();
                        baseSum += row.present() + row.late() + row.absent();
                    }
                }
                dues = dues.add(duesBySection.getOrDefault(sec.getId(), BigDecimal.ZERO));
            }
            if (activeSectionCount == 0) {
                continue;
            }
            BigDecimal pct = baseSum > 0
                    ? BigDecimal.valueOf(presentSum * 100.0 / baseSum).setScale(1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            branchRows.add(new BranchComparison(
                    inst.getId(), inst.getName(), inst.getCode(), activeSectionCount,
                    students, markedSections, pct, dues.setScale(2, RoundingMode.HALF_UP)));
        }
        // কোনো শাখা (Institution) নির্ধারিত না থাকা সেকশনগুলো একটি আলাদা সারিতে দেখানো হয়
        List<Section> unassignedSections = new ArrayList<>();
        for (int j = 0; j < sections.size(); j++) {
            if (sections.get(j).getInstitution() == null) {
                unassignedSections.add(sections.get(j));
            }
        }
        if (!unassignedSections.isEmpty()) {
            int students = 0;
            int markedSections = 0;
            long presentSum = 0;
            long baseSum = 0;
            BigDecimal dues = BigDecimal.ZERO;
            for (int j = 0; j < unassignedSections.size(); j++) {
                Section sec = unassignedSections.get(j);
                SectionAttendanceToday row = rowBySection.get(sec.getId());
                if (row != null) {
                    students += row.totalEnrolled();
                    if (row.marked()) {
                        markedSections++;
                        presentSum += row.present() + row.late();
                        baseSum += row.present() + row.late() + row.absent();
                    }
                }
                dues = dues.add(duesBySection.getOrDefault(sec.getId(), BigDecimal.ZERO));
            }
            BigDecimal pct = baseSum > 0
                    ? BigDecimal.valueOf(presentSum * 100.0 / baseSum).setScale(1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            branchRows.add(new BranchComparison(
                    null, "শাখা নির্ধারিত নেই", null, unassignedSections.size(),
                    students, markedSections, pct, dues.setScale(2, RoundingMode.HALF_UP)));
        }

        List<ExamStatusItem> recentExams = examRepository.search(null, null).stream()
                .limit(6)
                .map((Exam e) -> new ExamStatusItem(
                        e.getId(),
                        e.getName(),
                        e.getSchoolClass().getName(),
                        e.getStatus().name(),
                        e.isLocked()))
                .toList();

        return new HeadmasterMonitoringResponse(
                today,
                activeSession != null ? activeSession.getName() : "কোনো সক্রিয় সেশন নেই",
                teacherSummary,
                pendingLeaves,
                totalDues,
                sectionRows,
                recentExams,
                branchRows);
    }
}
