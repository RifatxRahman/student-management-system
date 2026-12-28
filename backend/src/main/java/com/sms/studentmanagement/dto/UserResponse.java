package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.entity.Role;
import com.sms.studentmanagement.entity.User;
import com.sms.studentmanagement.entity.UserStatus;
import java.time.Instant;

public record UserResponse(
        Long id,
        String username,
        String fullName,
        String phone,
        Role role,
        UserStatus status,
        boolean mustChangePassword,
        Instant lastLoginAt) {

    public static UserResponse from(User user) {
        return from(user, null);
    }

    public static UserResponse from(User user, Instant lastLoginAt) {
        return new UserResponse(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getPhone(),
                user.getRole(),
                user.getStatus(),
                user.isMustChangePassword(),
                lastLoginAt);
    }
}