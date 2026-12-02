-- Phase 6: Exam Lock support
ALTER TABLE exams
    ADD COLUMN locked BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE exams
    ADD COLUMN locked_at TIMESTAMP NULL;
