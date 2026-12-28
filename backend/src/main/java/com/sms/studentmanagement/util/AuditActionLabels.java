package com.sms.studentmanagement.util;

import java.util.Map;

/**
 * Audit log-এর action কোডের বাংলা নাম। UI-তে ও CSV-তে একই নাম দেখাতে ব্যবহার হয়।
 * নতুন action যোগ হলে এখানেও নাম দিতে হবে; নাম না থাকলে কোডটাই দেখায়।
 */
public final class AuditActionLabels {

    private static final Map<String, String> LABELS = Map.ofEntries(
            // Authentication & Security
            Map.entry("AUTH_LOGIN_SUCCESS", "লগইন সফল"),
            Map.entry("AUTH_LOGIN_FAILED", "লগইন ব্যর্থ"),
            Map.entry("AUTH_ACCOUNT_LOCKED", "অ্যাকাউন্ট সাময়িক লক"),
            Map.entry("AUTH_LOGOUT", "লগআউট"),
            Map.entry("AUTH_PASSWORD_CHANGED", "পাসওয়ার্ড বদল"),
            Map.entry("AUTH_PASSWORD_CHANGE_FAILED", "পাসওয়ার্ড বদল ব্যর্থ"),
            Map.entry("AUTH_PASSWORD_RESET_REQUESTED", "পাসওয়ার্ড রিসেট কোড অনুরোধ"),
            Map.entry("AUTH_PASSWORD_RESET_SUCCESS", "পাসওয়ার্ড রিসেট (SMS কোড)"),
            Map.entry("AUTH_PASSWORD_RESET_FAILED", "পাসওয়ার্ড রিসেট ব্যর্থ"),
            Map.entry("SECURITY_TOKEN_THEFT_DETECTED", "টোকেন চুরির সন্দেহ শনাক্ত"),

            // RBAC & Users
            Map.entry("ADMIN_ACTION", "অ্যাডমিন কাজ"),
            Map.entry("ADMIN_USER_ACTION", "ইউজার প্রশাসন"),
            Map.entry("RBAC_USER_OVERRIDE", "ইউজার পারমিশন ওভাররাইড"),
            Map.entry("RBAC_ROLE_MATRIX_UPDATE", "রোল পারমিশন ম্যাট্রিক্স আপডেট"),
            Map.entry("ROLE_PERMISSIONS_UPDATED", "রোল পারমিশন বদল"),
            Map.entry("USER_PERMISSIONS_OVERRIDDEN", "কাস্টম পারমিশন ওভাররাইড"),
            Map.entry("USER_CREATED", "ইউজার তৈরি"),
            Map.entry("USER_PASSWORD_RESET", "ইউজার পাসওয়ার্ড রিসেট"),
            Map.entry("USER_PHONE_UPDATED", "ইউজার মোবাইল নম্বর বদল"),

            // Students & Guardians
            Map.entry("STUDENT_CREATED", "শিক্ষার্থী তৈরি"),
            Map.entry("STUDENT_UPDATED", "শিক্ষার্থীর তথ্য সম্পাদনা"),
            Map.entry("STUDENT_STATUS_CHANGED", "শিক্ষার্থীর অবস্থা বদল"),
            Map.entry("STUDENT_DELETED", "শিক্ষার্থী মোছা"),
            Map.entry("STUDENT_RESTORED", "শিক্ষার্থী ফিরিয়ে আনা"),
            Map.entry("STUDENT_PHOTO_CHANGED", "শিক্ষার্থীর ছবি বদল"),
            Map.entry("STUDENT_PHOTO_REMOVED", "শিক্ষার্থীর ছবি সরানো"),
            Map.entry("STUDENT_BULK_IMPORTED", "শিক্ষার্থী বাল্ক ইমপোর্ট"),
            Map.entry("STUDENTS_EXPORTED", "শিক্ষার্থী তালিকা এক্সপোর্ট"),
            Map.entry("STUDENT_WAIVER_SET", "শিক্ষার্থীর ফি মাফ"),
            Map.entry("STUDENT_WAIVER_DELETED", "শিক্ষার্থীর ফি মাফ মোছা"),
            Map.entry("ENROLLED", "ভর্তি"),
            Map.entry("TRANSFERRED", "বদলি"),
            Map.entry("WITHDRAWN", "ছাড়পত্র"),
            Map.entry("GUARDIAN_CREATED", "অভিভাবক তৈরি"),
            Map.entry("GUARDIAN_UPDATED", "অভিভাবকের তথ্য সম্পাদনা"),
            Map.entry("GUARDIAN_LINKED", "অভিভাবক যুক্ত"),
            Map.entry("GUARDIAN_UNLINKED", "অভিভাবক সরানো"),
            Map.entry("PRIMARY_GUARDIAN_CHANGED", "প্রধান অভিভাবক বদল"),
            Map.entry("GUARDIAN_PORTAL_CREATED", "অভিভাবক পোর্টাল অ্যাকাউন্ট তৈরি"),
            Map.entry("GUARDIAN_PORTAL_PASSWORD_RESET", "অভিভাবক পোর্টাল পাসওয়ার্ড রিসেট"),
            Map.entry("GUARDIAN_PORTAL_STATUS_CHANGED", "অভিভাবক পোর্টাল অবস্থা বদল"),
            Map.entry("STUDENT_PORTAL_CREATED", "শিক্ষার্থী পোর্টাল অ্যাকাউন্ট তৈরি"),
            Map.entry("STUDENT_PORTAL_PASSWORD_RESET", "শিক্ষার্থী পোর্টাল পাসওয়ার্ড রিসেট"),
            Map.entry("STUDENT_PORTAL_STATUS_CHANGED", "শিক্ষার্থী পোর্টাল অবস্থা বদল"),
            Map.entry("GUARDIAN_SMS_QUEUED", "অভিভাবককে এসএমএস পাঠানো"),
            Map.entry("LEAVE_APPLIED", "ছুটির আবেদন"),
            Map.entry("LEAVE_APPROVED", "ছুটি অনুমোদন"),
            Map.entry("LEAVE_REJECTED", "ছুটি প্রত্যাখ্যান"),
            Map.entry("LEAVE_CANCELLED", "ছুটির আবেদন বাতিল"),

            // Teachers & Attendance
            Map.entry("TEACHER_CREATED", "শিক্ষক তৈরি"),
            Map.entry("TEACHER_UPDATED", "শিক্ষকের তথ্য সম্পাদনা"),
            Map.entry("TEACHER_ACTIVATED", "শিক্ষক সক্রিয়"),
            Map.entry("TEACHER_DEACTIVATED", "শিক্ষক নিষ্ক্রিয়"),
            Map.entry("TEACHER_PHOTO_CHANGED", "শিক্ষকের ছবি বদল"),
            Map.entry("TEACHER_PHOTO_REMOVED", "শিক্ষকের ছবি সরানো"),
            Map.entry("ASSIGNMENT_ADDED", "বিষয় বরাদ্দ"),
            Map.entry("ASSIGNMENT_REMOVED", "বরাদ্দ সরানো"),
            Map.entry("ATTENDANCE_MARKED", "হাজিরা নেওয়া"),
            Map.entry("ATTENDANCE_CORRECTED", "হাজিরা সংশোধন"),
            Map.entry("ATTENDANCE_FINALIZED", "হাজিরা চূড়ান্ত"),
            Map.entry("TEACHER_ATTENDANCE_SAVED", "শিক্ষক হাজিরা সংরক্ষণ"),
            Map.entry("HOLIDAY_ADDED", "ছুটি যোগ"),
            Map.entry("HOLIDAY_REMOVED", "ছুটি মোছা"),

            // Exams, Marks & Results
            Map.entry("EXAM_CREATED", "পরীক্ষা তৈরি"),
            Map.entry("EXAM_UPDATED", "পরীক্ষা সম্পাদনা"),
            Map.entry("EXAM_DELETED", "পরীক্ষা মোছা"),
            Map.entry("EXAM_LOCKED", "পরীক্ষা লক"),
            Map.entry("EXAM_UNLOCKED", "পরীক্ষা আনলক"),
            Map.entry("EXAM_PUBLISHED", "ফলাফল প্রকাশ"),
            Map.entry("EXAM_SUBJECT_ADDED", "পরীক্ষায় বিষয় যোগ"),
            Map.entry("EXAM_SUBJECT_UPDATED", "পরীক্ষার বিষয় সম্পাদনা"),
            Map.entry("EXAM_SUBJECT_REMOVED", "পরীক্ষার বিষয় সরানো"),
            Map.entry("EXAM_SUBJECT_ORDER_UPDATED", "পরীক্ষার বিষয়ের ক্রম বদল"),
            Map.entry("GRADE_SCALE_CHANGED", "গ্রেড স্কেল বদল"),
            Map.entry("MARKS_SAVED", "নম্বর সংরক্ষণ"),
            Map.entry("MARKS_SUBMITTED", "নম্বর জমা"),
            Map.entry("MARKS_REOPENED", "নম্বর এন্ট্রি আবার খোলা"),
            Map.entry("MARKS_CORRECTED", "নম্বর সংশোধন"),
            Map.entry("RESULT_RECALCULATED", "ফলাফল পুনরায় হিসাব"),

            // Finance & Accounts
            Map.entry("FEE_HEAD_CREATED", "ফি খাত তৈরি"),
            Map.entry("FEE_HEAD_UPDATED", "ফি খাত সম্পাদনা"),
            Map.entry("FEE_HEAD_DELETED", "ফি খাত মোছা"),
            Map.entry("FEE_STRUCTURE_CREATED", "ফি স্ট্রাকচার তৈরি"),
            Map.entry("FEE_STRUCTURE_UPDATED", "ফি স্ট্রাকচার সম্পাদনা"),
            Map.entry("FEE_STRUCTURE_DELETED", "ফি স্ট্রাকচার মোছা"),
            Map.entry("FEE_STRUCTURE_COPIED", "ফি স্ট্রাকচার কপি"),
            Map.entry("INVOICE_GENERATED", "ইনভয়েস তৈরি"),
            Map.entry("INVOICES_BULK_GENERATED", "একসাথে ইনভয়েস তৈরি"),
            Map.entry("INVOICES_EXPORTED", "ইনভয়েস এক্সপোর্ট"),
            Map.entry("CUSTOM_INVOICE_CREATED", "কাস্টম ইনভয়েস তৈরি"),
            Map.entry("FEE_PAYMENT_COLLECTED", "ফি আদায়"),
            Map.entry("FEE_FINE_APPLIED", "জরিমানা যোগ"),
            Map.entry("FEE_PAYMENT_CANCELLED", "ফি রসিদ বাতিল/রিফান্ড"),
            Map.entry("EXPENSE_CATEGORY_CREATED", "ব্যয় খাত তৈরি"),
            Map.entry("EXPENSE_CATEGORY_UPDATED", "ব্যয় খাত সম্পাদনা"),
            Map.entry("EXPENSE_CATEGORY_DELETED", "ব্যয় খাত মোছা"),
            Map.entry("EXPENSE_RECORDED", "ব্যয় এন্ট্রি"),
            Map.entry("EXPENSE_CREATED", "ব্যয় এন্ট্রি"),
            Map.entry("EXPENSE_UPDATED", "ব্যয় সম্পাদনা"),
            Map.entry("EXPENSE_DELETED", "ব্যয় মোছা"),
            Map.entry("PAYMENT_INTENT_CREATED", "অনলাইন পেমেন্ট শুরু"),
            Map.entry("ONLINE_PAYMENT_SETTLED", "অনলাইন পেমেন্ট নিষ্পত্তি"),

            // Notifications & Notices
            Map.entry("NOTIFICATION_DISPATCHED", "বার্তা পাঠানো"),
            Map.entry("NOTIFICATION_RETRY", "বার্তা আবার চেষ্টা"),
            Map.entry("NOTIFICATION_CAMPAIGN_SENT", "ক্যাম্পেইন প্রেরণ"),
            Map.entry("NOTIFICATION_CAMPAIGN_SCHEDULED", "ক্যাম্পেইন শিডিউল"),
            Map.entry("NOTIFICATION_CAMPAIGN_CANCELLED", "ক্যাম্পেইন বাতিল"),
            Map.entry("NOTIFICATION_CAMPAIGN_FAILED", "ক্যাম্পেইন ব্যর্থ"),
            Map.entry("FEE_DUE_SMS_SENT", "বকেয়া রিমাইন্ডার এসএমএস"),
            Map.entry("FEE_DUE_AUTO_REMINDER_RUN", "বকেয়া অটো রিমাইন্ডার চালানো"),
            Map.entry("FEE_REMINDER_SETTINGS_UPDATED", "বকেয়া অটো রিমাইন্ডার সেটিংস বদল"),
            Map.entry("NOTIFICATION_CAMPAIGN_DISPATCHED", "ক্যাম্পেইন প্রেরণ"),
            Map.entry("NOTIFICATION_TEMPLATE_CREATED", "বার্তা টেমপ্লেট তৈরি"),
            Map.entry("NOTIFICATION_TEMPLATE_UPDATED", "বার্তা টেমপ্লেট সম্পাদনা"),
            Map.entry("NOTIFICATION_TEMPLATE_DELETED", "বার্তা টেমপ্লেট মোছা"),
            Map.entry("NOTICE_CREATED", "নোটিশ তৈরি"),
            Map.entry("NOTICE_UPDATED", "নোটিশ সম্পাদনা"),
            Map.entry("NOTICE_DELETED", "নোটিশ মোছা"),
            Map.entry("SMS_SETTINGS_UPDATED", "এসএমএস সেটিংস বদল"),
            Map.entry("SMS_TEST_SENT", "টেস্ট এসএমএস পাঠানো"),
            Map.entry("SMS_TEST_FAILED", "টেস্ট এসএমএস ব্যর্থ"),

            // Academic, Institution & System
            Map.entry("ACADEMIC_EVENT_CREATED", "একাডেমিক ইভেন্ট তৈরি"),
            Map.entry("ACADEMIC_EVENT_UPDATED", "একাডেমিক ইভেন্ট সম্পাদনা"),
            Map.entry("ACADEMIC_EVENT_DELETED", "একাডেমিক ইভেন্ট মোছা"),
            Map.entry("SESSION_PROMOTION_EXECUTED", "শিক্ষার্থী প্রমোশন"),
            Map.entry("INSTITUTION_CREATED", "প্রতিষ্ঠান তৈরি"),
            Map.entry("INSTITUTION_UPDATED", "প্রতিষ্ঠান সম্পাদনা"),
            Map.entry("INSTITUTION_DEFAULT_SET", "ডিফল্ট প্রতিষ্ঠান নির্ধারণ"),
            Map.entry("INSTITUTION_ASSET_UPLOADED", "প্রতিষ্ঠানের লোগো/সিল আপলোড"),
            Map.entry("INSTITUTION_ASSET_REMOVED", "প্রতিষ্ঠানের লোগো/সিল সরানো"),
            Map.entry("ROOM_CREATED", "রুম তৈরি"),
            Map.entry("ROOM_UPDATED", "রুম সম্পাদনা"),
            Map.entry("ROOM_DELETED", "রুম মোছা"),
            Map.entry("ROUTINE_ADDED", "রুটিন যোগ"),
            Map.entry("ROUTINE_UPDATED", "রুটিন সম্পাদনা"),
            Map.entry("ROUTINE_REMOVED", "রুটিন মোছা"),
            Map.entry("TIME_SLOT_CREATED", "ক্লাস সময় তৈরি"),
            Map.entry("TIME_SLOT_UPDATED", "ক্লাস সময় সম্পাদনা"),
            Map.entry("TIME_SLOT_DELETED", "ক্লাস সময় মোছা"),
            Map.entry("TEMPLATE_CREATED", "ডকুমেন্ট টেমপ্লেট তৈরি"),
            Map.entry("TEMPLATE_UPDATED", "ডকুমেন্ট টেমপ্লেট সম্পাদনা"),
            Map.entry("TEMPLATE_DEFAULT_SET", "ডকুমেন্ট টেমপ্লেট ডিফল্ট"),
            Map.entry("TEMPLATE_DELETED", "ডকুমেন্ট টেমপ্লেট মোছা"),
            Map.entry("CERTIFICATE_ISSUED", "সনদ ইস্যু"),
            Map.entry("CERTIFICATE_REVOKED", "সনদ বাতিল"),
            Map.entry("BACKUP_SCHEDULED", "নির্ধারিত ব্যাকআপ"),
            Map.entry("BACKUP_FAILED", "ব্যাকআপ ব্যর্থ"),
            Map.entry("BACKUP_EXPORTED", "ব্যাকআপ এক্সপোর্ট"),
            Map.entry("FULL_BACKUP_DOWNLOADED", "পূর্ণ ব্যাকআপ ডাউনলোড"),
            Map.entry("DATABASE_RESTORED", "ডেটাবেস রিস্টোর"));

    private AuditActionLabels() {
    }

    /** পরিচিত action-এর বাংলা নাম; অজানা হলে কোডটাই ফেরে। */
    public static String label(String action) {
        if (action == null) {
            return "";
        }
        return LABELS.getOrDefault(action, action);
    }
}
