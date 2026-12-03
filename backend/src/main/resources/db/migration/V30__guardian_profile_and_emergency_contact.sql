-- Phase 9: Guardian profile fields & emergency contact flag
ALTER TABLE guardians
    ADD COLUMN full_name_en VARCHAR(120) NULL,
    ADD COLUMN nid VARCHAR(30) NULL,
    ADD COLUMN occupation VARCHAR(80) NULL,
    ADD COLUMN permanent_address VARCHAR(255) NULL;

ALTER TABLE student_guardians
    ADD COLUMN is_emergency_contact BOOLEAN NOT NULL DEFAULT FALSE;
