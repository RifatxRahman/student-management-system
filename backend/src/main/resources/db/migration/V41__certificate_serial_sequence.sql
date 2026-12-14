-- BIZ-03: সার্টিফিকেটের সিরিয়াল নম্বরের ক্রমিক সংখ্যা।
-- প্রতি (prefix, বছর)-এ একটি সারি — যেমন TM-2026। নম্বর ইস্যুর সময় এক atomic statement-এ
-- বাড়ানো হয়, তাই সমান্তরাল ইস্যুতেও একই সিরিয়াল দুবার আসে না।
CREATE TABLE certificate_sequences (
    period_key VARCHAR(20) NOT NULL,
    sequence_value INT NOT NULL DEFAULT 0,
    PRIMARY KEY (period_key)
);

-- বিদ্যমান সিরিয়াল থেকে শুরুর মান সেট। প্রতি (prefix, বছর)-এর সবচেয়ে বড় নম্বরটাই নেওয়া হয়,
-- যাতে পুরনো নম্বরের সাথে সংঘর্ষ না হয় এবং মুছে ফেলা সার্টিফিকেটের নম্বর আবার ব্যবহার না হয়।
-- ম্যানুয়াল সিরিয়াল (অন্য ফরম্যাট) বাদ পড়ে, কারণ সেগুলো এই ক্রমের অংশ নয়।
INSERT INTO certificate_sequences (period_key, sequence_value)
SELECT SUBSTRING(serial_number, 1, 7) AS period_key,
       MAX(CAST(SUBSTRING(serial_number, 9) AS UNSIGNED)) AS sequence_value
FROM issued_certificates
WHERE serial_number REGEXP '^[A-Z]{2}-[0-9]{4}-[0-9]+$'
GROUP BY period_key;
