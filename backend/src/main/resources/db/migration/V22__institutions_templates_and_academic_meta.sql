-- Phase 1: Multi-Institution / Branch Profiles, Customizable Document Templates & Academic Metadata

CREATE TABLE institutions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    code VARCHAR(30) NOT NULL,
    name VARCHAR(150) NOT NULL,
    name_en VARCHAR(150) NULL,
    address VARCHAR(255) NULL,
    address_en VARCHAR(255) NULL,
    phone VARCHAR(50) NULL,
    email VARCHAR(120) NULL,
    website VARCHAR(150) NULL,
    eiin VARCHAR(30) NULL,
    estd_year VARCHAR(20) NULL,
    institution_type VARCHAR(30) NOT NULL DEFAULT 'SCHOOL',
    default_medium VARCHAR(40) NOT NULL DEFAULT 'বাংলা',
    default_shift VARCHAR(40) NOT NULL DEFAULT 'দিবা',
    head_title_bn VARCHAR(80) NOT NULL DEFAULT 'প্রধান শিক্ষক / অধ্যক্ষ',
    head_title_en VARCHAR(80) NOT NULL DEFAULT 'Principal / Headmaster',
    logo_path VARCHAR(255) NULL,
    watermark_path VARCHAR(255) NULL,
    signature_path VARCHAR(255) NULL,
    seal_path VARCHAR(255) NULL,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_institutions_code UNIQUE (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE document_templates (
    id BIGINT NOT NULL AUTO_INCREMENT,
    institution_id BIGINT NOT NULL,
    doc_type VARCHAR(40) NOT NULL,
    name VARCHAR(100) NOT NULL,
    preset_key VARCHAR(50) NOT NULL DEFAULT 'CUSTOM',
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    config_json LONGTEXT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_doc_tpl_institution FOREIGN KEY (institution_id) REFERENCES institutions (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_doc_tpl_inst_type ON document_templates (institution_id, doc_type);

ALTER TABLE sections
    ADD COLUMN institution_id BIGINT NULL,
    ADD COLUMN shift VARCHAR(40) NULL,
    ADD COLUMN medium VARCHAR(40) NULL,
    ADD COLUMN group_name VARCHAR(50) NULL,
    ADD CONSTRAINT fk_sections_institution FOREIGN KEY (institution_id) REFERENCES institutions (id) ON DELETE SET NULL;

ALTER TABLE enrollments
    ADD COLUMN group_name VARCHAR(50) NULL;

-- ডিফল্ট প্রতিষ্ঠান সিড ডেটা
INSERT INTO institutions (
    code, name, name_en, address, address_en, phone, email, institution_type,
    default_medium, default_shift, head_title_bn, head_title_en,
    is_default, is_active, created_at, updated_at
) VALUES (
    'MAIN',
    'আদর্শ উচ্চ বিদ্যালয়',
    'Adarsha High School',
    'ঢাকা, বাংলাদেশ',
    'Dhaka, Bangladesh',
    '০১৭১২-৩৪৫৬৭৮',
    '',
    'SCHOOL',
    'বাংলা',
    'দিবা',
    'প্রধান শিক্ষক / অধ্যক্ষ',
    'Headmaster / Principal',
    TRUE,
    TRUE,
    NOW(6),
    NOW(6)
);

-- ডিফল্ট ডকুমেন্ট টেমপ্লেট সিড (প্রতিষ্ঠানের আইডি ১ এর জন্য)
INSERT INTO document_templates (
    institution_id, doc_type, name, preset_key, is_default, is_active, config_json, created_at, updated_at
)
SELECT
    i.id,
    t.doc_type,
    t.name,
    t.preset_key,
    t.is_default,
    TRUE,
    t.config_json,
    NOW(6),
    NOW(6)
FROM institutions i
CROSS JOIN (
    SELECT 'MARKSHEET' AS doc_type, 'স্ট্যান্ডার্ড প্রিন্ট মার্কশিট' AS name, 'CLASSIC_BORDER' AS preset_key, TRUE AS is_default,
           '{"language":"BILINGUAL","borderStyle":"classic","accentColor":"#212121","titleText":"একাডেমিক ট্রান্সক্রিপ্ট / Marks Sheet","showLogo":true,"showWatermark":true,"showStudentPhoto":true,"showFatherMother":true,"showGradeScaleTop":true,"showHighestMarks":true,"showAttendance":true,"showComments":true,"showQr":false,"showDigitalSignature":true,"leftSignatureLabel":"অভিভাবকের স্বাক্ষর","centerSignatureLabel":"শ্রেণি শিক্ষকের স্বাক্ষর","rightSignatureLabel":"প্রধান শিক্ষক / অধ্যক্ষের স্বাক্ষর","footerNote":"Powered by Student Management System"}' AS config_json
    UNION ALL
    SELECT 'MARKSHEET', 'ক্ল্যাসিক গ্রিন অ্যান্ড গোল্ড (স্কুল/মাদ্রাসা)', 'MADRASAH_CLASSIC', FALSE,
           '{"language":"EN","borderStyle":"ornate","accentColor":"#0E3B2E","titleText":"Marks Sheet","showLogo":true,"showWatermark":true,"showStudentPhoto":true,"showFatherMother":true,"showGradeScaleTop":true,"showHighestMarks":true,"showAttendance":true,"showComments":true,"showQr":false,"showDigitalSignature":true,"leftSignatureLabel":"Guardian''s Signature","centerSignatureLabel":"Class Teacher''s Signature","rightSignatureLabel":"Principal''s Signature","footerNote":""}'
    UNION ALL
    SELECT 'ADMIT_CARD', 'স্ট্যান্ডার্ড প্রবেশপত্র (২টি/পাতা)', 'CLASSIC_BORDER', TRUE,
           '{"language":"BILINGUAL","borderStyle":"classic","accentColor":"#212121","titleText":"প্রবেশপত্র / ADMIT CARD","showLogo":true,"showWatermark":false,"showStudentPhoto":true,"showFatherMother":false,"showSubjects":true,"showInstructions":true,"showDigitalSignature":true,"leftSignatureLabel":"শ্রেণি শিক্ষকের স্বাক্ষর","rightSignatureLabel":"অধ্যক্ষ / প্রধান শিক্ষকের স্বাক্ষর","instructionsText":"১. পরীক্ষা শুরুর অন্তত ২০ মিনিট পূর্বে নিজ নিজ আসনে প্রবেশ করতে হবে। প্রবেশপত্র ছাড়া পরীক্ষা কক্ষে প্রবেশ নিষেধ।\n২. পরীক্ষা কক্ষে মোবাইল ফোন বা অননুমোদিত ইলেকট্রনিক ডিভাইস বহন সম্পূর্ণ নিষিদ্ধ।"}'
    UNION ALL
    SELECT 'ADMIT_CARD', 'অলংকৃত ফ্রেম এডমিট কার্ড (Ornate)', 'ORNATE_FRAME', FALSE,
           '{"language":"EN","borderStyle":"ornate","accentColor":"#0E3B2E","titleText":"Admit Card","showLogo":true,"showWatermark":false,"showStudentPhoto":true,"showFatherMother":false,"showSubjects":true,"showInstructions":true,"showDigitalSignature":true,"leftSignatureLabel":"Class Teacher''s Signature","rightSignatureLabel":"Headmaster''s Signature","instructionsText":"1. Enter the exam hall at least 20 minutes before exam start.\n2. Mobile phones and unauthorized electronic devices are strictly prohibited."}'
    UNION ALL
    SELECT 'SEAT_PLAN', 'স্ট্যান্ডার্ড সিট প্ল্যান (১০টি/পাতা)', 'COMPACT_10', TRUE,
           '{"language":"BILINGUAL","borderStyle":"clean","accentColor":"#374151","titleText":"Seat Plan / আসন বিন্যাস","showLogo":true,"showStudentPhoto":true,"cardsPerPage":10,"columns":2}'
    UNION ALL
    SELECT 'RESULT_SHEET', 'ট্যাবুলেশন শিট (Landscape)', 'TABULATION', TRUE,
           '{"language":"BN","borderStyle":"clean","accentColor":"#212121","titleText":"শ্রেণিভিত্তিক ফলাফল (Result Sheet)","showLogo":true,"showRemarks":true,"leftSignatureLabel":"শ্রেণি শিক্ষকের স্বাক্ষর","centerSignatureLabel":"পরীক্ষা নিয়ন্ত্রকের স্বাক্ষর","rightSignatureLabel":"অধ্যক্ষের স্বাক্ষর"}'
    UNION ALL
    SELECT 'TESTIMONIAL', 'ক্ল্যাসিক প্রশংসাপত্র (Testimonial)', 'ORNATE_FRAME', TRUE,
           '{"language":"EN","borderStyle":"ornate","accentColor":"#1E3A8A","titleText":"Testimonial","showLogo":true,"showWatermark":true,"showDigitalSignature":true,"rightSignatureLabel":"Headmaster / Principal Signature","bodyTemplate":"It is hereby certified that {{student_name}}, son/daughter of {{father_name}} and {{mother_name}}, was a student of Class {{class_name}} of this institution. In the year {{session_name}}, he/she appeared in the {{exam_name}} from this institution and passed with Letter Grade {{grade}} and GPA {{gpa}}. His/Her Roll Number is {{roll_number}} and date of birth is {{dob}}.\n\nHe/She is a Bangladeshi by birth. To the best of my knowledge, he/she has not been involved in any anti-state activities.\n\nI wish him/her a bright future and all-round well-being, as he/she possesses good moral character."}'
    UNION ALL
    SELECT 'TRANSFER_CERTIFICATE', 'ক্ল্যাসিক ছাড়পত্র (Transfer Certificate)', 'ORNATE_FRAME', TRUE,
           '{"language":"EN","borderStyle":"ornate","accentColor":"#1E3A8A","titleText":"Transfer Certificate","showLogo":true,"showWatermark":true,"showDigitalSignature":true,"rightSignatureLabel":"Headmaster / Principal Signature","bodyTemplate":"It is hereby certified that {{student_name}}, ID No. {{student_code}}, son/daughter of {{father_name}} and {{mother_name}}, resident of {{address}}, was a student of Class {{class_name}} in this institution. According to the admission register, his/her date of birth is {{dob}}. {{dues_statement}}\n\nHe/She is a Bangladeshi by birth. To the best of my knowledge, he/she has not been involved in any anti-state activities.\n\nI wish him/her a bright future and all-round well-being, as he/she possesses good moral character."}'
) t
WHERE i.code = 'MAIN';

-- নতুন পারমিশন যোগ
INSERT INTO permissions (name, code, module, description, created_at, updated_at) VALUES
('প্রতিষ্ঠান ও টেমপ্লেট সেটিংস', 'INSTITUTION_MANAGE', 'SYSTEM', 'একাধিক স্কুল/ব্রাঞ্চ প্রোফাইল, লোগো ও ডকুমেন্ট টেমপ্লেট কাস্টমাইজেশন', NOW(6), NOW(6)),
('সার্টিফিকেট ও প্রশংসাপত্র', 'CERTIFICATE_MANAGE', 'STUDENTS', 'Testimonial, Transfer Certificate ও প্রত্যয়নপত্র ইস্যু ও প্রিন্ট', NOW(6), NOW(6));

INSERT INTO role_permissions (role, permission_id, created_at, updated_at)
SELECT 'ADMIN', id, NOW(6), NOW(6) FROM permissions
WHERE code IN ('INSTITUTION_MANAGE', 'CERTIFICATE_MANAGE');
