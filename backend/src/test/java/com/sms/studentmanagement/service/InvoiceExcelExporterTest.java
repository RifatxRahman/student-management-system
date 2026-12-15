package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.exception.ApiException;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

/** ARC-01: Excel বানানোর কাজ FeeCollectionService থেকে আলাদা, আর ব্যর্থতায় ভেতরের কথা বাইরে যায় না। */
class InvoiceExcelExporterTest {

    @Test
    void buildsExcelFromInvoices() {
        Invoice inv = new Invoice();
        inv.setInvoiceNumber("INV-2026-00001");
        inv.setBillingMonth("2026-11");
        inv.setNetAmount(new BigDecimal("1500.00"));
        inv.setPaidAmount(new BigDecimal("500.00"));
        inv.setDueAmount(new BigDecimal("1000.00"));

        byte[] bytes = InvoiceExcelExporter.toExcel(List.of(inv));

        assertTrue(bytes.length > 100, "এক্সেল ফাইল খুব ছোট");
        // XLSX ফাইল আসলে একটি ZIP — প্রথম দুই বাইট 'PK'
        assertEquals('P', bytes[0]);
        assertEquals('K', bytes[1]);
    }

    @Test
    void failureShowsGenericMessageOnly() {
        ApiException ex = assertThrows(ApiException.class, () -> InvoiceExcelExporter.toExcel(null));

        assertEquals(500, ex.getStatus().value());
        assertEquals("ইনভয়েস এক্সেল ফাইল তৈরিতে ব্যর্থ হয়েছে", ex.getMessage());
        assertFalse(ex.getMessage().contains("null"), "ভেতরের technical কথা বার্তায় আসা যাবে না");
    }
}
