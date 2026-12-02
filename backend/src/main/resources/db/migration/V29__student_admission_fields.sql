-- Phase 8: Extended admission form fields on students
ALTER TABLE students
    ADD COLUMN full_name_en VARCHAR(120) NULL,
    ADD COLUMN birth_reg_no VARCHAR(30) NULL,
    ADD COLUMN religion VARCHAR(30) NULL,
    ADD COLUMN blood_group VARCHAR(10) NULL,
    ADD COLUMN father_name VARCHAR(100) NULL,
    ADD COLUMN father_nid VARCHAR(30) NULL,
    ADD COLUMN father_occupation VARCHAR(80) NULL,
    ADD COLUMN father_phone VARCHAR(30) NULL,
    ADD COLUMN mother_name VARCHAR(100) NULL,
    ADD COLUMN mother_nid VARCHAR(30) NULL,
    ADD COLUMN mother_occupation VARCHAR(80) NULL,
    ADD COLUMN mother_phone VARCHAR(30) NULL,
    ADD COLUMN admission_type VARCHAR(30) NULL,
    ADD COLUMN previous_school VARCHAR(200) NULL,
    ADD COLUMN tc_number VARCHAR(50) NULL,
    ADD COLUMN extra_json LONGTEXT NULL;
