-- Fee receipt cancel / refund tracking (বাতিল বা রিফান্ড করা রসিদের তথ্য)
ALTER TABLE fee_payments
    ADD COLUMN cancelled_at DATETIME(6) NULL,
    ADD COLUMN cancelled_by VARCHAR(100) NULL,
    ADD COLUMN cancel_reason VARCHAR(255) NULL;

CREATE INDEX idx_fee_payments_cancelled ON fee_payments (cancelled_at);
