package com.sms.studentmanagement.service;

import com.sms.studentmanagement.dto.FeeCollectionDtos.ApplyFineRequest;
import com.sms.studentmanagement.dto.FeeCollectionDtos.BulkInvoiceRequest;
import com.sms.studentmanagement.dto.FeeCollectionDtos.BulkInvoiceResponse;
import com.sms.studentmanagement.dto.FeeCollectionDtos.CustomInvoiceItemRequest;
import com.sms.studentmanagement.dto.FeeCollectionDtos.CustomInvoiceRequest;
import com.sms.studentmanagement.dto.FeeCollectionDtos.InvoiceResponse;
import com.sms.studentmanagement.dto.FeeCollectionDtos.PaymentCollectionRequest;
import com.sms.studentmanagement.dto.FeeCollectionDtos.PaymentReceiptResponse;
import com.sms.studentmanagement.dto.FeeCollectionDtos.StudentWaiverRequest;
import com.sms.studentmanagement.dto.FeeCollectionDtos.StudentWaiverResponse;
import com.sms.studentmanagement.dto.PageResponse;
import com.sms.studentmanagement.entity.AcademicSession;
import com.sms.studentmanagement.entity.Enrollment;
import com.sms.studentmanagement.entity.EnrollmentStatus;
import com.sms.studentmanagement.entity.FeeFrequency;
import com.sms.studentmanagement.entity.FeeHead;
import com.sms.studentmanagement.entity.FeePayment;
import com.sms.studentmanagement.entity.FeeStructure;
import com.sms.studentmanagement.entity.Invoice;
import com.sms.studentmanagement.entity.InvoiceItem;
import com.sms.studentmanagement.entity.InvoiceStatus;
import com.sms.studentmanagement.entity.SchoolClass;
import com.sms.studentmanagement.entity.Section;
import com.sms.studentmanagement.entity.Student;
import com.sms.studentmanagement.entity.StudentWaiver;
import com.sms.studentmanagement.entity.WaiverType;
import com.sms.studentmanagement.exception.ApiException;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.AcademicSessionRepository;
import com.sms.studentmanagement.repository.EnrollmentRepository;
import com.sms.studentmanagement.repository.FeeHeadRepository;
import com.sms.studentmanagement.repository.FeePaymentRepository;
import com.sms.studentmanagement.repository.FeeStructureRepository;
import com.sms.studentmanagement.repository.InvoiceItemRepository;
import com.sms.studentmanagement.repository.InvoiceRepository;
import com.sms.studentmanagement.repository.SchoolClassRepository;
import com.sms.studentmanagement.repository.SectionRepository;
import com.sms.studentmanagement.repository.StudentRepository;
import com.sms.studentmanagement.repository.StudentWaiverRepository;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FeeCollectionService {

    /** PERF-02: এক পাতায় সর্বোচ্চ কত ইনভয়েস পাঠানো যায়। */
    private static final int MAX_PAGE_SIZE = 200;

    private final StudentWaiverRepository waiverRepository;
    private final InvoiceRepository invoiceRepository;
    private final InvoiceItemRepository invoiceItemRepository;
    private final FeePaymentRepository paymentRepository;
    private final FeeHeadRepository feeHeadRepository;
    private final FeeStructureRepository feeStructureRepository;
    private final StudentRepository studentRepository;
    private final AcademicSessionRepository sessionRepository;
    private final SchoolClassRepository classRepository;
    private final SectionRepository sectionRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final AuditService auditService;

    /**
     * মাসিক ক্রমিক রসিদ নম্বর। receipt_sequences সারি লক করে বাড়ানো হয়,
     * তাই সমান্তরাল পেমেন্টেও একই নম্বর দুবার আসে না।
     */
    private String nextReceiptNumber(String monthPrefix) {
        paymentRepository.ensureReceiptSequence(monthPrefix);
        long next = paymentRepository.lockReceiptSequence(monthPrefix) + 1;
        paymentRepository.setReceiptSequence(monthPrefix, next);
        return String.format("REC-%s-%05d", monthPrefix, next);
    }

    /**
     * মাসিক ক্রমিক invoice নম্বর। invoice_sequences টেবিলের সারি এক atomic statement-এ
     * বাড়ানো হয়, তাই সমান্তরাল bulk/custom invoice-এ একই নম্বর দুবার আসে না।
     * MySQL-এর LAST_INSERT_ID() connection-ভিত্তিক, তাই increment আর ওই মান পড়া
     * একই transaction-এ (একই connection-এ) হতেই হবে — repository মেথডগুলো
     * transaction না থাকলে ব্যর্থ করে (MANDATORY)।
     */
    String nextInvoiceNumber(String monthPrefix) {
        invoiceRepository.incrementInvoiceSequence(monthPrefix);
        long next = invoiceRepository.lastInsertedSequence();
        return String.format("INV-%s-%05d", monthPrefix, next);
    }
    private final NotificationService notificationService;

    // ==================== 1. Student Waiver Operations ====================

    @Transactional(readOnly = true)
    /** PERF-02: ওয়েভার তালিকা পাতা ভাগে। ডিফল্ট ৫০টি, সর্বোচ্চ ২০০টি। */
    public PageResponse<StudentWaiverResponse> searchWaiverPage(
            Long studentId, Long sessionId, int page, int size) {
        boolean activeOnly = studentId != null && sessionId != null;
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<StudentWaiver> result = waiverRepository.searchPage(studentId, sessionId, activeOnly, pageable);
        return PageResponse.of(result, result.stream().map(StudentWaiverResponse::from).toList());
    }

    @Transactional
    public StudentWaiverResponse createOrUpdateWaiver(StudentWaiverRequest request) {
        Student student = studentRepository.findById(request.studentId())
                .orElseThrow(() -> new NotFoundException("শিক্ষার্থী পাওয়া যায়নি: " + request.studentId()));
        AcademicSession session = sessionRepository.findById(request.sessionId())
                .orElseThrow(() -> new NotFoundException("শিক্ষাবর্ষ পাওয়া যায়নি: " + request.sessionId()));
        FeeHead feeHead = feeHeadRepository.findById(request.feeHeadId())
                .orElseThrow(() -> new NotFoundException("ফি খাত পাওয়া যায়নি: " + request.feeHeadId()));

        BigDecimal scaledDiscount = request.discountValue().setScale(2, RoundingMode.HALF_UP);
        if (request.discountType() == WaiverType.PERCENTAGE
                && (scaledDiscount.compareTo(BigDecimal.ZERO) < 0 || scaledDiscount.compareTo(BigDecimal.valueOf(100)) > 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "শতকরা ছাড় ০% হতে ১০০% এর মধ্যে হতে হবে।");
        }

        Optional<StudentWaiver> existingOpt = waiverRepository.findByStudentIdAndSessionIdAndFeeHeadId(
                student.getId(), session.getId(), feeHead.getId());

        StudentWaiver waiver;
        if (existingOpt.isPresent()) {
            waiver = existingOpt.get();
        } else {
            waiver = new StudentWaiver();
            waiver.setStudent(student);
            waiver.setSession(session);
            waiver.setFeeHead(feeHead);
        }

        waiver.setDiscountType(request.discountType());
        waiver.setDiscountValue(scaledDiscount);
        waiver.setReason(request.reason() != null ? request.reason().trim() : null);
        waiver.setActive(request.active() == null || request.active());

        StudentWaiver saved = waiverRepository.save(waiver);
        auditService.log("STUDENT_WAIVER_SET", "STUDENT_WAIVER", saved.getId(),
                student.getFullName() + " (" + student.getStudentCode() + ") | " + feeHead.getName()
                        + " | ছাড়: " + saved.getDiscountValue() + (saved.getDiscountType() == WaiverType.PERCENTAGE ? "%" : "৳"));
        return StudentWaiverResponse.from(saved);
    }

    @Transactional
    public void deleteWaiver(Long id) {
        StudentWaiver w = waiverRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("ওয়েভার রেকর্ড পাওয়া যায়নি: " + id));
        waiverRepository.delete(w);
        auditService.log("STUDENT_WAIVER_DELETED", "STUDENT_WAIVER", id,
                w.getStudent().getFullName() + " | " + w.getFeeHead().getName());
    }

    // ==================== 2. Bulk Invoice Generation ====================

    @Transactional
    public BulkInvoiceResponse generateBulkInvoices(BulkInvoiceRequest request) {
        AcademicSession session = sessionRepository.findById(request.sessionId())
                .orElseThrow(() -> new NotFoundException("শিক্ষাবর্ষ পাওয়া যায়নি: " + request.sessionId()));
        SchoolClass schoolClass = classRepository.findById(request.classId())
                .orElseThrow(() -> new NotFoundException("শ্রেণি পাওয়া যায়নি: " + request.classId()));

        List<Enrollment> enrollments;
        if (request.sectionId() != null) {
            enrollments = enrollmentRepository.findInSection(
                    request.sectionId(), request.issueDate(), request.dueDate());
        } else {
            enrollments = enrollmentRepository.findInClassAndSession(
                    session.getId(), schoolClass.getId(), EnrollmentStatus.ACTIVE);
        }

        if (enrollments.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "এই শ্রেণি/সেকশনে কোনো সক্রিয় শিক্ষার্থী পাওয়া যায়নি।");
        }

        // ফি কাঠামো সংগ্রহ
        List<FeeStructure> classStructures = feeStructureRepository.findBySessionIdAndSchoolClassId(
                session.getId(), schoolClass.getId());

        List<FeeStructure> applicableStructures = new ArrayList<>();
        if (request.feeHeadIds() != null && !request.feeHeadIds().isEmpty()) {
            for (int i = 0; i < classStructures.size(); i++) {
                FeeStructure fs = classStructures.get(i);
                if (fs.isActive() && request.feeHeadIds().contains(fs.getFeeHead().getId())) {
                    applicableStructures.add(fs);
                }
            }
        } else {
            // ডিফল্ট: মাসিক বেতন ও সংশ্লিষ্ট চার্জ
            for (int i = 0; i < classStructures.size(); i++) {
                FeeStructure fs = classStructures.get(i);
                if (fs.isActive() && fs.getFrequency() == FeeFrequency.MONTHLY) {
                    applicableStructures.add(fs);
                }
            }
        }

        if (applicableStructures.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    schoolClass.getName() + " শ্রেণির জন্য কোনো প্রযোজ্য ফি কাঠামো পাওয়া যায়নি। প্রথমে ফি কাঠামো সেট করুন।");
        }

        String monthPrefix = request.billingMonth().replace("-", "");

        int generatedCount = 0;
        int skippedCount = 0;
        BigDecimal totalBilled = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (int i = 0; i < enrollments.size(); i++) {
            Enrollment enr = enrollments.get(i);
            Student student = enr.getStudent();

            // ডুপ্লিকেট ইনভয়েস প্রিভেনশন
            if (invoiceRepository.existsByStudentIdAndSessionIdAndBillingMonthAndTitle(
                    student.getId(), session.getId(), request.billingMonth(), request.title().trim())) {
                skippedCount++;
                continue;
            }

            // শিক্ষার্থীর সেশন ওয়েভার
            List<StudentWaiver> studentWaivers = waiverRepository.findActiveByStudentAndSession(
                    student.getId(), session.getId());

            Invoice invoice = new Invoice();
            invoice.setInvoiceNumber(nextInvoiceNumber(monthPrefix));
            invoice.setStudent(student);
            invoice.setSession(session);
            invoice.setSchoolClass(enr.getSchoolClass());
            invoice.setSection(enr.getSection());
            invoice.setTitle(request.title().trim());
            invoice.setBillingMonth(request.billingMonth().trim());
            invoice.setIssueDate(request.issueDate());
            invoice.setDueDate(request.dueDate());

            BigDecimal subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal totalWaiver = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            for (int j = 0; j < applicableStructures.size(); j++) {
                FeeStructure fs = applicableStructures.get(j);
                BigDecimal baseAmt = fs.getAmount().setScale(2, RoundingMode.HALF_UP);

                // ওয়েভার গণনা
                BigDecimal itemWaiver = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
                for (int k = 0; k < studentWaivers.size(); k++) {
                    StudentWaiver sw = studentWaivers.get(k);
                    if (sw.getFeeHead().getId().equals(fs.getFeeHead().getId())) {
                        if (sw.getDiscountType() == WaiverType.PERCENTAGE) {
                            itemWaiver = baseAmt.multiply(sw.getDiscountValue())
                                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
                        } else {
                            itemWaiver = sw.getDiscountValue().min(baseAmt).setScale(2, RoundingMode.HALF_UP);
                        }
                        break;
                    }
                }

                BigDecimal netAmt = baseAmt.subtract(itemWaiver).setScale(2, RoundingMode.HALF_UP);

                InvoiceItem item = new InvoiceItem();
                item.setFeeHead(fs.getFeeHead());
                item.setFeeHeadName(fs.getFeeHead().getName());
                item.setAmount(baseAmt);
                item.setWaiverAmount(itemWaiver);
                item.setNetAmount(netAmt);
                invoice.addItem(item);

                subtotal = subtotal.add(baseAmt);
                totalWaiver = totalWaiver.add(itemWaiver);
            }

            BigDecimal net = subtotal.subtract(totalWaiver).setScale(2, RoundingMode.HALF_UP);
            invoice.setSubtotalAmount(subtotal);
            invoice.setWaiverAmount(totalWaiver);
            invoice.setFineAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            invoice.setNetAmount(net);
            invoice.setPaidAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            invoice.setDueAmount(net);
            invoice.setStatus(net.compareTo(BigDecimal.ZERO) == 0 ? InvoiceStatus.PAID : InvoiceStatus.UNPAID);

            invoiceRepository.save(invoice);
            totalBilled = totalBilled.add(net);
            generatedCount++;
        }

        auditService.log("INVOICES_BULK_GENERATED", "INVOICE", session.getId(),
                schoolClass.getName() + " | মাস: " + request.billingMonth() + " | তৈরি: "
                        + generatedCount + " টি, স্কিপ: " + skippedCount + " টি, মোট টাকা: ৳" + totalBilled);

        return new BulkInvoiceResponse(enrollments.size(), generatedCount, skippedCount, totalBilled);
    }

    // ==================== 3. Custom / Single Student Invoice ====================

    @Transactional
    public InvoiceResponse createCustomInvoice(CustomInvoiceRequest request) {
        Student student = studentRepository.findById(request.studentId())
                .orElseThrow(() -> new NotFoundException("শিক্ষার্থী পাওয়া যায়নি: " + request.studentId()));
        AcademicSession session = sessionRepository.findById(request.sessionId())
                .orElseThrow(() -> new NotFoundException("শিক্ষাবর্ষ পাওয়া যায়নি: " + request.sessionId()));

        List<Enrollment> enrollments = enrollmentRepository.findForStudents(
                List.of(student.getId()), session.getId(), EnrollmentStatus.ACTIVE);
        if (enrollments.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "উক্ত শিক্ষাবর্ষে শিক্ষার্থীর কোনো সক্রিয় শ্রেণিভর্তি পাওয়া যায়নি।");
        }
        Enrollment currentEnrollment = enrollments.get(0);

        if (invoiceRepository.existsByStudentIdAndSessionIdAndBillingMonthAndTitle(
                student.getId(), session.getId(), request.billingMonth(), request.title().trim())) {
            throw new ApiException(HttpStatus.CONFLICT, "এই শিরোনাম ও বিলিং মাসের একটি ইনভয়েস ইতিমধ্যে বিদ্যমান।");
        }

        String monthPrefix = request.billingMonth().replace("-", "");

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(nextInvoiceNumber(monthPrefix));
        invoice.setStudent(student);
        invoice.setSession(session);
        invoice.setSchoolClass(currentEnrollment.getSchoolClass());
        invoice.setSection(currentEnrollment.getSection());
        invoice.setTitle(request.title().trim());
        invoice.setBillingMonth(request.billingMonth().trim());
        invoice.setIssueDate(request.issueDate());
        invoice.setDueDate(request.dueDate());
        invoice.setNotes(request.notes() != null ? request.notes().trim() : null);

        BigDecimal subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalWaiver = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        List<CustomInvoiceItemRequest> items = request.items();
        for (int i = 0; i < items.size(); i++) {
            CustomInvoiceItemRequest itemReq = items.get(i);
            FeeHead feeHead = feeHeadRepository.findById(itemReq.feeHeadId())
                    .orElseThrow(() -> new NotFoundException("ফি খাত পাওয়া যায়নি: " + itemReq.feeHeadId()));

            BigDecimal baseAmt = itemReq.amount().setScale(2, RoundingMode.HALF_UP);
            BigDecimal waiverAmt = itemReq.waiverAmount() != null
                    ? itemReq.waiverAmount().setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal netAmt = baseAmt.subtract(waiverAmt).setScale(2, RoundingMode.HALF_UP);

            InvoiceItem it = new InvoiceItem();
            it.setFeeHead(feeHead);
            it.setFeeHeadName(feeHead.getName());
            it.setAmount(baseAmt);
            it.setWaiverAmount(waiverAmt);
            it.setNetAmount(netAmt);
            invoice.addItem(it);

            subtotal = subtotal.add(baseAmt);
            totalWaiver = totalWaiver.add(waiverAmt);
        }

        BigDecimal net = subtotal.subtract(totalWaiver).setScale(2, RoundingMode.HALF_UP);
        invoice.setSubtotalAmount(subtotal);
        invoice.setWaiverAmount(totalWaiver);
        invoice.setFineAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        invoice.setNetAmount(net);
        invoice.setPaidAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        invoice.setDueAmount(net);
        invoice.setStatus(net.compareTo(BigDecimal.ZERO) == 0 ? InvoiceStatus.PAID : InvoiceStatus.UNPAID);

        Invoice saved = invoiceRepository.save(invoice);
        auditService.log("CUSTOM_INVOICE_CREATED", "INVOICE", saved.getId(),
                student.getFullName() + " | " + saved.getInvoiceNumber() + " | মোট: ৳" + saved.getNetAmount());

        return InvoiceResponse.from(saved);
    }

    // ==================== 4. Fee Payment Collection ====================

    @Transactional
    public PaymentReceiptResponse collectPayment(PaymentCollectionRequest request, String currentUsername) {
        // সারি লক নেওয়া (ট্রানজেকশন শেষ না হওয়া পর্যন্ত): সমান্তরাল পেমেন্ট এক এক করে চলবে
        invoiceRepository.lockById(request.invoiceId());
        Invoice invoice = invoiceRepository.findByIdWithDetails(request.invoiceId())
                .orElseThrow(() -> new NotFoundException("ইনভয়েস পাওয়া যায়নি: " + request.invoiceId()));

        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "বাতিলকৃত ইনভয়েসে পেমেন্ট গ্রহণ সম্ভব নয়।");
        }
        if (invoice.getStatus() == InvoiceStatus.PAID) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "এই ইনভয়েসের ফি সম্পূর্ণ পরিশোধিত, কোনো বকেয়া নেই।");
        }

        BigDecimal payAmt = request.amount().setScale(2, RoundingMode.HALF_UP);
        if (payAmt.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "পরিশোধের পরিমাণ অবশ্যই ০ টাকার বেশি হতে হবে।");
        }
        if (payAmt.compareTo(invoice.getDueAmount()) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "প্রদেয় পরিমাণ মোট বকেয়ার (৳" + invoice.getDueAmount() + ") চেয়ে বেশি হতে পারে না।");
        }

        String monthPrefix = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMM"));
        String receiptNumber = nextReceiptNumber(monthPrefix);

        FeePayment payment = new FeePayment();
        payment.setReceiptNumber(receiptNumber);
        payment.setInvoice(invoice);
        payment.setPaymentDate(Instant.now());
        payment.setAmount(payAmt);
        payment.setPaymentMethod(request.paymentMethod());
        payment.setTransactionId(request.transactionId() != null ? request.transactionId().trim() : null);
        payment.setCollectedBy(currentUsername != null ? currentUsername : "ADMIN");
        payment.setNotes(request.notes() != null ? request.notes().trim() : null);

        FeePayment savedPayment = paymentRepository.save(payment);

        // ইনভয়েসের বকেয়া ও পরিশোধিত পরিমাণ আপডেট
        BigDecimal updatedPaid = invoice.getPaidAmount().add(payAmt).setScale(2, RoundingMode.HALF_UP);
        BigDecimal updatedDue = invoice.getNetAmount().subtract(updatedPaid).setScale(2, RoundingMode.HALF_UP);

        invoice.setPaidAmount(updatedPaid);
        invoice.setDueAmount(updatedDue);

        if (updatedDue.compareTo(BigDecimal.ZERO) == 0) {
            invoice.setStatus(InvoiceStatus.PAID);
        } else {
            invoice.setStatus(InvoiceStatus.PARTIAL);
        }

        invoiceRepository.save(invoice);

        auditService.log("FEE_PAYMENT_COLLECTED", "FEE_PAYMENT", savedPayment.getId(),
                invoice.getStudent().getFullName() + " (" + invoice.getStudent().getStudentCode() + ")"
                        + " | রসিদ নং: " + receiptNumber + " | ৳" + payAmt + " (" + payment.getPaymentMethod().getBanglaLabel() + ")");

        try {
            notificationService.sendPaymentReceiptSms(invoice.getStudent(), savedPayment, updatedDue);
        } catch (Exception ignored) {
            // পেমেন্ট সফলভাবে সংরক্ষিত হয়েছে, এসএমএস ফেইল করলেও ট্রানজেকশন ব্যাহত হবে না
        }

        return PaymentReceiptResponse.from(savedPayment);
    }

    // ==================== 5. Late Fine Application ====================

    @Transactional
    public InvoiceResponse applyLateFine(Long invoiceId, ApplyFineRequest request) {
        Invoice invoice = invoiceRepository.findByIdWithDetails(invoiceId)
                .orElseThrow(() -> new NotFoundException("ইনভয়েস পাওয়া যায়নি: " + invoiceId));

        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "বাতিলকৃত ইনভয়েসে লেট ফাইন প্রযোজ্য নয়।");
        }

        BigDecimal fine = request.fineAmount().setScale(2, RoundingMode.HALF_UP);
        invoice.setFineAmount(invoice.getFineAmount().add(fine).setScale(2, RoundingMode.HALF_UP));
        invoice.setNetAmount(invoice.getNetAmount().add(fine).setScale(2, RoundingMode.HALF_UP));
        invoice.setDueAmount(invoice.getDueAmount().add(fine).setScale(2, RoundingMode.HALF_UP));

        if (invoice.getStatus() == InvoiceStatus.PAID && fine.compareTo(BigDecimal.ZERO) > 0) {
            invoice.setStatus(InvoiceStatus.PARTIAL);
        }

        Invoice saved = invoiceRepository.save(invoice);
        auditService.log("FEE_FINE_APPLIED", "INVOICE", invoiceId,
                invoice.getStudent().getFullName() + " | ইনভয়েস: " + invoice.getInvoiceNumber() + " | জরিমানা: ৳" + fine);
        return InvoiceResponse.from(saved);
    }

    // ==================== 6. Queries & Search ====================

    @Transactional(readOnly = true)
    public List<InvoiceResponse> searchInvoices(
            Long sessionId, Long classId, Long sectionId, Long studentId, InvoiceStatus status, String billingMonth) {
        List<Invoice> list = invoiceRepository.searchInvoices(sessionId, classId, sectionId, studentId, status, billingMonth);
        List<InvoiceResponse> responses = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            responses.add(InvoiceResponse.from(list.get(i)));
        }
        return responses;
    }

    /**
     * PERF-02: এক পাতার ইনভয়েস। page ঋণাত্মক হলে ০, size ২০০-র বেশি হলে ২০০ — যাতে
     * কেউ size=100000 দিয়ে আবার পুরো টেবিল না নামায়।
     */
    @Transactional(readOnly = true)
    public PageResponse<InvoiceResponse> searchInvoicePage(
            Long sessionId, Long classId, Long sectionId, Long studentId, InvoiceStatus status,
            String billingMonth, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Page<Invoice> result = invoiceRepository.searchInvoicePage(sessionId, classId, sectionId,
                studentId, status, billingMonth, PageRequest.of(safePage, safeSize));
        List<InvoiceResponse> items = new ArrayList<>();
        for (Invoice invoice : result.getContent()) {
            items.add(InvoiceResponse.from(invoice));
        }
        return PageResponse.of(result, items);
    }

    @Transactional(readOnly = true)
    public InvoiceResponse getInvoice(Long id) {
        Invoice invoice = invoiceRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new NotFoundException("ইনভয়েস পাওয়া যায়নি: " + id));
        return InvoiceResponse.from(invoice);
    }

    @Transactional(readOnly = true)
    public PaymentReceiptResponse getPaymentReceipt(Long paymentId) {
        FeePayment payment = paymentRepository.findByIdWithDetails(paymentId)
                .orElseThrow(() -> new NotFoundException("পেমেন্ট রসিদ পাওয়া যায়নি: " + paymentId));
        return PaymentReceiptResponse.from(payment);
    }

    @Transactional(readOnly = true)
    public List<InvoiceResponse> getStudentInvoices(Long studentId) {
        List<Invoice> list = invoiceRepository.findByStudentId(studentId);
        List<InvoiceResponse> responses = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            responses.add(InvoiceResponse.from(list.get(i)));
        }
        return responses;
    }

    @Transactional(readOnly = true)
    public byte[] exportInvoicesToExcel(
            Long sessionId, Long classId, Long sectionId, Long studentId, InvoiceStatus status, String billingMonth) {
        List<Invoice> list = invoiceRepository.searchInvoices(sessionId, classId, sectionId, studentId, status, billingMonth);
        // QUA-04: কে কত সারির ইনভয়েস এক্সপোর্ট করল, সেটা অডিটে থাকে
        auditService.log("INVOICES_EXPORTED", "INVOICE", null,
                list.size() + " সারি | session=" + sessionId + ", class=" + classId + ", section=" + sectionId
                        + ", student=" + studentId + ", status=" + status + ", month=" + billingMonth);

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

            String[] headers = {
                    "ক্রমিক", "ইনভয়েস নং", "শিক্ষার্থীর আইডি", "শিক্ষার্থীর নাম",
                    "শ্রেণি", "শাখা", "বিলিং মাস", "মোট টাকা (৳)", "পরিশোধিত (৳)",
                    "বকেয়া (৳)", "অবস্থা", "ইস্যুর তারিখ", "শেষ তারিখ"
            };

            Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(26);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            for (int i = 0; i < list.size(); i++) {
                Invoice inv = list.get(i);
                Row row = sheet.createRow(i + 1);
                row.setHeightInPoints(20);

                row.createCell(0).setCellValue(i + 1);
                row.createCell(1).setCellValue(inv.getInvoiceNumber() != null ? inv.getInvoiceNumber() : "");
                row.createCell(2).setCellValue(inv.getStudent() != null && inv.getStudent().getStudentCode() != null ? inv.getStudent().getStudentCode() : "");
                row.createCell(3).setCellValue(inv.getStudent() != null && inv.getStudent().getFullName() != null ? inv.getStudent().getFullName() : "");
                row.createCell(4).setCellValue(inv.getSchoolClass() != null && inv.getSchoolClass().getName() != null ? inv.getSchoolClass().getName() : "");
                row.createCell(5).setCellValue(inv.getSection() != null && inv.getSection().getName() != null ? inv.getSection().getName() : "");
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

                for (int col = 0; col < headers.length; col++) {
                    if (col != 7 && col != 8 && col != 9) {
                        Cell c = row.getCell(col);
                        if (c != null) c.setCellStyle(dataStyle);
                    }
                }
            }

            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
                int currentWidth = sheet.getColumnWidth(i);
                sheet.setColumnWidth(i, Math.max(currentWidth + 1000, 3200));
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "ইনভয়েস এক্সেল ফাইল তৈরিতে ব্যর্থ হয়েছে: " + ex.getMessage());
        }
    }

    private void setThinBorders(CellStyle style) {
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
    }
}
