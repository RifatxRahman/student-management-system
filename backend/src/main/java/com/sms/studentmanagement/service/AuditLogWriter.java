package com.sms.studentmanagement.service;

import com.sms.studentmanagement.entity.AuditLog;
import com.sms.studentmanagement.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * DB-01: audit_logs-এ লেখা আলাদা class-এ রাখা হয়েছে, কারণ লিখতে হবে নিজের transaction-এ।
 *
 * <p>কেন আলাদা class: একই class-এর ভিতরে ডাকলে {@code @Transactional} proxy কাজ করে না।
 * আবার caller-এর try/catch দিয়েও লাভ হয় না — insert ব্যর্থ হলে Spring ওই transaction-কে
 * rollback-only করে দেয়, ফলে পরে commit-এ UnexpectedRollbackException আসে এবং ব্যবসার কাজ ভাঙে।
 * তাই আলাদা transaction-এ লেখা হয়: ব্যর্থ হলে শুধু এই ছোট transaction-টা rollback হয়।
 */
@Component
@RequiredArgsConstructor
public class AuditLogWriter {

    private final AuditLogRepository auditLogRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void write(AuditLog entry) {
        auditLogRepository.save(entry);
    }
}
