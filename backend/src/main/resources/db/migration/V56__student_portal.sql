-- শিক্ষার্থীর নিজের লগইন (Student Portal): প্রতিটি শিক্ষার্থীর সাথে একটি ইউজার অ্যাকাউন্ট যুক্ত করা যায়।
ALTER TABLE students
    ADD COLUMN user_id BIGINT NULL,
    ADD CONSTRAINT fk_students_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL,
    ADD UNIQUE KEY uk_students_user (user_id);
