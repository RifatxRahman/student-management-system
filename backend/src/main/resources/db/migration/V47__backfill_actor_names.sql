-- পুরোনো রেকর্ডে actor কলামে সংখ্যা (user ID) থাকলে তার জায়গায় ব্যবহারকারীর নাম বসাই।
-- এতে ব্যবহারকারী পরে মুছে গেলেও বা নাম বদলালেও পুরোনো রসিদ/ভাউচারে নাম থেকে যায়।

UPDATE fee_payments p
JOIN users u ON p.collected_by REGEXP '^[0-9]+$'
    AND CAST(TRIM(p.collected_by) AS UNSIGNED) = u.id
SET p.collected_by = CASE
        WHEN u.full_name IS NOT NULL AND TRIM(u.full_name) <> '' THEN TRIM(u.full_name)
        ELSE u.username
    END
WHERE p.collected_by REGEXP '^[0-9]+$';

UPDATE fee_payments
SET collected_by = 'অজানা ব্যবহারকারী'
WHERE collected_by REGEXP '^[0-9]+$';

UPDATE expenses e
JOIN users u ON e.recorded_by REGEXP '^[0-9]+$'
    AND CAST(TRIM(e.recorded_by) AS UNSIGNED) = u.id
SET e.recorded_by = CASE
        WHEN u.full_name IS NOT NULL AND TRIM(u.full_name) <> '' THEN TRIM(u.full_name)
        ELSE u.username
    END
WHERE e.recorded_by REGEXP '^[0-9]+$';

UPDATE expenses
SET recorded_by = 'অজানা ব্যবহারকারী'
WHERE recorded_by REGEXP '^[0-9]+$';

UPDATE issued_certificates c
JOIN users u ON c.issued_by REGEXP '^[0-9]+$'
    AND CAST(TRIM(c.issued_by) AS UNSIGNED) = u.id
SET c.issued_by = CASE
        WHEN u.full_name IS NOT NULL AND TRIM(u.full_name) <> '' THEN TRIM(u.full_name)
        ELSE u.username
    END
WHERE c.issued_by REGEXP '^[0-9]+$';

UPDATE issued_certificates
SET issued_by = 'অজানা ব্যবহারকারী'
WHERE issued_by REGEXP '^[0-9]+$';

UPDATE notification_campaigns n
JOIN users u ON n.created_by REGEXP '^[0-9]+$'
    AND CAST(TRIM(n.created_by) AS UNSIGNED) = u.id
SET n.created_by = CASE
        WHEN u.full_name IS NOT NULL AND TRIM(u.full_name) <> '' THEN TRIM(u.full_name)
        ELSE u.username
    END
WHERE n.created_by REGEXP '^[0-9]+$';

UPDATE notification_campaigns
SET created_by = 'অজানা ব্যবহারকারী'
WHERE created_by REGEXP '^[0-9]+$';
