ALTER TABLE exams
    ADD COLUMN start_date DATE NULL,
    ADD COLUMN end_date DATE NULL;

ALTER TABLE exam_subjects
    ADD COLUMN subject_order INT NOT NULL DEFAULT 0,
    ADD COLUMN exam_date DATE NULL,
    ADD COLUMN exam_time VARCHAR(40) NULL;
