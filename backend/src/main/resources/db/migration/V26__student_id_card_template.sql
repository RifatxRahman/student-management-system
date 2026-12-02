-- Phase 5: Student ID Card template seeding

INSERT INTO document_templates (institution_id, doc_type, name, preset_key, is_default, active, config_json, created_at, updated_at)
SELECT id, 'STUDENT_ID_CARD', 'ডিফল্ট আইডি কার্ড (A4 / 8-10)', 'CLASSIC', TRUE, TRUE,
       '{"language":"BILINGUAL","borderStyle":"classic","accentColor":"#212121","titleText":"STUDENT IDENTITY CARD","showLogo":true,"showStudentPhoto":true,"showFatherMother":true,"showPhone":true,"showQr":true,"showDigitalSignature":true,"cardsPerPage":8,"rightSignatureLabel":"Principal / Headmaster"}',
       NOW(), NOW()
FROM institutions
WHERE NOT EXISTS (
    SELECT 1 FROM document_templates dt
    WHERE dt.institution_id = institutions.id AND dt.doc_type = 'STUDENT_ID_CARD'
);
