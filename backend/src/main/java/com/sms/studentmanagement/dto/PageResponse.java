package com.sms.studentmanagement.dto;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

public record PageResponse<T>(List<T> items, int page, int size, long totalElements, int totalPages) {

    /** PERF-02: এক পাতায় সর্বোচ্চ কত সারি — কেউ size=100000 দিয়েও পুরো টেবিল নামাতে পারবে না। */
    public static final int MAX_PAGE_SIZE = 200;

    /** PERF-02: page ঋণাত্মক হলে ০, size ১-এর কম হলে ১, ২০০-র বেশি হলে ২০০। */
    public static Pageable pageable(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
    }

    public static <T> PageResponse<T> of(Page<?> page, List<T> items) {
        return new PageResponse<>(
                items, page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}