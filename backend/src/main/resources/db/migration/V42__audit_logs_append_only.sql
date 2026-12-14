-- V42__audit_logs_append_only.sql
-- DB-01: audit_logs append-only — UPDATE ও DELETE কেউ চালাতে পারবে না।
-- (প্রতিষ্ঠানের ইতিহাস বদলানো বা মুছে ফেলা যাবে না; শুধু নতুন row যোগ হবে।)

CREATE TRIGGER audit_logs_no_update BEFORE UPDATE ON audit_logs FOR EACH ROW
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'audit_logs is append-only: UPDATE is blocked';

CREATE TRIGGER audit_logs_no_delete BEFORE DELETE ON audit_logs FOR EACH ROW
    SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'audit_logs is append-only: DELETE is blocked';
