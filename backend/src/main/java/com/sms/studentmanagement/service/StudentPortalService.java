package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.ParentPortalDtos.PortalAttendanceDay;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildAttendanceBrief;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildAttendanceResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildFeesResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalChildResultsResponse;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalInvoiceItem;
import com.sms.studentmanagement.dto.ParentPortalDtos.PortalNoticeItem;
import com.sms.studentmanagement.dto.RoutineDtos.TimetableResponse;
import com.sms.studentmanagement.dto.StudentPortalDtos.ExamRoutineItem;
import com.sms.studentmanagement.dto.StudentPortalDtos.StudentPortalMeResponse;
import com.sms.studentmanagement.dto.StudentPortalDtos.StudentPortalProfile;
import com.sms.studentmanagement.dto.StudentResultDtos.StudentResultSummary;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Attendance;
import com.sms.studentmanagement.entity.AttendanceStatus;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.entity.InvoiceStatus;
import com.sms.studentmanagement.entity.ScrollingNotice;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.entity.TimetableEntry;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.AttendanceRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.ScrollingNoticeRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.TimetableRepository;
import com.sms.studentmanagement.util.DhakaTime;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** শিক্ষার্থীর নিজের পোর্টাল: নিজের হাজিরা, ফলাফল, ফি, রুটিন ও পরীক্ষার রুটিন। */
@Service
@RequiredArgsConstructor
public class StudentPortalService {

    private final StudentRepository studentRepository;
    private final StudentGuardianRepository studentGuardianRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AcademicSessionRepository sessionRepository;
    private final AttendanceRepository attendanceRepository;
    private final InvoiceRepository invoiceRepository;
    private final StudentResultService studentResultService;
    private final ScrollingNoticeRepository scrollingNoticeRepository;
    private final TimetableRepository timetableRepository;
    private final ExamRoutineService examRoutineService;

    @Transactional(readOnly = true)
    public StudentPortalMeResponse getMe(Long userId) {
        Student student = requireStudent(userId);
        Enrollment en = activeEnrollment(student.getId());
        LocalDate today = DhakaTime.today();
        YearMonth currentMonth = YearMonth.from(today);

        PortalChildAttendanceBrief monthBrief = new PortalChildAttendanceBrief(0, 0, 0, 0, 0);
        if (en != null) {
            monthBrief = summarizeBrief(attendanceRepository.findByEnrollmentAndRange(
                    en.getId(), currentMonth.atDay(1), currentMonth.atEndOfMonth()));
        }

        BigDecimal due = BigDecimal.ZERO;
        List<Invoice> invoices = invoiceRepository.findByStudentId(student.getId());
        for (int i = 0; i < invoices.size(); i++) {
            Invoice inv = invoices.get(i);
            if (inv.getStatus() != InvoiceStatus.CANCELLED && inv.getDueAmount() != null) {
                due = due.add(inv.getDueAmount());
            }
        }

        StudentGuardian primary = null;
        List<StudentGuardian> links = studentGuardianRepository.findAllWithGuardian(student.getId());
        for (int i = 0; i < links.size(); i++) {
            if (primary == null || links.get(i).isPrimaryContact()) {
                primary = links.get(i);
            }
        }

        StudentPortalProfile profile = new StudentPortalProfile(
                student.getId(),
                student.getStudentCode(),
                student.getFullName(),
                student.getFullNameEn(),
                student.getPhone(),
                en == null ? null : en.getSchoolClass().getName(),
                en == null ? null : en.getSection().getName(),
                en == null ? null : en.getRollNumber(),
                en == null ? null : en.getSession().getName(),
                primary == null ? null : primary.getGuardian().getFullName(),
                primary == null ? null : primary.getGuardian().getPhone());

        List<PortalNoticeItem> notices = scrollingNoticeRepository.findActiveNotices(today).stream()
                .map(this::toNoticeItem)
                .toList();

        return new StudentPortalMeResponse(profile, monthBrief, due, notices);
    }

    @Transactional(readOnly = true)
    public PortalChildAttendanceResponse getAttendance(Long userId, String monthParam) {
        Student student = requireStudent(userId);
        YearMonth ym;
        try {
            ym = (monthParam == null || monthParam.isBlank())
                    ? YearMonth.from(DhakaTime.today())
                    : YearMonth.parse(monthParam.trim());
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "সঠিক মাস দিন (YYYY-MM)");
        }
        Enrollment en = activeEnrollment(student.getId());
        if (en == null) {
            return new PortalChildAttendanceResponse(
                    student.getId(), student.getFullName(), ym.toString(), 0, 0, 0, 0, 0, 0.0, List.of());
        }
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
                student.getId(), student.getFullName(), ym.toString(),
                brief.present(), brief.absent(), brief.late(), brief.leave(), brief.total(), pct, days);
    }

    @Transactional(readOnly = true)
    public PortalChildResultsResponse getResults(Long userId) {
        Student student = requireStudent(userId);
        List<StudentResultSummary> results = studentResultService.history(student.getId());
        return new PortalChildResultsResponse(student.getId(), student.getFullName(), results);
    }

    @Transactional(readOnly = true)
    public PortalChildFeesResponse getFees(Long userId) {
        Student student = requireStudent(userId);
        List<Invoice> invoices = invoiceRepository.findByStudentId(student.getId());
        BigDecimal totalDue = BigDecimal.ZERO;
        BigDecimal totalPaid = BigDecimal.ZERO;
        List<PortalInvoiceItem> items = new ArrayList<>();
        for (int i = 0; i < invoices.size(); i++) {
            Invoice inv = invoices.get(i);
            if (inv.getStatus() != InvoiceStatus.CANCELLED) {
                totalDue = totalDue.add(inv.getDueAmount());
                totalPaid = totalPaid.add(inv.getPaidAmount());
            }
            items.add(new PortalInvoiceItem(
                    inv.getId(), inv.getInvoiceNumber(), inv.getTitle(), inv.getBillingMonth(),
                    inv.getIssueDate(), inv.getDueDate(), inv.getNetAmount(), inv.getPaidAmount(),
                    inv.getDueAmount(), inv.getStatus().name()));
        }
        return new PortalChildFeesResponse(student.getId(), student.getFullName(), totalDue, totalPaid, items);
    }

    @Transactional(readOnly = true)
    public List<TimetableResponse> getRoutine(Long userId) {
        Student student = requireStudent(userId);
        Enrollment en = activeEnrollment(student.getId());
        if (en == null) {
            return List.of();
        }
        List<TimetableEntry> entries = timetableRepository.findForSection(
                en.getSession().getId(), en.getSection().getId());
        List<TimetableResponse> result = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            result.add(TimetableResponse.from(entries.get(i)));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<ExamRoutineItem> getExamRoutine(Long userId) {
        Student student = requireStudent(userId);
        Enrollment en = activeEnrollment(student.getId());
        if (en == null) {
            return List.of();
        }
        return examRoutineService.forClass(en.getSession().getId(), en.getSchoolClass().getId());
    }

    private Student requireStudent(Long userId) {
        return studentRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("শিক্ষার্থী প্রোফাইল পাওয়া যায়নি"));
    }

    private Enrollment activeEnrollment(Long studentId) {
        Long sessionId = sessionRepository.findByActiveTrue().map(AcademicSession::getId).orElse(null);
        if (sessionId == null) {
            return null;
        }
        List<Enrollment> list = enrollmentRepository.findForStudents(
                List.of(studentId), sessionId, EnrollmentStatus.ACTIVE);
        return list.isEmpty() ? null : list.get(0);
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
        return new PortalNoticeItem(n.getId(), n.getTitle(), n.getPriority(), n.getExpiresAt(), n.getCreatedAt());
    }
}
