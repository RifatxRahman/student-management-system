-- বকেয়া ফি রিমাইন্ডার অটোমেটিক পাঠানোর সেটিংস (একটি সারি, id = 1)
CREATE TABLE fee_reminder_settings (
    id BIGINT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    send_days VARCHAR(100) NOT NULL DEFAULT '5,15',
    message VARCHAR(500) NOT NULL,
    last_run_at DATETIME(6) NULL,
    last_run_date DATE NULL,
    last_total INT NULL,
    last_sent INT NULL,
    last_failed INT NULL,
    last_skipped INT NULL,
    last_demo BOOLEAN NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO fee_reminder_settings (id, enabled, send_days, message, updated_at)
VALUES (1, FALSE, '5,15',
        'প্রিয় অভিভাবক, {student_name} ({class_name}, রোল {roll_no})-এর মোট বকেয়া ৳{due_amount}। অনুগ্রহ করে দ্রুত পরিশোধ করুন। — {school_name}',
        NOW(6));
