package com.sms.studentmanagement.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** SMS ক্যাম্পেইনের অবস্থা: শিডিউল করা, পাঠানো শেষ, বাতিল বা ব্যর্থ। */
@Getter
@RequiredArgsConstructor
public enum CampaignStatus {
    SCHEDULED("নির্ধারিত"),
    SENT("প্রেরিত"),
    CANCELLED("বাতিল"),
    FAILED("ব্যর্থ");

    private final String banglaLabel;
}
