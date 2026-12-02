-- Phase 7: Scrolling Notice board
CREATE TABLE scrolling_notices (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(300) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    priority INT NOT NULL DEFAULT 0,
    expires_at DATE NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO scrolling_notices (title, active, priority)
VALUES ('স্বাগতম! আমাদের স্কুল ম্যানেজমেন্ট সিস্টেমে নিয়মিত হাজিরা, ফলাফল ও ফি-সংক্রান্ত সকল তথ্য হালনাগাদ রাখা হচ্ছে।', TRUE, 1);
