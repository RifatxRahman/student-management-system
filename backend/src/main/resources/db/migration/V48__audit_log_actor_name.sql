-- পুরোনো audit_log-এ actor-এর নাম snapshot হিসেবে রাখি।
-- append-only trigger সাময়িকভাবে সরিয়ে backfill করি, তারপর আবার বসাই।

DROP TRIGGER IF EXISTS audit_logs_no_update;
DROP TRIGGER IF EXISTS audit_logs_no_delete;

ALTER TABLE audit_logs
    ADD COLUMN actor_name VARCHAR(100) NULL AFTER actor_user_id;

UPDATE audit_logs a
LEFT JOIN users u ON a.actor_user_id = u.id
SET a.actor_name = CASE
        WHEN a.actor_user_id IS NULL THEN NULL
        WHEN u.id IS NULL THEN 'অজানা ব্যবহারকারী'
        WHEN u.full_name IS NOT NULL AND TRIM(u.full_name) <> '' THEN TRIM(u.full_name)
        ELSE u.username
    END
WHERE a.actor_user_id IS NOT NULL;

CREATE TRIGGER audit_logs_no_update BEFORE UPDATE ON audit_logs FOR EACH ROW
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'audit_logs is append-only: UPDATE is blocked';

CREATE TRIGGER audit_logs_no_delete BEFORE DELETE ON audit_logs FOR EACH ROW
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'audit_logs is append-only: DELETE is blocked';
