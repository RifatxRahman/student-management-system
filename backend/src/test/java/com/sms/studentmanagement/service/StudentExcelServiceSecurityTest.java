package com.sms.studentmanagement.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.sms.studentmanagement.dto.ExcelDtos.StudentImportResult;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.GuardianRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.StudentGuardianRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

/**
 * SEC-12: uploaded Excel ফাইলের যাচাই — ভুয়া ফাইল, zip-bomb ও বিশাল row সংখ্যা।
 */
@ExtendWith(MockitoExtension.class)
class StudentExcelServiceSecurityTest {

    @Mock StudentRepository studentRepository;
    @Mock GuardianRepository guardianRepository;
    @Mock StudentGuardianRepository studentGuardianRepository;
    @Mock EnrollmentRepository enrollmentRepository;
    @Mock AcademicSessionRepository sessionRepository;
    @Mock SchoolClassRepository classRepository;
    @Mock SectionRepository sectionRepository;
    @Mock StudentCodeGenerator codeGenerator;
    @Mock AuditService auditService;

    private StudentExcelService service;

    @BeforeEach
    void setUp() {
        service = new StudentExcelService(studentRepository, guardianRepository, studentGuardianRepository,
                enrollmentRepository, sessionRepository, classRepository, sectionRepository, codeGenerator,
                auditService);
    }

    @Test
    void rejectsPlainTextFileBeforeTouchingDatabase() {
        MockMultipartFile file = new MockMultipartFile("file", "students.xlsx", "text/plain",
                "<html>not an excel</html>".getBytes(StandardCharsets.UTF_8));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.bulkImport(file, 1L, 2L, null));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertTrue(ex.getMessage().contains("এক্সেল (.xlsx) নয়"), ex.getMessage());
        verifyNoInteractions(sessionRepository, classRepository, studentRepository, auditService);
    }

    @Test
    void rejectsFileLargerThanTenMegabytes() {
        byte[] big = new byte[11 * 1024 * 1024];
        big[0] = 0x50;
        big[1] = 0x4B;
        big[2] = 0x03;
        big[3] = 0x04;

        ApiException ex = assertThrows(ApiException.class, () -> service.bulkImport(
                new MockMultipartFile("file", "big.xlsx", "application/vnd.ms-excel", big), 1L, 2L, null));

        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, ex.getStatus());
        verifyNoInteractions(sessionRepository);
    }

    @Test
    void rejectsZipBombWithoutLeakingInternals() throws IOException {
        stubSessionAndClass(1L, 2L);

        ApiException ex = assertThrows(ApiException.class, () -> service.bulkImport(
                new MockMultipartFile("file", "bomb.xlsx", "application/vnd.ms-excel", zipBomb()), 1L, 2L, null));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertTrue(ex.getMessage().contains("পড়া যায়নি"), ex.getMessage());
        // SEC-04: ভেতরের exception message বা class নাম বাইরে যাওয়া চলবে না।
        assertFalse(ex.getMessage().contains("java."), ex.getMessage());
        assertFalse(ex.getMessage().contains("Zip"), ex.getMessage());
        assertFalse(ex.getMessage().contains("Exception"), ex.getMessage());
    }

    @Test
    void rejectsWorkbookWithTooManyRows() throws IOException {
        stubSessionAndClass(1L, 2L);

        ApiException ex = assertThrows(ApiException.class, () -> service.bulkImport(
                new MockMultipartFile("file", "rows.xlsx", "application/vnd.ms-excel", workbookWithRows(2001)),
                1L, 2L, null));

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
        assertTrue(ex.getMessage().contains("2000"), ex.getMessage());
    }

    @Test
    void acceptsRealExcelAndReportsRowErrors() throws IOException {
        stubSessionAndClass(1L, 2L);

        StudentImportResult result = service.bulkImport(
                new MockMultipartFile("file", "students.xlsx", "application/vnd.ms-excel", workbookWithRows(1)),
                1L, 2L, null);

        // ফাইল যাচাই পার হয়েছে; শাখা খালি ও ডিফল্ট সেকশন নেই — তাই একটাই row error।
        assertEquals(1, result.totalRows());
        assertEquals(1, result.failureCount());
        assertEquals(0, result.successCount());
        assertTrue(result.errors().get(0).reason().contains("কোনো সেকশন"), result.errors().get(0).reason());
    }

    private void stubSessionAndClass(long sessionId, long classId) {
        AcademicSession session = new AcademicSession();
        session.setId(sessionId);
        session.setName("2026");
        session.setActive(true);
        session.setLocked(false);
        session.setStartDate(LocalDate.of(2020, 1, 1));
        session.setEndDate(LocalDate.of(2035, 12, 31));
        when(sessionRepository.findById(sessionId)).thenReturn(Optional.of(session));

        SchoolClass schoolClass = new SchoolClass();
        schoolClass.setId(classId);
        schoolClass.setName("Class 6");
        schoolClass.setActive(true);
        when(classRepository.findById(classId)).thenReturn(Optional.of(schoolClass));
    }

    /** একটা ফাঁপা workbook — ভেতরে ৫০MB শূন্য বাইট, compressed হয়ে কয়েক KB। */
    private byte[] zipBomb() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("xl/workbook.xml"));
            byte[] zeros = new byte[1024 * 1024];
            for (int i = 0; i < 50; i++) {
                zip.write(zeros);
            }
            zip.closeEntry();
        }
        return out.toByteArray();
    }

    /** হেডার row + dataRows সংখ্যক data row। */
    private byte[] workbookWithRows(int dataRows) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("students");
            Row header = sheet.createRow(0);
            header.createCell(0).setCellValue("name");
            for (int i = 1; i <= dataRows; i++) {
                Row row = sheet.createRow(i);
                row.createCell(0).setCellValue("Student " + i);
                row.createCell(1).setCellValue("MALE");
                row.createCell(2).setCellValue("2012-05-15");
                row.createCell(5).setCellValue("Guardian " + i);
                row.createCell(6).setCellValue("01711223344");
                row.createCell(7).setCellValue("FATHER");
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }
}
