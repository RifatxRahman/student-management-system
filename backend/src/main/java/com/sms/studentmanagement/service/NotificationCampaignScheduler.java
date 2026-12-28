package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.CampaignDtos.CampaignResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * নির্ধারিত সময় হয়েছে এমন SMS ক্যাম্পেইন খুঁজে পাঠায়। ডিফল্টভাবে প্রতি মিনিটে (ঢাকা সময়)
 * চেক করে; সময় `app.campaign.cron` দিয়ে বদলানো যায়। সময় ও তারিখ ঢাকা সময় ধরে হিসাব হয়।
 */
@Component
@RequiredArgsConstructor
public class NotificationCampaignScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationCampaignScheduler.class);

    private final NotificationCampaignService campaignService;

    @Scheduled(cron = "${app.campaign.cron:0 * * * * *}", zone = "Asia/Dhaka")
    public void runDueCampaigns() {
        List<Long> dueIds;
        try {
            dueIds = campaignService.findDueScheduledIds();
        } catch (RuntimeException ex) {
            log.error("শিডিউল করা SMS ক্যাম্পেইনের তালিকা আনা যায়নি", ex);
            return;
        }
        for (int i = 0; i < dueIds.size(); i++) {
            Long id = dueIds.get(i);
            try {
                CampaignResponse result = campaignService.executeScheduled(id);
                if (result != null) {
                    log.info("শিডিউল করা SMS ক্যাম্পেইন পাঠানো হয়েছে: id={}, প্রাপক={}, সফল={}, ব্যর্থ={}",
                            id, result.totalRecipients(), result.sentCount(), result.failedCount());
                }
            } catch (RuntimeException ex) {
                log.error("শিডিউল করা SMS ক্যাম্পেইন পাঠাতে ব্যর্থ: id={}", id, ex);
                try {
                    campaignService.markScheduledFailed(id,
                            ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage());
                } catch (RuntimeException markEx) {
                    // পরের মিনিটে আবার চেষ্টা হবে; শিডিউলার যেন না থামে
                    log.error("ব্যর্থ ক্যাম্পেইনের অবস্থা সেভ করা যায়নি: id={}", id, markEx);
                }
            }
        }
    }
}
