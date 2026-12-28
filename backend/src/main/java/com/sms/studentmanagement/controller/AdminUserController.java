package com.sms.studentmanagement.controller;

import com.sms.studentmanagement.dto.AdminUserDtos.CreateUserRequest;
import com.sms.studentmanagement.dto.AdminUserDtos.CreatedUserResponse;
import com.sms.studentmanagement.dto.AdminUserDtos.RevealedPasswordResponse;
import com.sms.studentmanagement.dto.AdminUserDtos.TemporaryPasswordResponse;
import com.sms.studentmanagement.dto.AdminUserDtos.UpdateUserPhoneRequest;
import com.sms.studentmanagement.dto.UserResponse;
import com.sms.studentmanagement.security.TemporaryPasswordStore;
import com.sms.studentmanagement.service.AdminUserService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminUserController {

    private final AdminUserService adminUserService;
    private final TemporaryPasswordStore temporaryPasswordStore;

    @GetMapping
    public List<UserResponse> list() {
        return adminUserService.list();
    }

    @PostMapping
    public ResponseEntity<CreatedUserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        CreatedUserResponse response = adminUserService.create(
                request.username(), request.fullName(), request.role(), request.phone());
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(response);
    }

    @PutMapping("/{id}/phone")
    public UserResponse updatePhone(
            @PathVariable Long id, @Valid @RequestBody UpdateUserPhoneRequest request) {
        return adminUserService.updatePhone(id, request.phone());
    }

    @PostMapping("/{id}/reset-password")
    public ResponseEntity<TemporaryPasswordResponse> resetPassword(@PathVariable Long id) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(adminUserService.resetPassword(id));
    }

    /** SEC-10: one-time token দিয়ে temporary password একবারই দেখা যায়। */
    @PostMapping("/temp-password/{token}")
    public ResponseEntity<RevealedPasswordResponse> revealTemporaryPassword(
            @PathVariable String token) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new RevealedPasswordResponse(temporaryPasswordStore.consume(token)));
    }

    @PostMapping("/{id}/deactivate")
    public UserResponse deactivate(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return adminUserService.deactivate(id, Long.valueOf(jwt.getSubject()));
    }

    @PostMapping("/{id}/activate")
    public UserResponse activate(@PathVariable Long id) {
        return adminUserService.activate(id);
    }
}
