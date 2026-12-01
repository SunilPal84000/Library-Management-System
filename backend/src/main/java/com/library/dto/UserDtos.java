package com.library.dto;

import com.library.entity.MembershipStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.Set;

public class UserDtos {

    public record StudentCreateRequest(
            @NotBlank(message = "First name is required")
            String firstName,

            @NotBlank(message = "Last name is required")
            String lastName,

            @NotBlank(message = "Email is required")
            @Email(message = "Invalid email format")
            String email,

            @NotBlank(message = "Password is required")
            @Size(min = 6, message = "Password must be at least 6 characters")
            String password,

            String phone,
            String department,
            String semester,
            String address
    ) {}

    public record StudentUpdateRequest(
            @NotBlank(message = "First name is required")
            String firstName,

            @NotBlank(message = "Last name is required")
            String lastName,

            String phone,
            String department,
            String semester,
            String address,
            MembershipStatus membershipStatus,
            Boolean active
    ) {}

    public record StudentResponse(
            Long id,
            Long userId,
            String studentCode,
            String firstName,
            String lastName,
            String fullName,
            String email,
            String phone,
            String department,
            String semester,
            String address,
            MembershipStatus membershipStatus,
            boolean active,
            LocalDateTime createdAt
    ) {}

    public record LibrarianCreateRequest(
            @NotBlank(message = "First name is required")
            String firstName,

            @NotBlank(message = "Last name is required")
            String lastName,

            @NotBlank(message = "Email is required")
            @Email(message = "Invalid email format")
            String email,

            @NotBlank(message = "Password is required")
            @Size(min = 6, message = "Password must be at least 6 characters")
            String password,

            String phone,
            String designation
    ) {}

    public record LibrarianResponse(
            Long id,
            Long userId,
            String employeeCode,
            String firstName,
            String lastName,
            String fullName,
            String email,
            String phone,
            String designation,
            boolean active,
            LocalDateTime createdAt
    ) {}

    public record RoleResponse(
            Long id,
            String name
    ) {}

    public record UserSummaryResponse(
            Long id,
            String email,
            String firstName,
            String lastName,
            String fullName,
            boolean active,
            Set<String> roles,
            LocalDateTime createdAt
    ) {}

    public record UpdateUserRolesRequest(
            @NotEmpty(message = "At least one role must be assigned")
            Set<String> roles
    ) {}
}
