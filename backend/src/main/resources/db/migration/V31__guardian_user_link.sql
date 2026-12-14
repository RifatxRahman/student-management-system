ALTER TABLE guardians
    ADD COLUMN user_id BIGINT NULL,
    ADD CONSTRAINT fk_guardians_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL,
    ADD CONSTRAINT uq_guardians_user_id UNIQUE (user_id);
