-- শিক্ষকের মার্কস জমা (Submit) ও Admin-এর পুনরায় খোলা (Reopen)
CREATE TABLE marks_submissions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    exam_subject_id BIGINT NOT NULL,
    section_id BIGINT NOT NULL,
    submitted_by BIGINT NOT NULL,
    submitted_at DATETIME(6) NOT NULL,
    reopened_by BIGINT NULL,
    reopened_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_marks_submissions UNIQUE (exam_subject_id, section_id),
    CONSTRAINT fk_marks_submissions_exam_subject FOREIGN KEY (exam_subject_id) REFERENCES exam_subjects (id),
    CONSTRAINT fk_marks_submissions_section FOREIGN KEY (section_id) REFERENCES sections (id),
    CONSTRAINT fk_marks_submissions_submitted_by FOREIGN KEY (submitted_by) REFERENCES users (id),
    CONSTRAINT fk_marks_submissions_reopened_by FOREIGN KEY (reopened_by) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
