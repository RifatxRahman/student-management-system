package com.sms.studentmanagement.service;

import com.sms.studentmanagement.config.InstitutionProperties;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListStudentRow;
import com.sms.studentmanagement.dto.FeeCollectionDtos.DueListSmsRequest;
import com.sms.studentmanagement.dto.FeeCollectionDtos.DueListSmsResponse;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.entity.NotificationLog;
import com.sms.studentmanagement.entity.NotificationStatus;
import com.sms.studentmanagement.entity.NotificationType;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.NotificationLogRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.util.SmsCalculator;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * বকেয়া তালিকার (Due List) শিক্ষার্থীদের অভিভাবককে SMS রিমাইন্ডার পাঠায়।
 * প্রতিটি বার্তা notification_logs-এ FEE_DUE হিসেবে থাকে, তাই ইতিহাসে দেখা যায়।
 */
@Service
@RequiredArgsConstructor
public class DueListSmsService {

    private static final Logger log = LoggerFactory.getLogger(DueListSmsService.class);
    private static final int MAX_MESSAGE_LENGTH = 500;

    private final DocumentPrintService printService;
    private final StudentRepository studentRepository;
    private final StudentGuardianRepository studentGuardianRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final SmsSender smsSender;
    private final AuditService auditService;
    private final InstitutionProperties institutionProperties;

    @Transactional
    public DueListSmsResponse sendDueReminders(DueListSmsRequest request) {
        String template = request.message() == null ? "" : request.message().trim();
        if (template.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "এসএমএস-এর লেখা আবশ্যক।");
        }
        if (template.length() > MAX_MESSAGE_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "এসএমএস-এর লেখা " + MAX_MESSAGE_LENGTH + " অক্ষরের বেশি হতে পারে না।");
        }

        // onlyWithDue=true: যাদের বকেয়া আছে শুধু তাদের তালিকা
        DueListResponse due = printService.getDueList(
                request.sessionId(), request.classId(), request.sectionId(), request.year(), true, null, null);

        String schoolName = institutionProperties.getName();
        LocalDate today = LocalDate.now();
        String dateText = today.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

        int total = 0;
        int sent = 0;
        int failed = 0;
        int skipped = 0;

        List<DueListStudentRow> rows = due.rows();
        for (int i = 0; i < rows.size(); i++) {
            DueListStudentRow row = rows.get(i);
            if (row.totalDue() == null || row.totalDue().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            total++;

            List<StudentGuardian> links = studentGuardianRepository.findAllWithGuardian(row.studentId());
            if (links.isEmpty()) {
                skipped++;
                continue;
            }
            Guardian guardian = links.get(0).getGuardian();
            if (guardian == null || guardian.getPhone() == null || guardian.getPhone().isBlank()) {
                skipped++;
                continue;
            }
            Student student = studentRepository.findById(row.studentId()).orElse(null);
            if (student == null) {
                skipped++;
                continue;
            }

            String message = template
                    .replace("{student_name}", row.studentName())
                    .replace("{class_name}", due.className())
                    .replace("{section_name}", row.sectionName() != null ? row.sectionName() : "")
                    .replace("{roll_no}", String.valueOf(row.rollNumber()))
                    .replace("{due_amount}", row.totalDue().stripTrailingZeros().toPlainString())
                    .replace("{school_name}", schoolName)
                    .replace("{date}", dateText);
            if (message.length() > MAX_MESSAGE_LENGTH) {
                message = message.substring(0, MAX_MESSAGE_LENGTH);
            }

            NotificationLog entry = new NotificationLog();
            entry.setStudent(student);
            entry.setGuardian(guardian);
            entry.setNotificationType(NotificationType.FEE_DUE);
            entry.setEventDate(today);
            entry.setPhone(guardian.getPhone());
            entry.setMessage(message);
            entry.setLanguage(SmsCalculator.isUnicode(message) ? "BN" : "EN");
            entry.setSmsParts(SmsCalculator.calculateParts(message));
            entry.setAttempts(1);

            try {
                smsSender.send(guardian.getPhone(), message);
                entry.setStatus(NotificationStatus.SENT);
                entry.setSentAt(Instant.now());
                sent++;
            } catch (RuntimeException ex) {
                log.warn("Due reminder SMS failed to {}: {}", guardian.getPhone(), ex.getMessage());
                entry.setStatus(NotificationStatus.FAILED);
                String error = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                entry.setLastError(error.length() > 250 ? error.substring(0, 250) : error);
                failed++;
            }
            notificationLogRepository.save(entry);
        }

        auditService.log("FEE_DUE_SMS_SENT", "INVOICE", null,
                due.className() + " | প্রাপক: " + total + " | সফল: " + sent
                        + " | ব্যর্থ: " + failed + " | ফোন/অভিভাবক নেই: " + skipped
                        + (smsSender.isDemo() ? " (ডেমো মোড)" : ""));

        return new DueListSmsResponse(total, sent, failed, skipped, smsSender.isDemo());
    }
}
