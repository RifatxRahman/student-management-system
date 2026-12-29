package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.AccountDtos.AccountsSummaryResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListResponse;
import com.sms.studentmanagement.dto.DocumentPrintDtos.DueListStudentRow;
import com.sms.studentmanagement.dto.FeeDtos.FeeStructureResponse;
import com.sms.studentmanagement.dto.PeopleDtos.TeacherResponse;
import com.sms.studentmanagement.entity.FeeFrequency;
import com.sms.studentmanagement.entity.Guardian;
import com.sms.studentmanagement.repository.GuardianRepository;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

class ReportExportServiceTest {

    FeeStructureService feeStructureService;
    DocumentPrintService documentPrintService;
    AccountsService accountsService;
    TeacherService teacherService;
    GuardianRepository guardianRepository;
    ReportExportService service;

    @BeforeEach
    void setUp() {
        feeStructureService = mock(FeeStructureService.class);
        documentPrintService = mock(DocumentPrintService.class);
        accountsService = mock(AccountsService.class);
        teacherService = mock(TeacherService.class);
        guardianRepository = mock(GuardianRepository.class);
        service = new ReportExportService(
                feeStructureService, documentPrintService, accountsService, teacherService, guardianRepository);
    }

    @Test
    void feeStructureWorkbookHasHeaderAndRow() throws Exception {
        when(feeStructureService.listFeeStructures(1L, 4L)).thenReturn(List.of(new FeeStructureResponse(
                1L, 1L, "2026", 4L, "Play", 7L, "মাসিক বেতন", "TUI", new BigDecimal("800.00"),
                FeeFrequency.MONTHLY, "মাসিক", 10, "নিয়মিত", true)));

        Sheet sheet = sheet(service.exportFeeStructures(1L, 4L));

        assertEquals("ক্রম", sheet.getRow(0).getCell(0).getStringCellValue());
        assertEquals("ফি খাত", sheet.getRow(0).getCell(3).getStringCellValue());
        Row row = sheet.getRow(1);
        assertEquals("Play", row.getCell(2).getStringCellValue());
        assertEquals(CellType.NUMERIC, row.getCell(0).getCellType());
        assertEquals(1.0, row.getCell(0).getNumericCellValue(), 0.001);
        assertEquals(CellType.NUMERIC, row.getCell(5).getCellType());
        assertEquals(800.00, row.getCell(5).getNumericCellValue(), 0.001);
        assertEquals(CellType.NUMERIC, row.getCell(7).getCellType());
        assertEquals(10.0, row.getCell(7).getNumericCellValue(), 0.001);
        assertEquals("সক্রিয়", row.getCell(9).getStringCellValue());
    }

    @Test
    void feeStructureAmountWorksInExcelSumFormula() throws Exception {
        when(feeStructureService.listFeeStructures(1L, 4L)).thenReturn(List.of(new FeeStructureResponse(
                1L, 1L, "2026", 4L, "Play", 7L, "মাসিক বেতন", "TUI", new BigDecimal("800.00"),
                FeeFrequency.MONTHLY, "মাসিক", 10, "নিয়মিত", true)));

        byte[] bytes = service.exportFeeStructures(1L, 4L);
        try (Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            Sheet sheet = workbook.getSheetAt(0);
            sheet.getRow(1).createCell(10).setCellFormula("SUM(F2:F2)");
            assertEquals(800.00,
                    workbook.getCreationHelper().createFormulaEvaluator()
                            .evaluate(sheet.getRow(1).getCell(10)).getNumberValue(),
                    0.001);
        }
    }

    @Test
    void dueListWorkbookKeepsAllColumnsAndTotalsRow() throws Exception {
        List<BigDecimal> monthly = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            monthly.add(i == 0 ? new BigDecimal("100.00") : BigDecimal.ZERO);
        }
        List<BigDecimal> totals = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            totals.add(i == 0 ? new BigDecimal("100.00") : BigDecimal.ZERO);
        }
        dueListResponse(true, new DueListStudentRow(
                1L, "2026-00001", "রহিম", false, "01711000001", "A", 1, monthly,
                new BigDecimal("50.00"), new BigDecimal("150.00")), totals, new BigDecimal("150.00"));

        Sheet sheet = sheet(service.exportDueList(1L, 4L, null, "2026", true));

        Row header = sheet.getRow(0);
        assertEquals(20, header.getLastCellNum());
        assertEquals("জানুয়ারি", header.getCell(6).getStringCellValue());
        assertEquals("ডিসেম্বর", header.getCell(17).getStringCellValue());
        assertEquals("অন্যান্য বকেয়া (৳)", header.getCell(18).getStringCellValue());
        assertEquals("মোট বকেয়া (৳)", header.getCell(19).getStringCellValue());
        for (int c = 0; c < 20; c++) {
            assertFalse(header.getCell(c).getStringCellValue().isBlank(), "ফাঁকা হেডার কলাম: " + c);
        }
        Row data = sheet.getRow(1);
        assertEquals("রহিম", data.getCell(3).getStringCellValue());
        assertEquals(CellType.NUMERIC, data.getCell(0).getCellType());
        assertEquals(1.0, data.getCell(0).getNumericCellValue(), 0.001);
        assertEquals(CellType.NUMERIC, data.getCell(1).getCellType());
        assertEquals(1.0, data.getCell(1).getNumericCellValue(), 0.001);
        assertEquals(CellType.NUMERIC, data.getCell(6).getCellType());
        assertEquals(100.00, data.getCell(6).getNumericCellValue(), 0.001);
        assertEquals(CellType.NUMERIC, data.getCell(18).getCellType());
        assertEquals(50.00, data.getCell(18).getNumericCellValue(), 0.001);
        assertEquals(CellType.NUMERIC, data.getCell(19).getCellType());
        assertEquals(150.00, data.getCell(19).getNumericCellValue(), 0.001);
        Row total = sheet.getRow(2);
        assertEquals("সর্বমোট", total.getCell(0).getStringCellValue());
        assertEquals(CellType.NUMERIC, total.getCell(6).getCellType());
        assertEquals(100.00, total.getCell(6).getNumericCellValue(), 0.001);
        assertEquals(CellType.NUMERIC, total.getCell(19).getCellType());
        assertEquals(150.00, total.getCell(19).getNumericCellValue(), 0.001);
    }

    @Test
    void dueListPassesOnlyWithDueFilterAndShortensSheetNameCleanly() throws Exception {
        List<BigDecimal> zero = new ArrayList<>();
        List<BigDecimal> totals = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            zero.add(BigDecimal.ZERO);
            totals.add(BigDecimal.ZERO);
        }
        DueListStudentRow row = new DueListStudentRow(
                2L, "2026-00002", "করিম", false, "01711000002", "A", 2, zero,
                BigDecimal.ZERO, BigDecimal.ZERO);
        when(documentPrintService.getDueList(1L, 4L, null, "2026", false, null, null))
                .thenReturn(new DueListResponse(
                        null, null, "2026", "Play", "সব শাখা", null, null, "2026",
                        List.of(row), totals, BigDecimal.ZERO));

        Sheet sheet = sheet(service.exportDueList(1L, 4L, null, "2026", false));

        verify(documentPrintService).getDueList(1L, 4L, null, "2026", false, null, null);
        assertEquals("করিম", sheet.getRow(1).getCell(3).getStringCellValue());
        assertEquals("সর্বমোট", sheet.getRow(2).getCell(0).getStringCellValue());
        assertTrue(sheet.getSheetName().length() <= 31);
        assertEquals("বকেয়া তালিকা — Play সব শাখা", sheet.getSheetName());
    }

    @Test
    void monthlyStatementContainsIncomeExpenseAndNet() throws Exception {
        when(accountsService.getAccountsSummary(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)))
                .thenReturn(new AccountsSummaryResponse(
                        LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
                        new BigDecimal("5000.00"), new BigDecimal("3000.00"),
                        new BigDecimal("2000.00"), true, new BigDecimal("400.00"),
                        3, 2, null, null));

        Sheet sheet = sheet(service.exportMonthlyStatement(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)));

        assertEquals("মাসিক আয়-ব্যয় স্টেটমেন্ট", sheet.getSheetName());
        assertEquals("মোট আয় (৳)", sheet.getRow(2).getCell(0).getStringCellValue());
        assertEquals(CellType.NUMERIC, sheet.getRow(2).getCell(1).getCellType());
        assertEquals(5000.00, sheet.getRow(2).getCell(1).getNumericCellValue(), 0.001);
        assertEquals("মোট ব্যয় (৳)", sheet.getRow(3).getCell(0).getStringCellValue());
        assertEquals(3000.00, sheet.getRow(3).getCell(1).getNumericCellValue(), 0.001);
        assertEquals("উদ্বৃত্ত (৳)", sheet.getRow(4).getCell(0).getStringCellValue());
        assertEquals(2000.00, sheet.getRow(4).getCell(1).getNumericCellValue(), 0.001);
        assertEquals(400.00, sheet.getRow(5).getCell(1).getNumericCellValue(), 0.001);
        assertEquals(3.0, sheet.getRow(6).getCell(1).getNumericCellValue(), 0.001);
        assertEquals(2.0, sheet.getRow(7).getCell(1).getNumericCellValue(), 0.001);
    }

    @Test
    void teacherAndGuardianListsExportRows() throws Exception {
        when(teacherService.list()).thenReturn(List.of(new TeacherResponse(
                1L, "EMP-01", null, "t1", "শিক্ষক ক", "01711000001", "t@example.com",
                "সহকারী শিক্ষক", "বিএ", LocalDate.of(2020, 1, 1), null, "ঢাকা", true)));
        Guardian guardian = new Guardian();
        guardian.setId(5L);
        guardian.setFullName("অভিভাবক খ");
        guardian.setPhone("01711000005");
        when(guardianRepository.findAll(any(Sort.class))).thenReturn(List.of(guardian));

        Sheet teacherSheet = sheet(service.exportTeachers());
        assertEquals("শিক্ষক তালিকা", teacherSheet.getSheetName());
        assertEquals("শিক্ষক ক", teacherSheet.getRow(1).getCell(2).getStringCellValue());

        Sheet guardianSheet = sheet(service.exportGuardians());
        assertEquals("অভিভাবক তালিকা", guardianSheet.getSheetName());
        assertEquals("অভিভাবক খ", guardianSheet.getRow(1).getCell(1).getStringCellValue());
        assertEquals("01711000005", guardianSheet.getRow(1).getCell(3).getStringCellValue());
    }

    private void dueListResponse(boolean onlyWithDue, DueListStudentRow row,
            List<BigDecimal> monthlyTotals, BigDecimal grandTotal) {
        when(documentPrintService.getDueList(1L, 4L, null, "2026", onlyWithDue, null, null))
                .thenReturn(new DueListResponse(
                        null, null, "2026", "Play", "A", null, null, "2026",
                        List.of(row), monthlyTotals, grandTotal));
    }

    private static Sheet sheet(byte[] bytes) throws Exception {
        assertTrue(bytes.length > 0, "এক্সেল ফাইল খালি");
        Workbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes));
        try {
            return workbook.getSheetAt(0);
        } finally {
            workbook.close();
        }
    }
}
