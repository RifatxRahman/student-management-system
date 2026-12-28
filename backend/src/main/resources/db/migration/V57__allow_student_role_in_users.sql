-- শিক্ষার্থীর নিজের পোর্টাল লগইনের জন্য STUDENT রোল অনুমোদন
ALTER TABLE users DROP CHECK ck_users_role;

ALTER TABLE users ADD CONSTRAINT ck_users_role
    CHECK (role IN ('ADMIN', 'TEACHER', 'ACCOUNTANT', 'STAFF', 'GUARDIAN', 'STUDENT'));
