-- শাখা (Branch) বাস্তবে চালু: যে সেকশনগুলোতে প্রতিষ্ঠান/শাখা বসানো নেই, সেগুলোকে
-- ডিফল্ট প্রতিষ্ঠানে (না থাকলে প্রথম সক্রিয় প্রতিষ্ঠানে) যুক্ত করা হয়।
UPDATE sections
SET institution_id = (
    SELECT i.id FROM institutions i
    WHERE i.is_active = 1
    ORDER BY i.is_default DESC, i.id ASC
    LIMIT 1
)
WHERE institution_id IS NULL;
