package com.sms.studentmanagement.service;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * DB-01: audit_logs-কে append-only রাখার trigger।
 *
 * <p>V42 migration একবারই বানায়। কিন্তু full restore-এ প্রতি table-এ `DROP TABLE` +
 * `CREATE TABLE` চলে, তাই trigger-ও হারিয়ে যায় — restore-এর পরে এখান থেকে আবার বসানো হয়।
 * trigger-এর নাম আর SQL এক জায়গায় রাখা হয়েছে যাতে দুবার আলাদা না হয়।
 */
final class AuditLogGuard {

    static final String UPDATE_TRIGGER = "audit_logs_no_update";
    static final String DELETE_TRIGGER = "audit_logs_no_delete";

    private static final String MESSAGE = "audit_logs is append-only";

    private AuditLogGuard() {
    }

    /** audit_logs আছে হলে দুটি trigger নিশ্চিত করে (থাকলে নতুন করে বসায়)। */
    static void ensure(Connection connection) throws SQLException {
        if (!hasAuditTable(connection)) {
            return;
        }
        try (Statement statement = connection.createStatement()) {
            create(statement, UPDATE_TRIGGER, "UPDATE");
            create(statement, DELETE_TRIGGER, "DELETE");
        }
    }

    private static void create(Statement statement, String name, String event) throws SQLException {
        statement.execute("DROP TRIGGER IF EXISTS " + name);
        statement.execute("CREATE TRIGGER " + name + " BEFORE " + event + " ON audit_logs FOR EACH ROW"
                + " SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '" + MESSAGE + ": " + event + " is blocked'");
    }

    private static boolean hasAuditTable(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SHOW TABLES LIKE 'audit_logs'")) {
            return rows.next();
        }
    }
}
