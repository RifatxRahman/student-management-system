package com.sms.studentmanagement.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class PasswordResetDtos {

    private PasswordResetDtos() {
    }

    public record ForgotPasswordRequest(
            @NotBlank @Size(max = 50) String username) {
    }

    /** demoMode=true মানে আসল SMS যায়নি (ডেমো sender); UI-তে সেই কথা দেখানো হয়। */
    public record ForgotPasswordResponse(String message, boolean demoMode) {
    }

    public record ResetPasswordRequest(
            @NotBlank @Size(max = 50) String username,
            @NotBlank
            @Pattern(regexp = "^[0-9]{6}$", message = "৬ সংখ্যার কোড দিন")
            String otp,
            @NotBlank @Size(max = 72) String newPassword) {
    }
}
