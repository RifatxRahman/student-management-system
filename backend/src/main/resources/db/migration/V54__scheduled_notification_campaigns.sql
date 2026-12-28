-- ভবিষ্যতের তারিখ ও সময়ে SMS ক্যাম্পেইন শিডিউল করার সুবিধা
ALTER TABLE notification_campaigns
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'SENT',
    ADD COLUMN scheduled_at DATETIME NULL,
    ADD COLUMN executed_at DATETIME NULL,
    ADD COLUMN cancelled_at DATETIME NULL,
    ADD COLUMN failure_reason VARCHAR(255) NULL;

CREATE INDEX idx_campaign_status_scheduled ON notification_campaigns (status, scheduled_at);
