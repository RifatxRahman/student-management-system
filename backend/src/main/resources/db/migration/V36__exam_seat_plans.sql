CREATE TABLE exam_seat_plans (
    id BIGINT NOT NULL AUTO_INCREMENT,
    exam_id BIGINT NOT NULL,
    enrollment_id BIGINT NOT NULL,
    room_id BIGINT NULL,
    room_name VARCHAR(60) NOT NULL,
    bench_number INT NOT NULL,
    seat_position VARCHAR(20) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_exam_seat_plans_exam_enrollment UNIQUE (exam_id, enrollment_id),
    CONSTRAINT ck_exam_seat_plans_bench CHECK (bench_number > 0),
    CONSTRAINT fk_exam_seat_plans_exam FOREIGN KEY (exam_id) REFERENCES exams (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_seat_plans_enrollment FOREIGN KEY (enrollment_id) REFERENCES enrollments (id) ON DELETE CASCADE,
    CONSTRAINT fk_exam_seat_plans_room FOREIGN KEY (room_id) REFERENCES rooms (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_exam_seat_plans_room_bench ON exam_seat_plans (exam_id, room_name, bench_number);
