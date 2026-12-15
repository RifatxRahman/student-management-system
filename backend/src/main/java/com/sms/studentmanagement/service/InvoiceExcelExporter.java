package com.sms.studentmanagement.service;

import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.exception.ApiException;
import java.io.ByteArrayOutputStream;
import java.util.List;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;

/**
 * ARC-01: ইনভয়েসের Excel রিপোর্ট তৈরির কাজ আলাদা রাখা হয়েছে।
 * Fee domain service এখন শুধু ডেটা আনে আর অডিট লেখে; ব্যর্থ হলে client-কে
 * ভেতরের exception message নয়, শুধু সাধারণ বার্তা যায়।
 */
public final class InvoiceExcelExporter {

    private static final String[] HEADERS = {
            "ক্রমিক", "ইনভয়েস নং", "শিক্ষার্থীর আইডি", "শিক্ষার্থীর নাম",
            "শ্রেণি", "শাখা", "বিলিং মাস", "মোট টাকা (৳)", "পরিশোধিত (৳)",
            "বকেয়া (৳)", "অবস্থা", "ইস্যুর তারিখ", "শেষ তারিখ"
    };

    private InvoiceExcelExporter() {
    }

    public static byte[] toExcel(List<Invoice> invoices) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Invoices");

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerFont.setFontHeightInPoints((short) 11);
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            setThinBorders(headerStyle);

            CellStyle dataStyle = workbook.createCellStyle();
            dataStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            setThinBorders(dataStyle);

            CellStyle numStyle = workbook.createCellStyle();
            numStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            numStyle.setAlignment(HorizontalAlignment.RIGHT);
            setThinBorders(numStyle);

            Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(26);
            for (int i = 0; i < HEADERS.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(HEADERS[i]);
                cell.setCellStyle(headerStyle);
            }

            for (int i = 0; i < invoices.size(); i++) {
                Invoice inv = invoices.get(i);
                Row row = sheet.createRow(i + 1);
                row.setHeightInPoints(20);

                row.createCell(0).setCellValue(i + 1);
                row.createCell(1).setCellValue(inv.getInvoiceNumber() != null ? inv.getInvoiceNumber() : "");
                row.createCell(2).setCellValue(inv.getStudent() != null && inv.getStudent().getStudentCode() != null
                        ? inv.getStudent().getStudentCode() : "");
                row.createCell(3).setCellValue(inv.getStudent() != null && inv.getStudent().getFullName() != null
                        ? inv.getStudent().getFullName() : "");
                row.createCell(4).setCellValue(inv.getSchoolClass() != null && inv.getSchoolClass().getName() != null
                        ? inv.getSchoolClass().getName() : "");
                row.createCell(5).setCellValue(inv.getSection() != null && inv.getSection().getName() != null
                        ? inv.getSection().getName() : "");
                row.createCell(6).setCellValue(inv.getBillingMonth() != null ? inv.getBillingMonth() : "");

                Cell netCell = row.createCell(7);
                netCell.setCellValue(inv.getNetAmount() != null ? inv.getNetAmount().doubleValue() : 0.0);
                netCell.setCellStyle(numStyle);

                Cell paidCell = row.createCell(8);
                paidCell.setCellValue(inv.getPaidAmount() != null ? inv.getPaidAmount().doubleValue() : 0.0);
                paidCell.setCellStyle(numStyle);

                Cell dueCell = row.createCell(9);
                dueCell.setCellValue(inv.getDueAmount() != null ? inv.getDueAmount().doubleValue() : 0.0);
                dueCell.setCellStyle(numStyle);

                String statusLabel = inv.getStatus() != null ? inv.getStatus().getBanglaLabel() : "";
                row.createCell(10).setCellValue(statusLabel);
                row.createCell(11).setCellValue(inv.getIssueDate() != null ? inv.getIssueDate().toString() : "");
                row.createCell(12).setCellValue(inv.getDueDate() != null ? inv.getDueDate().toString() : "");

                for (int col = 0; col < HEADERS.length; col++) {
                    if (col != 7 && col != 8 && col != 9) {
                        Cell c = row.getCell(col);
                        if (c != null) c.setCellStyle(dataStyle);
                    }
                }
            }

            for (int i = 0; i < HEADERS.length; i++) {
                sheet.autoSizeColumn(i);
                int currentWidth = sheet.getColumnWidth(i);
                sheet.setColumnWidth(i, Math.max(currentWidth + 1000, 3200));
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            // ARC-01: ভেতরের exception message client-কে নয়
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "ইনভয়েস এক্সেল ফাইল তৈরিতে ব্যর্থ হয়েছে");
        }
    }

    private static void setThinBorders(CellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }
}
