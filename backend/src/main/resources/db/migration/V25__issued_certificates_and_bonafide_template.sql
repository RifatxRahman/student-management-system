-- Phase 4: Issued Certificates Registry (Testimonial, Transfer Certificate, Bonafide) & QR Verification

CREATE TABLE issued_certificates (
    id BIGINT NOT NULL AUTO_INCREMENT,
    institution_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    enrollment_id BIGINT NULL,
    exam_result_id BIGINT NULL,
    certificate_type VARCHAR(40) NOT NULL,
    serial_number VARCHAR(50) NOT NULL,
    verification_code VARCHAR(64) NOT NULL,
    issue_date DATE NOT NULL,
    student_name VARCHAR(120) NOT NULL,
    student_code VARCHAR(30) NOT NULL,
    father_name VARCHAR(120) NULL,
    mother_name VARCHAR(120) NULL,
    class_name VARCHAR(60) NULL,
    section_name VARCHAR(40) NULL,
    session_name VARCHAR(50) NULL,
    roll_number INT NULL,
    exam_name VARCHAR(120) NULL,
    gpa DECIMAL(3,2) NULL,
    grade VARCHAR(10) NULL,
    date_of_birth DATE NULL,
    address VARCHAR(255) NULL,
    due_amount_at_issue DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    dues_cleared BOOLEAN NOT NULL DEFAULT TRUE,
    rendered_body TEXT NOT NULL,
    remarks VARCHAR(255) NULL,
    issued_by VARCHAR(80) NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    revoked_reason VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_cert_serial UNIQUE (serial_number),
    CONSTRAINT uk_cert_verify UNIQUE (verification_code),
    CONSTRAINT fk_cert_institution FOREIGN KEY (institution_id) REFERENCES institutions (id),
    CONSTRAINT fk_cert_student FOREIGN KEY (student_id) REFERENCES students (id),
    CONSTRAINT fk_cert_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollments (id),
    CONSTRAINT fk_cert_result FOREIGN KEY (exam_result_id) REFERENCES results (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_cert_student ON issued_certificates (student_id);
CREATE INDEX idx_cert_type_date ON issued_certificates (certificate_type, issue_date DESC);

INSERT INTO document_templates (
    institution_id, doc_type, name, preset_key, is_default, is_active, config_json, created_at, updated_at
)
SELECT
    i.id,
    'BONAFIDE_CERTIFICATE',
    'অধ্যয়নরত প্রত্যয়নপত্র (Studentship / Bonafide)',
    'ORNATE_FRAME',
    TRUE,
    TRUE,
    '{"language":"EN","borderStyle":"ornate","accentColor":"#1E3A8A","titleText":"To Whom It May Concern (Studentship Certificate)","showLogo":true,"showWatermark":true,"showQr":true,"showDigitalSignature":true,"rightSignatureLabel":"Headmaster / Principal Signature","bodyTemplate":"This is to certify that {{student_name}}, ID No. {{student_code}}, son/daughter of {{father_name}} and {{mother_name}}, is a regular bonafide student of Class {{class_name}}, Section {{section_name}} (Roll No. {{roll_number}}) in session {{session_name}} of this institution.\n\nAccording to our admission register, his/her date of birth is {{dob}}. He/She bears a good moral character and conducts himself/herself satisfactorily.\n\nI wish him/her every success in life."}',
    NOW(6),
    NOW(6)
FROM institutions i
WHERE NOT EXISTS (
    SELECT 1 FROM document_templates dt
    WHERE dt.institution_id = i.id AND dt.doc_type = 'BONAFIDE_CERTIFICATE'
);
