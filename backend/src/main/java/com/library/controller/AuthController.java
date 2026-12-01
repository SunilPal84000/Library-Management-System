package com.library.controller;

import com.library.dto.AuthDtos;
import com.library.service.ActivityLogService;
import com.library.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Login, Registration, Session, and Password Reset Endpoints")
public class AuthController {

    private final AuthService authService;
    private final ActivityLogService activityLogService;

    public AuthController(AuthService authService, ActivityLogService activityLogService) {
        this.authService = authService;
        this.activityLogService = activityLogService;
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate user with email and password")
    public ResponseEntity<AuthDtos.AuthResponse> login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        AuthDtos.AuthResponse res = authService.login(request);
        activityLogService.log(res.email(), "LOGIN", "AUTH", "User logged into library portal");
        return ResponseEntity.ok(res);
    }

    @PostMapping("/register")
    @Operation(summary = "Self-register as a new student")
    public ResponseEntity<AuthDtos.AuthResponse> register(@Valid @RequestBody AuthDtos.StudentRegisterRequest request) {
        AuthDtos.AuthResponse res = authService.registerStudent(request);
        activityLogService.log(res.email(), "REGISTER_STUDENT", "AUTH", "New student registered with code " + res.code());
        return ResponseEntity.status(201).body(res);
    }

    @GetMapping("/me")
    @Operation(summary = "Get current authenticated user profile and roles")
    public ResponseEntity<AuthDtos.AuthResponse> me(@AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(authService.getCurrentUser(userDetails.getUsername()));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout current user and record audit log")
    public ResponseEntity<AuthDtos.MessageResponse> logout(@AuthenticationPrincipal UserDetails userDetails) {
        String email = userDetails != null ? userDetails.getUsername() : "anonymous";
        if (userDetails != null) {
            activityLogService.log(email, "LOGOUT", "AUTH", "User signed out");
        }
        return ResponseEntity.ok(authService.logout(email));
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Generate password reset token for user")
    public ResponseEntity<AuthDtos.MessageResponse> forgotPassword(@Valid @RequestBody AuthDtos.ForgotPasswordRequest request) {
        return ResponseEntity.ok(authService.forgotPassword(request));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password using reset token")
    public ResponseEntity<AuthDtos.MessageResponse> resetPassword(@Valid @RequestBody AuthDtos.ResetPasswordRequest request) {
        return ResponseEntity.ok(authService.resetPassword(request));
    }
}
