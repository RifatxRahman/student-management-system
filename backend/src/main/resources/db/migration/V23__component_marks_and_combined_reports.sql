-- Phase 2: Component Marks (MCQ, CQ, CA, Practical), Grand Final Combined Marksheet & Result Summary

ALTER TABLE exam_subjects
    ADD COLUMN has_components BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN mcq_full DECIMAL(6,2) NULL,
    ADD COLUMN cq_full DECIMAL(6,2) NULL,
    ADD COLUMN ca_full DECIMAL(6,2) NULL,
    ADD COLUMN practical_full DECIMAL(6,2) NULL;

ALTER TABLE marks
    ADD COLUMN mcq_marks DECIMAL(6,2) NULL,
    ADD COLUMN cq_marks DECIMAL(6,2) NULL,
    ADD COLUMN ca_marks DECIMAL(6,2) NULL,
    ADD COLUMN practical_marks DECIMAL(6,2) NULL;

ALTER TABLE result_subjects
    ADD COLUMN mcq_marks DECIMAL(6,2) NULL,
    ADD COLUMN cq_marks DECIMAL(6,2) NULL,
    ADD COLUMN ca_marks DECIMAL(6,2) NULL,
    ADD COLUMN practical_marks DECIMAL(6,2) NULL;

INSERT INTO document_templates (
    institution_id, doc_type, name, preset_key, is_default, is_active, config_json, created_at, updated_at
)
SELECT
    i.id,
    t.doc_type,
    t.name,
    t.preset_key,
    TRUE,
    TRUE,
    t.config_json,
    NOW(6),
    NOW(6)
FROM institutions i
CROSS JOIN (
    SELECT 'COMBINED_MARKSHEET' AS doc_type, 'সমন্বিত মার্কশিট (Grand Final)' AS name, 'COMBINED_CLASSIC' AS preset_key,
           '{"language":"EN","borderStyle":"classic","accentColor":"#212121","titleText":"Marks Sheet (Grand Final)","showLogo":true,"showWatermark":true,"showStudentPhoto":true,"showGradeScaleTop":true,"showAttendance":true,"showComments":true,"showDigitalSignature":true,"leftSignatureLabel":"Guardian''s Signature","centerSignatureLabel":"Class Teacher''s Signature","rightSignatureLabel":"Head Master''s Signature","footerNote":"Powered by Student Management System"}' AS config_json
    UNION ALL
    SELECT 'RESULT_SUMMARY' AS doc_type, 'শ্রেণিভিত্তিক ফলাফল সামারি (Boys/Girls)' AS name, 'SUMMARY_CLEAN' AS preset_key,
           '{"language":"EN","borderStyle":"clean","accentColor":"#1F9D55","titleText":"Result Summary","showLogo":true,"leftSignatureLabel":"Exam Controller","rightSignatureLabel":"Principal / Headmaster"}' AS config_json
) t
WHERE NOT EXISTS (
    SELECT 1 FROM document_templates dt
    WHERE dt.institution_id = i.id AND dt.doc_type = t.doc_type
);
