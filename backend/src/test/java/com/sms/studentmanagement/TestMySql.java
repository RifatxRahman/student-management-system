package com.sms.studentmanagement;

import org.testcontainers.mysql.MySQLContainer;

/**
 * সব integration test একই MySQL container কনফিগ দিয়ে চলে।
 *
 * <p>MySQL 8-এ binlog default ON, তাই সাধারণ DB user-এর `CREATE TRIGGER` অনুমতি নেই।
 * DB-01-এর audit_logs append-only trigger তৈরি হতে এই setting লাগে, তাই এক জায়গায় রাখা হলো।
 */
public final class TestMySql {

    private TestMySql() {
    }

    public static MySQLContainer fresh() {
        return new MySQLContainer("mysql:8.4")
                .withCommand("--log-bin-trust-function-creators=1");
    }
}
