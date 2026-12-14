-- রসিদ নম্বরের মাসিক ক্রমিক সংখ্যা। প্রতি মাসের জন্য একটি সারি থাকে,
-- পরের নম্বর নেওয়ার সময় সারিটি লক করে বাড়ানো হয় (সমান্তরাল পেমেন্টে ডুপ্লিকেট রোধ)।
CREATE TABLE receipt_sequences (
    period_key VARCHAR(6) NOT NULL,
    sequence_value INT NOT NULL DEFAULT 0,
    PRIMARY KEY (period_key)
);

-- বিদ্যমান রসিদ থেকে শুরুর মান সেট (যাতে পুরনো নম্বরের সাথে সংঘর্ষ না হয়)
INSERT INTO receipt_sequences (period_key, sequence_value)
SELECT SUBSTRING(receipt_number, 5, 6), CAST(SUBSTRING(receipt_number, 12) AS UNSIGNED)
FROM fee_payments
WHERE receipt_number REGEXP '^REC-[0-9]{6}-[0-9]{5}$'
ON DUPLICATE KEY UPDATE sequence_value = GREATEST(sequence_value, VALUES(sequence_value));
