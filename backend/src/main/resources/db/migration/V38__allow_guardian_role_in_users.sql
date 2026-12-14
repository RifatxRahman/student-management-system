-- BIZ-01: অভিভাবক (GUARDIAN) portal account তৈরি করা যাচ্ছিল না।
-- V19-এর CHECK constraint-এ GUARDIAN role রাখা হয়নি, তাই GuardianService
-- দিয়ে portal user বানানোর সময় insert constraint violation দিয়ে fail করত।
-- এখন Role.java-এর সব মান (ADMIN, TEACHER, ACCOUNTANT, STAFF, GUARDIAN) allow করা হলো।

ALTER TABLE users DROP CHECK ck_users_role;

ALTER TABLE users ADD CONSTRAINT ck_users_role
    CHECK (role IN ('ADMIN', 'TEACHER', 'ACCOUNTANT', 'STAFF', 'GUARDIAN'));
