package com.sms.studentmanagement.exception;

import com.sms.studentmanagement.security.RequestIdFilter;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(NotFoundException ex) {
        ErrorResponse body = new ErrorResponse(
                404, "Not Found", ex.getMessage(), Instant.now(), null);
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    // SEC-04/QUA: নেই এমন route বা বন্ধ করা static resource-এ 500 নয়, 404 ফেরত দিই।
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException ex) {
        ErrorResponse body = new ErrorResponse(
                404, "Not Found", "এই ঠিকানা বা তথ্য পাওয়া যায়নি", Instant.now(), null);
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fields = new HashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(f -> fields.put(f.getField(), f.getDefaultMessage()));
        String summary = ex.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(f -> f.getField() + ": " + f.getDefaultMessage())
                .orElse("তথ্য যাচাইকরণ ব্যর্থ হয়েছে");
        ErrorResponse body = new ErrorResponse(
                400, "Bad Request", summary, Instant.now(), fields);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
        log.warn("Unreadable request body: {}", ex.getMessage());
        ErrorResponse body = new ErrorResponse(
                400, "Bad Request", "পাঠানো তথ্যের ফরম্যাট সঠিক নয়", Instant.now(), null);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
        ErrorResponse body = new ErrorResponse(
                400, "Bad Request", "ভুল তথ্য: " + ex.getName(), Instant.now(), null);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParam(MissingServletRequestParameterException ex) {
        ErrorResponse body = new ErrorResponse(
                400, "Bad Request", "প্রয়োজনীয় তথ্য অনুপস্থিত: " + ex.getParameterName(), Instant.now(), null);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUpload(MaxUploadSizeExceededException ex) {
        ErrorResponse body = new ErrorResponse(
                400, "Bad Request", "আপলোড করা ফাইলের আকার অনুমোদিত সীমার চেয়ে বড়", Instant.now(), null);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex) {
        ErrorResponse body = new ErrorResponse(
                403, "Forbidden", "এই কাজ করার অনুমতি আপনার নেই", Instant.now(), null);
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApi(ApiException ex) {
        ErrorResponse body = new ErrorResponse(
                ex.getStatus().value(),
                ex.getStatus().getReasonPhrase(),
                ex.getMessage(),
                Instant.now(),
                null);
        return ResponseEntity.status(ex.getStatus()).body(body);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleConflict(DataIntegrityViolationException ex) {
        log.warn("Data integrity violation: {}", ex.getMostSpecificCause().getMessage());
        ErrorResponse body = new ErrorResponse(
                409,
                "Conflict",
                "এই তথ্য আগে থেকেই আছে অথবা কোনো নিয়মের সাথে মিলছে না",
                Instant.now(),
                null);
        return ResponseEntity.status(HttpStatus.CONFLICT).body(body);
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<ErrorResponse> handleIllegalState(RuntimeException ex) {
        ErrorResponse body = new ErrorResponse(
                400, "Bad Request", ex.getMessage(), Instant.now(), null);
        return ResponseEntity.badRequest().body(body);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex) {
        // SEC-04: পুরো stack trace শুধু সার্ভার লগে যাবে। ক্লায়েন্ট exception-এর
        // class নাম বা ভেতরের message দেখবে না (internal তথ্য ফাঁস রোধ)।
        log.error("Unhandled API exception", ex);
        // QUA-01: ব্যবহারকারী যে রেফারেন্স দেখেন, সেই id দিয়েই লগে লাইনটি পাওয়া যাবে।
        String reference = MDC.get(RequestIdFilter.MDC_KEY);
        String message = reference == null || reference.isBlank()
                ? "সার্ভার ত্রুটি। একটু পরে আবার চেষ্টা করুন।"
                : "সার্ভার ত্রুটি। একটু পরে আবার চেষ্টা করুন। (রেফারেন্স: " + reference + ")";
        ErrorResponse body = new ErrorResponse(
                500,
                "Internal Server Error",
                message,
                Instant.now(),
                null);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }
}