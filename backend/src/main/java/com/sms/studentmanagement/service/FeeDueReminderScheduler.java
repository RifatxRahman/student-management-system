package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.FeeReminderDtos.FeeReminderRunResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * প্রতিদিন সকাল ১০টায় (ঢাকা সময়) বকেয়া অটো রিমাইন্ডার চালানো উচিত কি না দেখে।
 * কোন তারিখে যাবে, চালু আছে কি না — সব DB সেটিংসে (SMS সেটিংস পাতা)।
 */
@Component
@RequiredArgsConstructor
public class FeeDueReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(FeeDueReminderScheduler.class);

    private final FeeReminderService feeReminderService;

    @Scheduled(cron = "${app.fee-reminder.cron:0 0 10 * * *}", zone = "Asia/Dhaka")
    public void runDaily() {
        try {
            FeeReminderRunResponse result = feeReminderService.runScheduledIfDue();
            if (result != null) {
                log.info("নির্ধারিত বকেয়া রিমাইন্ডার চলেছে: {}", result.message());
            }
        } catch (RuntimeException ex) {
            // একদিনের ব্যর্থতায় শিডিউলার থেমে যাবে না
            log.error("নির্ধারিত বকেয়া রিমাইন্ডার চলতে পারেনি", ex);
        }
    }
}
