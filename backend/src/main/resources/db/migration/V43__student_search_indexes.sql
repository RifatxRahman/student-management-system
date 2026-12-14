-- DB-02: search index।
-- students(phone) ও students(father_phone)-এ এখনো substring search (LIKE '%q%') হয়,
-- তাই ওই দুটোতে index ব্যবহার হয় না; ভবিষ্যতের prefix/exact কোয়েরির জন্য রাখা হলো।
-- student_code ও guardians.phone-এ আগেই index আছে (uk_students_code, idx_guardians_phone)।

CREATE INDEX idx_students_phone ON students (phone);
CREATE INDEX idx_students_father_phone ON students (father_phone);

-- issued_certificates.serial_number-এ আগেই UNIQUE index (uk_cert_serial) আছে, তাই নতুন
-- index লাগে না — prefix search ওটাই ব্যবহার করে।
