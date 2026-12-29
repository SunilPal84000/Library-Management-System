package com.library.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Set;

public class AuthDtos {

    public record LoginRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Invalid email format")
            String email,

            @NotBlank(message = "Password is required")
            String password
    ) {}

    public record StudentRegisterRequest(
            @NotBlank(message = "First name is required")
            @Size(min = 2, max = 60, message = "First name must be between 2 and 60 characters")
            String firstName,

            @NotBlank(message = "Last name is required")
            @Size(min = 2, max = 60, message = "Last name must be between 2 and 60 characters")
            String lastName,

            @NotBlank(message = "Email is required")
            @Email(message = "Invalid email format")
            String email,

            @NotBlank(message = "Password is required")
            @Size(min = 6, max = 100, message = "Password must be at least 6 characters")
            String password,

            String phone,
            String department,
            String semester,
            String address
    ) {}

    public record ForgotPasswordRequest(
            @NotBlank(message = "Email is required")
            @Email(message = "Invalid email format")
            String email
    ) {}

    public record ResetPasswordRequest(
            @NotBlank(message = "Reset token is required")
            String token,

            @NotBlank(message = "New password is required")
            @Size(min = 6, max = 100, message = "New password must be at least 6 characters")
            String newPassword
    ) {}

    public record ForgotOtpRequest(
            @NotBlank(message = "Gmail / Email or Mobile Number is required")
            String identifier,

            @NotBlank(message = "Delivery channel (EMAIL or SMS) is required")
            String channel
    ) {}

    public record ResetPasswordOtpRequest(
            @NotBlank(message = "Gmail / Email or Mobile Number is required")
            String identifier,

            @NotBlank(message = "6-digit OTP is required")
            @jakarta.validation.constraints.Pattern(regexp = "\\d{6}", message = "OTP must be a 6-digit number")
            String otp,

            @NotBlank(message = "New password is required")
            @Size(min = 6, max = 100, message = "New password must be at least 6 characters")
            String newPassword
    ) {}

    public record OtpChannelStatusResponse(
            boolean emailConfigured,
            boolean smsConfigured,
            boolean devPreviewEnabled
    ) {}

    public record ForgotOtpResponse(
            String message,
            String deliveryMode,
            String maskedTarget,
            String devOtpPreview
    ) {}

    public record AdminRecoveryProfileResponse(
            String loginEmail,
            String recoveryEmail,
            String phone,
            OtpChannelStatusResponse otpChannels
    ) {}

    public record AdminRecoveryUpdateRequest(
            @Email(message = "Invalid Gmail / recovery email format")
            String recoveryEmail,

            @Size(max = 25, message = "Mobile number must not exceed 25 characters")
            String phone
    ) {}

    public record AuthResponse(
            String token,
            String email,
            String fullName,
            Set<String> roles,
            Long userId,
            Long profileId,
            String code
    ) {}

    public record MessageResponse(
            String message
    ) {}
}
