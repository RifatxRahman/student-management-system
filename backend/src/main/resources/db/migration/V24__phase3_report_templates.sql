-- Phase 3: Fee Receipt, 12-Month Due Matrix & Teacher Attendance Report Templates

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
    SELECT 'FEE_RECEIPT' AS doc_type, 'অফিশিয়াল ফি রসিদ (Money Receipt)' AS name, 'RECEIPT_CLASSIC' AS preset_key,
           '{"language":"BILINGUAL","borderStyle":"clean","accentColor":"#1F9D55","titleText":"Fee Receipt / টাকা জমার রসিদ","showLogo":true,"showWatermark":false,"showStudentPhoto":true,"showDigitalSignature":true,"leftSignatureLabel":"Accountant''s Signature","rightSignatureLabel":"Principal''s Signature","footerNote":"Powered by Student Management System"}' AS config_json
    UNION ALL
    SELECT 'DUE_LIST' AS doc_type, '১২ মাসের বকেয়া তালিকা (Jan–Dec)' AS name, 'DUE_MATRIX' AS preset_key,
           '{"language":"BILINGUAL","borderStyle":"clean","accentColor":"#1F9D55","titleText":"Due List / বকেয়া তালিকা","showLogo":true,"showStudentPhoto":true,"showPhone":true}' AS config_json
    UNION ALL
    SELECT 'TEACHER_ATTENDANCE_REPORT' AS doc_type, 'শিক্ষক মাসিক হাজিরা রিপোর্ট' AS name, 'TEACHER_ATT_CLASSIC' AS preset_key,
           '{"language":"EN","borderStyle":"clean","accentColor":"#0E7490","titleText":"Teacher Attendance Report Details","showLogo":true,"showDigitalSignature":true,"leftSignatureLabel":"Office Assistant","rightSignatureLabel":"Principal / Headmaster"}' AS config_json
) t
WHERE NOT EXISTS (
    SELECT 1 FROM document_templates dt
    WHERE dt.institution_id = i.id AND dt.doc_type = t.doc_type
);
