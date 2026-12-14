package com.sms.studentmanagement.service;

/**
 * PERF-01: পেমেন্টের রসিদ SMS queue-তে জমা হয়েছে। payment transaction commit হলে
 * (async থ্রেডে) এই id-র বার্তাটা পাঠানো হয় — তখন DB lock বা connection ধরে থাকে না।
 */
public record PaymentReceiptQueued(Long notificationId) {
}
