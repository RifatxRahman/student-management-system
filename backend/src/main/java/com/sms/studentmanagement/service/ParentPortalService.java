package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.ParentPortalDtos.PortalAttendanceDay;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildAttendanceBrief;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildAttendanceResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildFeesResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildResultsResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildSummary;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalGuardianProfile;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalInvoiceItem;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalMeResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalNoticeItem;
import com.sms.studentmanagement.dto.StudentPortalDtos.ExamRoutineItem;
import com.sms.studentmanagement.dto.StudentResultDtos.StudentResultSummary;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Attendance;
import com.sms.studentmanagement.entity.AttendanceStatus;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.entity.InvoiceStatus;
import com.sms.studentmanagement.entity.ScrollingNotice;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.AttendanceRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.GuardianRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.ScrollingNoticeRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.util.DhakaTime;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ParentPortalService {

    private final GuardianRepository guardianRepository;
    private final StudentGuardianRepository studentGuardianRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AcademicSessionRepository sessionRepository;
    private final AttendanceRepository attendanceRepository;
    private final InvoiceRepository invoiceRepository;
    private final StudentResultService studentResultService;
    private final ScrollingNoticeRepository scrollingNoticeRepository;
    private final ExamRoutineService examRoutineService;

    @Transactional(readOnly = true)
    public PortalMeResponse getMe(Long userId) {
        Guardian guardian = requireGuardianForUser(userId);
        List<StudentGuardian> links = studentGuardianRepository.findAllForGuardian(guardian.getId());

        List<Long> studentIds = links.stream()
                .map(sg -> sg.getStudent().getId())
                .toList();

        Long activeSessionId = sessionRepository.findByActiveTrue()
                .map(AcademicSession::getId)
                .orElse(null);

        Map<Long, Enrollment> enrollmentByStudent = new HashMap<>();
        if (activeSessionId != null && !studentIds.isEmpty()) {
            for (Enrollment e : enrollmentRepository.findForStudents(
                    studentIds, activeSessionId, EnrollmentStatus.ACTIVE)) {
                enrollmentByStudent.putIfAbsent(e.getStudent().getId(), e);
            }
        }

        Map<Long, BigDecimal> duesByStudent = new HashMap<>();
        if (!studentIds.isEmpty()) {
            for (Object[] row : invoiceRepository.sumUnpaidDuesByStudentIds(studentIds)) {
                duesByStudent.put((Long) row[0], (BigDecimal) row[1]);
            }
        }

        LocalDate today = DhakaTime.today();
        YearMonth currentMonth = YearMonth.from(today);
        LocalDate from = currentMonth.atDay(1);
        LocalDate to = currentMonth.atEndOfMonth();

        List<PortalChildSummary> children = new ArrayList<>();
        for (StudentGuardian link : links) {
            Student s = link.getStudent();
            Enrollment en = enrollmentByStudent.get(s.getId());

            PortalChildAttendanceBrief monthBrief = new PortalChildAttendanceBrief(0, 0, 0, 0, 0);
            if (en != null) {
                List<Attendance> rows = attendanceRepository.findByEnrollmentAndRange(en.getId(), from, to);
                monthBrief = summarizeBrief(rows);
            }

            children.add(new PortalChildSummary(
                    s.getId(),
                    s.getStudentCode(),
                    s.getFullName(),
                    s.getFullNameEn(),
                    link.getRelation(),
                    link.isPrimaryContact(),
                    link.isEmergencyContact(),
                    en == null ? null : en.getSession().getName(),
                    en == null ? null : en.getSchoolClass().getName(),
                    en == null ? null : en.getSection().getName(),
                    en == null ? null : en.getRollNumber(),
                    duesByStudent.getOrDefault(s.getId(), BigDecimal.ZERO),
                    monthBrief));
        }

        List<PortalNoticeItem> notices = scrollingNoticeRepository.findActiveNotices(today).stream()
                .map(this::toNoticeItem)
                .toList();

        return new PortalMeResponse(
                new PortalGuardianProfile(
                        guardian.getId(),
                        guardian.getFullName(),
                        guardian.getFullNameEn(),
                        guardian.getPhone(),
                        guardian.getAltPhone(),
                        guardian.getEmail(),
                        guardian.getAddress()),
                children,
                notices);
    }

    @Transactional(readOnly = true)
    public PortalChildAttendanceResponse getChildAttendance(Long userId, Long studentId, String monthParam) {
        Student student = requireLinkedStudent(userId, studentId);

        YearMonth ym;
        try {
            ym = (monthParam == null || monthParam.isBlank())
                    ? YearMonth.from(DhakaTime.today())
                    : YearMonth.parse(monthParam.trim());
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "সঠিক মাস দিন (YYYY-MM)");
        }

        Long activeSessionId = sessionRepository.findByActiveTrue()
                .map(AcademicSession::getId)
                .orElse(null);
        List<Enrollment> active = activeSessionId == null
                ? List.of()
                : enrollmentRepository.findForStudents(
                        List.of(studentId), activeSessionId, EnrollmentStatus.ACTIVE);
        if (active.isEmpty()) {
            return new PortalChildAttendanceResponse(
                    studentId, student.getFullName(), ym.toString(), 0, 0, 0, 0, 0, 0.0, List.of());
        }

        Enrollment en = active.get(0);
        List<Attendance> rows = attendanceRepository.findByEnrollmentAndRange(
                en.getId(), ym.atDay(1), ym.atEndOfMonth());
        PortalChildAttendanceBrief brief = summarizeBrief(rows);
        double pct = brief.total() == 0
                ? 0.0
                : Math.round(((brief.present() + brief.late()) * 1000.0) / brief.total()) / 10.0;

        List<PortalAttendanceDay> days = rows.stream()
                .map(a -> new PortalAttendanceDay(a.getAttendanceDate(), a.getStatus(), a.getRemark()))
                .toList();

        return new PortalChildAttendanceResponse(
                studentId,
                student.getFullName(),
                ym.toString(),
                brief.present(),
                brief.absent(),
                brief.late(),
                brief.leave(),
                brief.total(),
                pct,
                days);
    }

    @Transactional(readOnly = true)
    public PortalChildResultsResponse getChildResults(Long userId, Long studentId) {
        Student student = requireLinkedStudent(userId, studentId);
        List<StudentResultSummary> results = studentResultService.history(studentId);
        return new PortalChildResultsResponse(studentId, student.getFullName(), results);
    }

    @Transactional(readOnly = true)
    public PortalChildFeesResponse getChildFees(Long userId, Long studentId) {
        Student student = requireLinkedStudent(userId, studentId);
        List<Invoice> invoices = invoiceRepository.findByStudentId(studentId);

        BigDecimal totalDue = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        List<PortalInvoiceItem> items = new ArrayList<>();
        for (Invoice inv : invoices) {
            if (inv.getStatus() != InvoiceStatus.CANCELLED) {
                totalDue = totalDue.add(inv.getDueAmount());
                totalPaid = totalPaid.add(inv.getPaidAmount());
            }
            items.add(new PortalInvoiceItem(
                    inv.getId(),
                    inv.getInvoiceNumber(),
                    inv.getTitle(),
                    inv.getBillingMonth(),
                    inv.getIssueDate(),
                    inv.getDueDate(),
                    inv.getNetAmount(),
                    inv.getPaidAmount(),
                    inv.getDueAmount(),
                    inv.getStatus().name()));
        }

        return new PortalChildFeesResponse(studentId, student.getFullName(), totalDue, totalPaid, items);
    }

    @Transactional(readOnly = true)
    public List<ExamRoutineItem> getChildExamRoutine(Long userId, Long studentId) {
        Student student = requireLinkedStudent(userId, studentId);
        Long activeSessionId = sessionRepository.findByActiveTrue()
                .map(AcademicSession::getId)
                .orElse(null);
        if (activeSessionId == null) {
            return List.of();
        }
        List<Enrollment> active = enrollmentRepository.findForStudents(
                List.of(student.getId()), activeSessionId, EnrollmentStatus.ACTIVE);
        if (active.isEmpty()) {
            return List.of();
        }
        Enrollment en = active.get(0);
        return examRoutineService.forClass(activeSessionId, en.getSchoolClass().getId());
    }

    private Guardian requireGuardianForUser(Long userId) {
        return guardianRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("অভিভাবক প্রোফাইল পাওয়া যায়নি"));
    }

    private Student requireLinkedStudent(Long userId, Long studentId) {
        Guardian guardian = requireGuardianForUser(userId);
        List<StudentGuardian> links = studentGuardianRepository.findAllForGuardian(guardian.getId());
        for (StudentGuardian link : links) {
            if (link.getStudent().getId().equals(studentId)) {
                return link.getStudent();
            }
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "এই শিক্ষার্থীর তথ্য দেখার অনুমতি নেই");
    }

    private PortalChildAttendanceBrief summarizeBrief(List<Attendance> rows) {
        int present = 0;
        int absent = 0;
        int late = 0;
        int leave = 0;
        for (Attendance a : rows) {
            if (a.getStatus() == AttendanceStatus.PRESENT) {
                present++;
            } else if (a.getStatus() == AttendanceStatus.ABSENT) {
                absent++;
            } else if (a.getStatus() == AttendanceStatus.LATE) {
                late++;
            } else if (a.getStatus() == AttendanceStatus.LEAVE) {
                leave++;
            }
        }
        return new PortalChildAttendanceBrief(present, absent, late, leave, rows.size());
    }

    private PortalNoticeItem toNoticeItem(ScrollingNotice n) {
        return new PortalNoticeItem(
                n.getId(),
                n.getTitle(),
                n.getPriority(),
                n.getExpiresAt(),
                n.getCreatedAt());
    }
}
