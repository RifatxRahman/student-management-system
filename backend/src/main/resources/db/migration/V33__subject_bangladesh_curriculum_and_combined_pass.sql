ALTER TABLE subjects
    ADD COLUMN name_en VARCHAR(120) NULL;

ALTER TABLE class_subjects
    ADD COLUMN subject_order INT NOT NULL DEFAULT 0,
    ADD COLUMN subject_group VARCHAR(30) NOT NULL DEFAULT 'COMMON',
    ADD COLUMN subject_type VARCHAR(30) NOT NULL DEFAULT 'COMPULSORY',
    ADD COLUMN full_marks DECIMAL(6, 2) NOT NULL DEFAULT 100.00,
    ADD COLUMN pass_marks DECIMAL(6, 2) NOT NULL DEFAULT 33.00,
    ADD COLUMN cq_full DECIMAL(6, 2) NULL,
    ADD COLUMN cq_pass DECIMAL(6, 2) NULL,
    ADD COLUMN mcq_full DECIMAL(6, 2) NULL,
    ADD COLUMN mcq_pass DECIMAL(6, 2) NULL,
    ADD COLUMN practical_full DECIMAL(6, 2) NULL,
    ADD COLUMN practical_pass DECIMAL(6, 2) NULL,
    ADD COLUMN combined_pair_subject_id BIGINT NULL,
    ADD CONSTRAINT fk_class_subjects_pair_subject
        FOREIGN KEY (combined_pair_subject_id) REFERENCES subjects (id) ON DELETE SET NULL;

ALTER TABLE exam_subjects
    ADD COLUMN cq_pass DECIMAL(6, 2) NULL,
    ADD COLUMN mcq_pass DECIMAL(6, 2) NULL,
    ADD COLUMN practical_pass DECIMAL(6, 2) NULL,
    ADD COLUMN combined_pair_subject_id BIGINT NULL,
    ADD CONSTRAINT fk_exam_subjects_pair_subject
        FOREIGN KEY (combined_pair_subject_id) REFERENCES subjects (id) ON DELETE SET NULL;
