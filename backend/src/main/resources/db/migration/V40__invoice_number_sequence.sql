-- BIZ-02: ইনভয়েস নম্বরের মাসিক ক্রমিক সংখ্যা।
-- প্রতি মাসের একটি সারি থাকে; নম্বর নেওয়ার সময় সারিটি এক atomic statement-এ বাড়ানো হয়,
-- তাই সমান্তরাল bulk/custom invoice-এ ডুপ্লিকেট হয় না।
CREATE TABLE invoice_sequences (
    period_key VARCHAR(6) NOT NULL,
    sequence_value INT NOT NULL DEFAULT 0,
    PRIMARY KEY (period_key)
);

-- বিদ্যমান ইনভয়েস থেকে শুরুর মান সেট। প্রতি মাসের সবচেয়ে বড় নম্বরটাই নেওয়া হয়,
-- যাতে পুরনো নম্বরের সাথে সংঘর্ষ না হয় এবং মুছে ফেলা ইনভয়েসের নম্বর আবার ব্যবহার না হয়।
-- এখানে ON DUPLICATE KEY দরকার নেই: টেবিল এইমাত্র তৈরি, কোনো সারি নেই।
INSERT INTO invoice_sequences (period_key, sequence_value)
SELECT SUBSTRING(invoice_number, 5, 6) AS period_key,
       MAX(CAST(SUBSTRING(invoice_number, 12) AS UNSIGNED)) AS sequence_value
FROM invoices
WHERE invoice_number REGEXP '^INV-[0-9]{6}-[0-9]+$'
GROUP BY period_key;
