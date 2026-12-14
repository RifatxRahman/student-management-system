package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.entity.ScrollingNotice;
import com.sms.studentmanagement.exception.NotFoundException;
import com.sms.studentmanagement.repository.ScrollingNoticeRepository;
import com.sms.studentmanagement.service.AuditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notices")
@RequiredArgsConstructor
public class ScrollingNoticeController {

    private final ScrollingNoticeRepository repository;
    private final AuditService auditService;

    public record NoticeRequest(
            @NotBlank(message = "নোটিশের লেখা দিন") @Size(max = 300) String title,
            boolean active,
            int priority,
            LocalDate expiresAt) {
    }

    public record NoticeResponse(Long id, String title, boolean active, int priority, LocalDate expiresAt) {
        public static NoticeResponse from(ScrollingNotice n) {
            return new NoticeResponse(n.getId(), n.getTitle(), n.isActive(), n.getPriority(), n.getExpiresAt());
        }
    }

    @GetMapping("/active")
    public List<NoticeResponse> active() {
        return repository.findActiveNotices(LocalDate.now()).stream()
                .map(NoticeResponse::from)
                .toList();
    }

    @GetMapping
    public List<NoticeResponse> listAll() {
        return repository.findAllByOrderByPriorityDescIdDesc().stream()
                .map(NoticeResponse::from)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public NoticeResponse create(@Valid @RequestBody NoticeRequest req) {
        ScrollingNotice n = new ScrollingNotice();
        n.setTitle(req.title().trim());
        n.setActive(req.active());
        n.setPriority(req.priority());
        n.setExpiresAt(req.expiresAt());
        ScrollingNotice saved = repository.save(n);
        auditService.log("NOTICE_CREATED", "SCROLLING_NOTICE", saved.getId(), saved.getTitle());
        return NoticeResponse.from(saved);
    }

    @PutMapping("/{id}")
    public NoticeResponse update(@PathVariable Long id, @Valid @RequestBody NoticeRequest req) {
        ScrollingNotice n = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("নোটিশ পাওয়া যায়নি"));
        n.setTitle(req.title().trim());
        n.setActive(req.active());
        n.setPriority(req.priority());
        n.setExpiresAt(req.expiresAt());
        ScrollingNotice saved = repository.save(n);
        auditService.log("NOTICE_UPDATED", "SCROLLING_NOTICE", saved.getId(), saved.getTitle());
        return NoticeResponse.from(saved);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        if (!repository.existsById(id)) {
            throw new NotFoundException("নোটিশ পাওয়া যায়নি");
        }
        repository.deleteById(id);
        auditService.log("NOTICE_DELETED", "SCROLLING_NOTICE", id, "deleted");
    }
}
