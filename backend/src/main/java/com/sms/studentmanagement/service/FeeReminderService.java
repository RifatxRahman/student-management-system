package com.sms.studentmanagement.service;

import com.sms.studentmanagement.config.InstitutionProperties;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListStudentRow;
import com.sms.studentmanagement.dto.FeeReminderDtos.FeeReminderRunResponse;
import com.sms.studentmanagement.dto.FeeReminderDtos.FeeReminderSettingsRequest;
import com.sms.studentmanagement.dto.FeeReminderDtos.FeeReminderSettingsResponse;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.FeeReminderSetting;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.entity.NotificationLog;
import com.sms.studentmanagement.entity.NotificationStatus;
import com.sms.studentmanagement.entity.NotificationType;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentGuardian;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.FeeReminderSettingRepository;
import com.sms.studentmanagement.repository.NotificationLogRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.util.SmsCalculator;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * বকেয়া ফি রিমাইন্ডার অটোমেটিক পাঠানো।
 * মাসের নির্দিষ্ট তারিখে (সেটিংসে বাছা) সক্রিয় সেশনের সব শ্রেণির বকেয়া শিক্ষার্থীর অভিভাবককে
 * নিজে থেকেই SMS যায়। একই শিক্ষার্থীকে একই দিনে দুইবার যায় না। প্রতিটি বার্তা
 * notification_logs-এ FEE_DUE হিসেবে থাকে, তাই ইতিহাসে দেখা যায়।
 */
@Service
@RequiredArgsConstructor
public class FeeReminderService {

    private static final Logger log = LoggerFactory.getLogger(FeeReminderService.class);

    private static final long ROW_ID = 1L;
    private static final int MAX_MESSAGE_LENGTH = 500;
    private static final ZoneId DHAKA = ZoneId.of("Asia/Dhaka");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public static final String DEFAULT_MESSAGE =
            "প্রিয় অভিভাবক, {student_name} ({class_name}, রোল {roll_no})-এর মোট বকেয়া ৳{due_amount}। "
                    + "অনুগ্রহ করে দ্রুত পরিশোধ করুন। — {school_name}";

    private final FeeReminderSettingRepository settingsRepository;
    private final DocumentPrintService printService;
    private final AcademicSessionRepository sessionRepository;
    private final SchoolClassRepository classRepository;
    private final StudentRepository studentRepository;
    private final StudentGuardianRepository studentGuardianRepository;
    private final NotificationLogRepository notificationLogRepository;
    private final SmsSender smsSender;
    private final AuditService auditService;
    private final InstitutionProperties institutionProperties;

    @Transactional(readOnly = true)
    public FeeReminderSettingsResponse get() {
        FeeReminderSetting row = loadRow();
        return new FeeReminderSettingsResponse(
                row.isEnabled(),
                parseDays(row.getSendDays()),
                row.getMessage(),
                row.getLastRunAt(),
                row.getLastRunDate(),
                row.getLastTotal(),
                row.getLastSent(),
                row.getLastFailed(),
                row.getLastSkipped(),
                row.getLastDemo(),
                smsSender.isDemo(),
                "প্রতিদিন সকাল ১০টায় (ঢাকা সময়) চেক হয়; বাছা তারিখে না মিললে কিছু যায় না।");
    }

    @Transactional
    public FeeReminderSettingsResponse update(FeeReminderSettingsRequest request) {
        FeeReminderSetting row = loadRow();
        List<Integer> days = normalizeDays(request.sendDays());
        String message = request.message().trim();
        if (message.length() > MAX_MESSAGE_LENGTH) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "এসএমএস-এর লেখা " + MAX_MESSAGE_LENGTH + " অক্ষরের বেশি হতে পারে না");
        }
        row.setEnabled(Boolean.TRUE.equals(request.enabled()));
        row.setSendDays(days.stream().map(String::valueOf).reduce((a, b) -> a + "," + b).orElse(""));
        row.setMessage(message);
        row.setUpdatedAt(Instant.now());
        settingsRepository.save(row);
        auditService.log("FEE_REMINDER_SETTINGS_UPDATED", "SYSTEM", ROW_ID,
                "enabled=" + row.isEnabled() + ", days=" + row.getSendDays());
        return get();
    }

    /** অ্যাডমিনের "এখনই চালান" বোতাম। */
    @Transactional
    public FeeReminderRunResponse runNow() {
        return sendAll(loadRow(), "হাতে চালানো");
    }

    /**
     * শিডিউলার প্রতিদিন ডাকে। চালু না থাকলে, আজ বাছা তারিখ না হলে বা আজ আর চালানো
     * হয়ে থাকলে কিছু করে না (null ফেরায়)।
     */
    @Transactional
    public FeeReminderRunResponse runScheduledIfDue() {
        FeeReminderSetting row = loadRow();
        if (!row.isEnabled()) {
            return null;
        }
        LocalDate today = LocalDate.now(DHAKA);
        if (!parseDays(row.getSendDays()).contains(today.getDayOfMonth())) {
            return null;
        }
        if (today.equals(row.getLastRunDate())) {
            return null;
        }
        return sendAll(row, "নির্ধারিত");
    }

    private FeeReminderRunResponse sendAll(FeeReminderSetting row, String trigger) {
        AcademicSession session = sessionRepository.findByActiveTrue()
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "সক্রিয় সেশন নেই"));
        List<SchoolClass> classes = classRepository.findAllByOrderByDisplayOrderAsc();
        LocalDate today = LocalDate.now(DHAKA);
        String dateText = today.format(DATE_FMT);
        String schoolName = institutionProperties.getName();
        String template = row.getMessage() == null || row.getMessage().isBlank()
                ? DEFAULT_MESSAGE : row.getMessage().trim();

        int classCount = 0;
        int total = 0;
        int sent = 0;
        int failed = 0;
        int skipped = 0;
        boolean demo = smsSender.isDemo();

        for (int c = 0; c < classes.size(); c++) {
            SchoolClass schoolClass = classes.get(c);
            if (!schoolClass.isActive()) {
                continue;
            }
            DueListResponse due = printService.getDueList(
                    session.getId(), schoolClass.getId(), null, null, true, null, null);
            List<DueListStudentRow> rows = due == null || due.rows() == null ? List.of() : due.rows();
            boolean hasDue = false;
            for (int i = 0; i < rows.size(); i++) {
                DueListStudentRow r = rows.get(i);
                if (r.totalDue() == null || r.totalDue().compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                hasDue = true;
                total++;

                // একই দিনে আগে (হাতে বা অটো) রিমাইন্ডার গেলে আবার পাঠাই না
                if (notificationLogRepository.existsByStudentIdAndNotificationTypeAndEventDate(
                        r.studentId(), NotificationType.FEE_DUE, today)) {
                    skipped++;
                    continue;
                }

                List<StudentGuardian> links = studentGuardianRepository.findAllWithGuardian(r.studentId());
                if (links.isEmpty()) {
                    skipped++;
                    continue;
                }
                Guardian guardian = links.get(0).getGuardian();
                if (guardian == null || guardian.getPhone() == null || guardian.getPhone().isBlank()) {
                    skipped++;
                    continue;
                }
                Student student = studentRepository.findById(r.studentId()).orElse(null);
                if (student == null) {
                    skipped++;
                    continue;
                }

                String message = template
                        .replace("{student_name}", r.studentName())
                        .replace("{class_name}", due.className())
                        .replace("{section_name}", r.sectionName() != null ? r.sectionName() : "")
                        .replace("{roll_no}", String.valueOf(r.rollNumber()))
                        .replace("{due_amount}", r.totalDue().stripTrailingZeros().toPlainString())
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
                    log.warn("অটো বকেয়া রিমাইন্ডার SMS ব্যর্থ ({}): {}", guardian.getPhone(), ex.getMessage());
                    entry.setStatus(NotificationStatus.FAILED);
                    String error = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                    entry.setLastError(error.length() > 250 ? error.substring(0, 250) : error);
                    failed++;
                }
                notificationLogRepository.save(entry);
            }
            if (hasDue) {
                classCount++;
            }
        }

        row.setLastRunAt(Instant.now());
        row.setLastRunDate(today);
        row.setLastTotal(total);
        row.setLastSent(sent);
        row.setLastFailed(failed);
        row.setLastSkipped(skipped);
        row.setLastDemo(demo);
        row.setUpdatedAt(Instant.now());
        settingsRepository.save(row);

        String summary = trigger + " | শ্রেণি: " + classCount + " | বকেয়া: " + total
                + " | সফল: " + sent + " | ব্যর্থ: " + failed + " | বাদ: " + skipped
                + (demo ? " (ডেমো মোড)" : "");
        auditService.log("FEE_DUE_AUTO_REMINDER_RUN", "INVOICE", null, summary);
        log.info("বকেয়া অটো রিমাইন্ডার: {}", summary);
        return new FeeReminderRunResponse(classCount, total, sent, failed, skipped, demo, summary);
    }

    private FeeReminderSetting loadRow() {
        return settingsRepository.findById(ROW_ID).orElseGet(() -> {
            FeeReminderSetting fresh = new FeeReminderSetting();
            fresh.setId(ROW_ID);
            fresh.setMessage(DEFAULT_MESSAGE);
            return fresh;
        });
    }

    private static List<Integer> normalizeDays(List<Integer> days) {
        if (days == null || days.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "অন্তত একটি তারিখ বাছুন");
        }
        TreeSet<Integer> unique = new TreeSet<>();
        for (int i = 0; i < days.size(); i++) {
            Integer day = days.get(i);
            if (day == null || day < 1 || day > 31) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "তারিখ ১ থেকে ৩১-এর মধ্যে হতে হবে");
            }
            unique.add(day);
        }
        if (unique.size() > 10) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "সর্বোচ্চ ১০টি তারিখ বাছা যায়");
        }
        return new ArrayList<>(unique);
    }

    private static List<Integer> parseDays(String csv) {
        List<Integer> result = new ArrayList<>();
        if (csv == null || csv.isBlank()) {
            return result;
        }
        String[] parts = csv.split(",");
        for (int i = 0; i < parts.length; i++) {
            try {
                int day = Integer.parseInt(parts[i].trim());
                if (day >= 1 && day <= 31 && !result.contains(day)) {
                    result.add(day);
                }
            } catch (NumberFormatException ignored) {
                // ভুল অংশ বাদ
            }
        }
        result.sort(Integer::compareTo);
        return result;
    }

}
