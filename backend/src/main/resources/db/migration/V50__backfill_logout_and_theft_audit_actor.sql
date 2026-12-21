-- পুরোনো logout ও refresh-token চুরির সন্দেহের audit লগে actor_user_id ছিল NULL, তাই UI-তে "সিস্টেম" দেখাত।
-- entity_id-তে ব্যবহারকারীর id থাকায় সেটি actor_user_id-তে বসাই এবং নাম snapshot করি।

DROP TRIGGER IF EXISTS audit_logs_no_update;
DROP TRIGGER IF EXISTS audit_logs_no_delete;

UPDATE audit_logs
SET actor_user_id = entity_id
WHERE actor_user_id IS NULL
  AND entity_id IS NOT NULL
  AND entity_type = 'USER'
  AND action IN ('AUTH_LOGOUT', 'SECURITY_TOKEN_THEFT_DETECTED');

UPDATE audit_logs a
LEFT JOIN users u ON a.actor_user_id = u.id
SET a.actor_name = CASE
        WHEN u.id IS NULL THEN 'অজানা ব্যবহারকারী'
        WHEN u.full_name IS NOT NULL AND TRIM(u.full_name) <> '' THEN TRIM(u.full_name)
        ELSE u.username
    END
WHERE a.actor_name IS NULL
  AND a.actor_user_id IS NOT NULL
  AND a.action IN ('AUTH_LOGOUT', 'SECURITY_TOKEN_THEFT_DETECTED');

UPDATE audit_logs
SET actor_name = 'অজানা ব্যবহারকারী'
WHERE actor_name IS NULL
  AND actor_user_id IS NULL
  AND action IN ('AUTH_LOGOUT', 'SECURITY_TOKEN_THEFT_DETECTED');

CREATE TRIGGER audit_logs_no_update BEFORE UPDATE ON audit_logs FOR EACH ROW
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'audit_logs is append-only: UPDATE is blocked';

CREATE TRIGGER audit_logs_no_delete BEFORE DELETE ON audit_logs FOR EACH ROW
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'audit_logs is append-only: DELETE is blocked';
