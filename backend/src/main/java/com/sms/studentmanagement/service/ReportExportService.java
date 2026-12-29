package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.AccountDtos.AccountsSummaryResponse;
import com.sms.studentmanagement.dto.AccountDtos.CategoryExpenseSummary;
import com.sms.studentmanagement.dto.AccountDtos.MethodIncomeSummary;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListStudentRow;
import com.sms.studentmanagement.dto.FeeDtos.FeeStructureResponse;
import com.sms.studentmanagement.dto.PeopleDtos.GuardianResponse;
import com.sms.studentmanagement.dto.PeopleDtos.TeacherResponse;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.GuardianRepository;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** এক্সেল (XLSX) রিপোর্ট এক্সপোর্ট: ফি স্ট্রাকচার, বকেয়া তালিকা, মাসিক আয়-ব্যয়, শিক্ষক ও অভিভাবক তালিকা। */
@Service
@RequiredArgsConstructor
public class ReportExportService {

    private static final String[] MONTH_BN = {
            "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
            "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    };

    private record NumericValue(BigDecimal value, String format) {}

    private final FeeStructureService feeStructureService;
    private final DocumentPrintService documentPrintService;
    private final AccountsService accountsService;
    private final TeacherService teacherService;
    private final GuardianRepository guardianRepository;

    @Transactional(readOnly = true)
    public byte[] exportFeeStructures(Long sessionId, Long classId) {
        List<FeeStructureResponse> list = feeStructureService.listFeeStructures(sessionId, classId);
        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            FeeStructureResponse f = list.get(i);
            rows.add(new Object[] {
                    countValue(i + 1),
                    f.sessionName() == null ? "" : f.sessionName(),
                    f.className() == null ? "" : f.className(),
                    f.feeHeadName() == null ? "" : f.feeHeadName(),
                    f.feeHeadCode() == null ? "" : f.feeHeadCode(),
                    moneyValue(f.amount()),
                    f.frequencyBangla() == null ? "" : f.frequencyBangla(),
                    countValue(f.dueDay()),
                    f.description() == null ? "" : f.description(),
                    f.active() ? "সক্রিয়" : "নিষ্ক্রিয়"
            });
        }
        return buildWorkbook("ফি স্ট্রাকচার",
                new String[] {"ক্রম", "সেশন", "শ্রেণি", "ফি খাত", "কোড", "টাকা (৳)", "ফ্রিকোয়েন্সি", "মাসের দিন", "বিবরণ", "অবস্থা"},
                rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportDueList(
            Long sessionId, Long classId, Long sectionId, String yearFilter, boolean onlyWithDue) {
        DueListResponse due = documentPrintService.getDueList(
                sessionId, classId, sectionId, yearFilter, onlyWithDue, null, null);
        String[] headers = new String[20];
        headers[0] = "ক্রম";
        headers[1] = "রোল";
        headers[2] = "শিক্ষার্থী আইডি";
        headers[3] = "শিক্ষার্থীর নাম";
        headers[4] = "শাখা";
        headers[5] = "অভিভাবকের মোবাইল";
        for (int i = 0; i < 12; i++) {
            headers[6 + i] = MONTH_BN[i];
        }
        headers[18] = "অন্যান্য বকেয়া (৳)";
        headers[19] = "মোট বকেয়া (৳)";

        List<Object[]> rows = new ArrayList<>();
        List<DueListStudentRow> list = due.rows();
        for (int i = 0; i < list.size(); i++) {
            DueListStudentRow r = list.get(i);
            Object[] row = new Object[headers.length];
            row[0] = countValue(i + 1);
            row[1] = countValue(r.rollNumber());
            row[2] = r.studentCode() == null ? "" : r.studentCode();
            row[3] = r.studentName() == null ? "" : r.studentName();
            row[4] = r.sectionName() == null ? "" : r.sectionName();
            row[5] = r.phone() == null ? "" : r.phone();
            for (int m = 0; m < 12; m++) {
                BigDecimal v = r.monthlyDues() != null && m < r.monthlyDues().size()
                        ? r.monthlyDues().get(m) : BigDecimal.ZERO;
                row[6 + m] = moneyValue(v);
            }
            row[18] = moneyValue(r.otherDue());
            row[19] = moneyValue(r.totalDue());
            rows.add(row);
        }
        Object[] total = new Object[headers.length];
        total[0] = "সর্বমোট";
        for (int i = 1; i < total.length; i++) {
            total[i] = "";
        }
        List<BigDecimal> monthlyTotals = due.monthlyTotals();
        for (int m = 0; m < 12 && monthlyTotals != null && m < monthlyTotals.size(); m++) {
            total[6 + m] = moneyValue(monthlyTotals.get(m));
        }
        BigDecimal otherTotal = BigDecimal.ZERO;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).otherDue() != null) {
                otherTotal = otherTotal.add(list.get(i).otherDue());
            }
        }
        total[18] = moneyValue(otherTotal);
        total[19] = moneyValue(due.grandTotalDue());
        rows.add(total);

        return buildWorkbook(
                "বকেয়া তালিকা — " + nvl(due.className()) + " " + nvl(due.sectionName()) + " (" + nvl(due.sessionName()) + ")",
                headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportMonthlyStatement(LocalDate startDate, LocalDate endDate) {
        AccountsSummaryResponse s = accountsService.getAccountsSummary(startDate, endDate);
        List<Object[]> rows = new ArrayList<>();
        rows.add(new Object[] {"সময়কাল", nvl(s.startDate() == null ? "" : s.startDate().toString())
                + " থেকে " + nvl(s.endDate() == null ? "" : s.endDate().toString())});
        rows.add(new Object[] {"মোট আয় (৳)", moneyValue(s.totalIncome())});
        rows.add(new Object[] {"মোট ব্যয় (৳)", moneyValue(s.totalExpense())});
        rows.add(new Object[] {s.isSurplus() ? "উদ্বৃত্ত (৳)" : "ঘাটতি (৳)", moneyValue(s.netSurplus())});
        rows.add(new Object[] {"মোট বকেয়া (৳)", moneyValue(s.totalOutstandingDues())});
        rows.add(new Object[] {"আয়ের লেনদেন সংখ্যা", countValue(s.totalIncomeTransactions())});
        rows.add(new Object[] {"ব্যয়ের ভাউচার সংখ্যা", countValue(s.totalExpenseVouchers())});
        rows.add(new Object[] {"", ""});
        rows.add(new Object[] {"আয়ের খাত (মাধ্যম)", "টাকা (৳)", "শতাংশ"});
        if (s.incomeBreakdown() != null) {
            for (MethodIncomeSummary m : s.incomeBreakdown()) {
                rows.add(new Object[] {
                        nvl(m.methodBangla() == null ? String.valueOf(m.method()) : m.methodBangla()),
                        moneyValue(m.amount()), percentValue(m.percentage())});
            }
        }
        rows.add(new Object[] {"", ""});
        rows.add(new Object[] {"ব্যয়ের খাত", "টাকা (৳)", "শতাংশ"});
        if (s.expenseBreakdown() != null) {
            for (CategoryExpenseSummary c : s.expenseBreakdown()) {
                rows.add(new Object[] {nvl(c.categoryName()), moneyValue(c.amount()), percentValue(c.percentage())});
            }
        }
        return buildWorkbook("মাসিক আয়-ব্যয় স্টেটমেন্ট", new String[] {"বিবরণ", "মান", "শতাংশ"}, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportTeachers() {
        List<TeacherResponse> list = teacherService.list();
        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            TeacherResponse t = list.get(i);
            rows.add(new String[] {
                    String.valueOf(i + 1),
                    nvl(t.employeeId()),
                    nvl(t.fullName()),
                    nvl(t.designation()),
                    nvl(t.phone()),
                    nvl(t.email()),
                    nvl(t.qualification()),
                    t.joiningDate() == null ? "" : t.joiningDate().toString(),
                    nvl(t.address()),
                    t.active() ? "সক্রিয়" : "নিষ্ক্রিয়"
            });
        }
        return buildWorkbook("শিক্ষক তালিকা",
                new String[] {"ক্রম", "কর্মচারী আইডি", "নাম", "পদবি", "মোবাইল", "ইমেইল", "শিক্ষাগত যোগ্যতা", "যোগদানের তারিখ", "ঠিকানা", "অবস্থা"},
                rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportGuardians() {
        List<Guardian> list = guardianRepository.findAll(Sort.by("fullName").and(Sort.by("id")));
        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            GuardianResponse g = GuardianResponse.from(list.get(i));
            rows.add(new String[] {
                    String.valueOf(i + 1),
                    nvl(g.fullName()),
                    nvl(g.fullNameEn()),
                    nvl(g.phone()),
                    nvl(g.altPhone()),
                    nvl(g.email()),
                    nvl(g.occupation()),
                    nvl(g.nid()),
                    nvl(g.address())
            });
        }
        return buildWorkbook("অভিভাবক তালিকা",
                new String[] {"ক্রম", "নাম", "ইংরেজি নাম", "মোবাইল", "বিকল্প মোবাইল", "ইমেইল", "পেশা", "এনআইডি", "ঠিকানা"},
                rows);
    }

    // ---------- Excel বানানোর সাধারণ অংশ ----------

    private byte[] buildWorkbook(String sheetName, String[] headers, List<Object[]> rows) {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(safeSheetName(sheetName));

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.DARK_TEAL.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            setBorders(headerStyle);

            CellStyle dataStyle = workbook.createCellStyle();
            dataStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            dataStyle.setWrapText(true);
            setBorders(dataStyle);

            Map<String, CellStyle> numberStyles = new HashMap<>();

            Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(26);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            for (int r = 0; r < rows.size(); r++) {
                Row row = sheet.createRow(r + 1);
                row.setHeightInPoints(20);
                Object[] values = rows.get(r);
                for (int c = 0; c < headers.length; c++) {
                    Cell cell = row.createCell(c);
                    Object raw = c < values.length ? values[c] : null;
                    if (raw instanceof NumericValue number) {
                        cell.setCellValue(number.value().doubleValue());
                        cell.setCellStyle(numberStyle(workbook, numberStyles, number.format()));
                    } else {
                        cell.setCellValue(raw == null ? "" : raw.toString());
                        cell.setCellStyle(dataStyle);
                    }
                }
            }

            for (int c = 0; c < headers.length; c++) {
                sheet.autoSizeColumn(c);
                int width = sheet.getColumnWidth(c);
                sheet.setColumnWidth(c, Math.min(Math.max(width + 800, 2800), 12000));
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "এক্সেল ফাইল তৈরিতে ব্যর্থ হয়েছে");
        }
    }

    private static CellStyle numberStyle(Workbook workbook, Map<String, CellStyle> styles, String format) {
        return styles.computeIfAbsent(format, f -> {
            CellStyle style = workbook.createCellStyle();
            style.setVerticalAlignment(VerticalAlignment.CENTER);
            style.setWrapText(true);
            setBorders(style);
            style.setDataFormat(workbook.createDataFormat().getFormat(f));
            return style;
        });
    }

    private static NumericValue moneyValue(BigDecimal value) {
        return new NumericValue(value == null ? BigDecimal.ZERO : value, "#,##0.00");
    }

    private static NumericValue countValue(long value) {
        return new NumericValue(BigDecimal.valueOf(value), "0");
    }

    private static NumericValue percentValue(BigDecimal value) {
        return new NumericValue(value == null ? BigDecimal.ZERO : value.movePointLeft(2), "0.00%");
    }

    private static String safeSheetName(String title) {
        String clean = title == null ? "" : title.replaceAll("[\\\\/?*\\[\\]:]", " ").replaceAll("\\s+", " ").trim();
        if (clean.isEmpty()) {
            return "Sheet1";
        }
        if (clean.length() <= 31) {
            return clean;
        }
        String cut = clean.substring(0, 31);
        int lastSpace = cut.lastIndexOf(' ');
        if (lastSpace > 0) {
            cut = cut.substring(0, lastSpace);
        }
        cut = cut.trim();
        return cut.isEmpty() ? clean.substring(0, 31) : cut;
    }

    private static void setBorders(CellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }

    private static String nvl(String value) {
        return value == null ? "" : value;
    }

}
