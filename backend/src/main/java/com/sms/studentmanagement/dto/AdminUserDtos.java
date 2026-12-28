package com.sms.studentmanagement.dto;

import com.sms.studentmanagement.entity.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AdminUserDtos {

    private AdminUserDtos() {
    }

    public record CreateUserRequest(
            @NotBlank
            @Size(min = 3, max = 50)
            @Pattern(regexp = "^[A-Za-z0-9._-]+$",
                    message = "ইউজারনেমে শুধু ইংরেজি অক্ষর, সংখ্যা, ডট, আন্ডারস্কোর ও হাইফেন চলবে")
            String username,
            @NotBlank @Size(max = 100) String fullName,
            @Size(max = 20)
            @Pattern(regexp = "^$|^[0-9+\\- ]{6,20}$", message = "মোবাইল নম্বর সঠিক নয়")
            String phone,
            @NotNull Role role) {
    }

    /** নিজে পাসওয়ার্ড রিসেটের SMS কোড যেখানে যাবে; খালি দিলে নম্বর মুছে যায়। */
    public record UpdateUserPhoneRequest(
            @Size(max = 20)
            @Pattern(regexp = "^$|^[0-9+\\- ]{6,20}$", message = "মোবাইল নম্বর সঠিক নয়")
            String phone) {
    }

    /** SEC-10: temporary password এর বদলে একবার ব্যবহারযোগ্য token যায়। */
    public record CreatedUserResponse(UserResponse user, String revealToken, long expiresInSeconds) {
    }

    public record TemporaryPasswordResponse(String username, String revealToken, long expiresInSeconds) {
    }

    public record RevealedPasswordResponse(String temporaryPassword) {
    }
}
