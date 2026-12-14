ALTER TABLE academic_sessions
    ADD COLUMN is_locked BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE classes
    ADD COLUMN name_en VARCHAR(80) NULL,
    ADD COLUMN has_group BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE sections
    ADD COLUMN capacity INT NULL,
    ADD COLUMN class_teacher_id BIGINT NULL,
    ADD CONSTRAINT fk_sections_class_teacher FOREIGN KEY (class_teacher_id) REFERENCES teachers (id) ON DELETE SET NULL;
