package com.sms.studentmanagement.repository;

import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.entity.InvoiceStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    @Query("SELECT i FROM Invoice i JOIN FETCH i.student JOIN FETCH i.session JOIN FETCH i.schoolClass JOIN FETCH i.section LEFT JOIN FETCH i.items WHERE i.id = :id")
    Optional<Invoice> findByIdWithDetails(@Param("id") Long id);

    Optional<Invoice> findByInvoiceNumber(String invoiceNumber);

    // পেমেন্ট সংগ্রহের সময় ইনভয়েস সারি লক করে, যাতে একসাথে দুটি পেমেন্ট পুরনো বকেয়া দেখে না
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Invoice i WHERE i.id = :id")
    Optional<Invoice> lockById(@Param("id") Long id);

    boolean existsByStudentIdAndSessionIdAndBillingMonthAndTitle(
            Long studentId, Long sessionId, String billingMonth, String title);

    @Query("""
        SELECT i FROM Invoice i
        JOIN FETCH i.student s
        JOIN FETCH i.session sess
        JOIN FETCH i.schoolClass c
        JOIN FETCH i.section sec
        WHERE (:sessionId IS NULL OR i.session.id = :sessionId)
          AND (:classId IS NULL OR i.schoolClass.id = :classId)
          AND (:sectionId IS NULL OR i.section.id = :sectionId)
          AND (:studentId IS NULL OR i.student.id = :studentId)
          AND (:status IS NULL OR i.status = :status)
          AND (:billingMonth IS NULL OR i.billingMonth = :billingMonth)
        ORDER BY i.id DESC
    """)
    List<Invoice> searchInvoices(
            @Param("sessionId") Long sessionId,
            @Param("classId") Long classId,
            @Param("sectionId") Long sectionId,
            @Param("studentId") Long studentId,
            @Param("status") InvoiceStatus status,
            @Param("billingMonth") String billingMonth
    );

    /**
     * PERF-02: GET /api/invoices-এর পেজড ভার্সন। ফিল্টার একই, শুধু ফল পাতা ভাগে আসে।
     * এখানে শুধু to-one relation JOIN FETCH করা হয় (collection নয়), তাই limit ডেটাবেসেই লাগে।
     */
    @Query(value = """
        SELECT i FROM Invoice i
        JOIN FETCH i.student s
        JOIN FETCH i.session sess
        JOIN FETCH i.schoolClass c
        JOIN FETCH i.section sec
        WHERE (:sessionId IS NULL OR i.session.id = :sessionId)
          AND (:classId IS NULL OR i.schoolClass.id = :classId)
          AND (:sectionId IS NULL OR i.section.id = :sectionId)
          AND (:studentId IS NULL OR i.student.id = :studentId)
          AND (:status IS NULL OR i.status = :status)
          AND (:billingMonth IS NULL OR i.billingMonth = :billingMonth)
        ORDER BY i.id DESC
        """,
        countQuery = """
        SELECT count(i) FROM Invoice i
        WHERE (:sessionId IS NULL OR i.session.id = :sessionId)
          AND (:classId IS NULL OR i.schoolClass.id = :classId)
          AND (:sectionId IS NULL OR i.section.id = :sectionId)
          AND (:studentId IS NULL OR i.student.id = :studentId)
          AND (:status IS NULL OR i.status = :status)
          AND (:billingMonth IS NULL OR i.billingMonth = :billingMonth)
        """)
    Page<Invoice> searchInvoicePage(
            @Param("sessionId") Long sessionId,
            @Param("classId") Long classId,
            @Param("sectionId") Long sectionId,
            @Param("studentId") Long studentId,
            @Param("status") InvoiceStatus status,
            @Param("billingMonth") String billingMonth,
            Pageable pageable);

    // BIZ-02: মাসিক ক্রমিক নম্বর এক statement-এ বাড়ানো হয় (নতুন সারি হলে ১)।
    // আলাদা INSERT IGNORE + SELECT ... FOR UPDATE করলে দুটি transaction পরস্পরের
    // lock-এ আটকে deadlock হত, তাই একটাই atomic statement।
    @Transactional(propagation = Propagation.MANDATORY)
    @Modifying
    @Query(value = "INSERT INTO invoice_sequences (period_key, sequence_value) "
            + "VALUES (:k, LAST_INSERT_ID(1)) "
            + "ON DUPLICATE KEY UPDATE sequence_value = LAST_INSERT_ID(sequence_value + 1)",
            nativeQuery = true)
    void incrementInvoiceSequence(@Param("k") String periodKey);

    // শুধু incrementInvoiceSequence()-এর পরে, একই transaction-এ ডাকতে হবে
    // (LAST_INSERT_ID() connection-ভিত্তিক)।
    @Transactional(propagation = Propagation.MANDATORY)
    @Query(value = "SELECT LAST_INSERT_ID()", nativeQuery = true)
    long lastInsertedSequence();

    @Query("SELECT i FROM Invoice i JOIN FETCH i.student JOIN FETCH i.schoolClass JOIN FETCH i.section WHERE i.student.id = :studentId ORDER BY i.id DESC")
    List<Invoice> findByStudentId(@Param("studentId") Long studentId);

    @Query("SELECT COALESCE(SUM(i.dueAmount), 0) FROM Invoice i WHERE i.status != com.sms.studentmanagement.entity.InvoiceStatus.CANCELLED AND i.dueAmount > 0")
    java.math.BigDecimal sumTotalUnpaidDues();

    @Query("""
        SELECT i.student.id, COALESCE(SUM(i.dueAmount), 0)
        FROM Invoice i
        WHERE i.student.id IN :studentIds
          AND i.status != com.sms.studentmanagement.entity.InvoiceStatus.CANCELLED
          AND i.dueAmount > 0
        GROUP BY i.student.id
    """)
    List<Object[]> sumUnpaidDuesByStudentIds(@Param("studentIds") List<Long> studentIds);

    // বকেয়ার বয়স (aging) হিসাবের জন্য: বাতিল নয় ও বকেয়া আছে এমন সব ইনভয়েস
    @Query("SELECT i FROM Invoice i WHERE i.status != com.sms.studentmanagement.entity.InvoiceStatus.CANCELLED AND i.dueAmount > 0")
    List<Invoice> findUnpaidForAging();
}
