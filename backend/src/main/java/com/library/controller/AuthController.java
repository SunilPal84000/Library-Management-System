package com.library.controller;

import com.library.config.JwtProperties;
import com.library.dto.AuthDtos;
import com.library.exception.ApiErrorResponse;
import com.library.security.JwtAuthenticationFilter;
import com.library.security.LoginAttemptService;
import com.library.service.ActivityLogService;
import com.library.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Login, Registration, Session, CSRF, and Password Reset Endpoints")
public class AuthController {

    private final AuthService authService;
    private final ActivityLogService activityLogService;
    private final JwtProperties jwtProperties;
    private final LoginAttemptService loginAttemptService;

    @org.springframework.beans.factory.annotation.Value("${app.security.cookie-secure:false}")
    private boolean cookieSecure;

    public AuthController(AuthService authService,
                          ActivityLogService activityLogService,
                          JwtProperties jwtProperties,
                          LoginAttemptService loginAttemptService) {
        this.authService = authService;
        this.activityLogService = activityLogService;
        this.jwtProperties = jwtProperties;
        this.loginAttemptService = loginAttemptService;
    }

    @GetMapping("/csrf")
    @Operation(summary = "Initialize CSRF protection token cookie (XSRF-TOKEN)")
    public ResponseEntity<Map<String, String>> csrf(CsrfToken csrfToken) {
        return ResponseEntity.ok(Map.of(
                "headerName", csrfToken.getHeaderName(),
                "token", csrfToken.getToken()
        ));
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate user with email and password and set HttpOnly JWT cookie")
    public ResponseEntity<?> login(
            @Valid @RequestBody AuthDtos.LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        String clientIp = httpRequest.getRemoteAddr();
        if (loginAttemptService.isLocked(clientIp, request.email())) {
            long retryAfter = loginAttemptService.getRemainingLockSeconds(clientIp, request.email());
            activityLogService.log(request.email(), "LOGIN_LOCKED", "AUTH", "Temporarily locked due to repeated invalid login attempts from " + clientIp);
            return ResponseEntity.status(429)
                    .header("Retry-After", String.valueOf(retryAfter))
                    .body(new ApiErrorResponse(429, "Too Many Requests",
                            "Too many failed login attempts. Try again in " + retryAfter + " seconds or reset your password via OTP.",
                            "/api/auth/login"));
        }

        try {
            AuthDtos.AuthResponse res = authService.login(request);
            loginAttemptService.recordSuccess(clientIp, request.email());
            setJwtCookie(httpRequest, httpResponse, res.token(), Duration.ofMillis(jwtProperties.getExpirationMs()));
            activityLogService.log(res.email(), "LOGIN", "AUTH", "User logged into library portal");
            return ResponseEntity.ok(res);
        } catch (AuthenticationException ex) {
            loginAttemptService.recordFailure(clientIp, request.email());
            activityLogService.log(request.email(), "LOGIN_FAILED", "AUTH", "Invalid login credentials from " + clientIp);
            throw ex;
        }
    }

    @PostMapping("/register")
    @Operation(summary = "Self-register as a new student and set HttpOnly JWT cookie")
    public ResponseEntity<AuthDtos.AuthResponse> register(
            @Valid @RequestBody AuthDtos.StudentRegisterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        AuthDtos.AuthResponse res = authService.registerStudent(request);
        setJwtCookie(httpRequest, httpResponse, res.token(), Duration.ofMillis(jwtProperties.getExpirationMs()));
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

    @GetMapping("/recovery-profile")
    @Operation(summary = "Get logged-in user's Gmail & Mobile Number recovery settings and OTP gateway status")
    public ResponseEntity<AuthDtos.AdminRecoveryProfileResponse> getRecoveryProfile(
            @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(authService.getRecoveryProfile(userDetails.getUsername()));
    }

    @PutMapping("/recovery-profile")
    @Operation(summary = "Update logged-in user's Gmail & Mobile Number for OTP password reset")
    public ResponseEntity<AuthDtos.AdminRecoveryProfileResponse> updateRecoveryProfile(
            @Valid @RequestBody AuthDtos.AdminRecoveryUpdateRequest req,
            @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).build();
        }
        return ResponseEntity.ok(authService.updateRecoveryProfile(userDetails.getUsername(), req));
    }

    @PostMapping("/logout")
    @Operation(summary = "Logout current user, clear HttpOnly JWT cookie, and record audit log")
    public ResponseEntity<AuthDtos.MessageResponse> logout(
            @AuthenticationPrincipal UserDetails userDetails,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        String email = userDetails != null ? userDetails.getUsername() : "anonymous";
        setJwtCookie(httpRequest, httpResponse, "", Duration.ZERO);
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

    @GetMapping("/otp-channels")
    @Operation(summary = "Check whether Gmail SMTP and Mobile SMS OTP delivery gateways are configured")
    public ResponseEntity<AuthDtos.OtpChannelStatusResponse> getOtpChannels() {
        return ResponseEntity.ok(authService.getOtpChannels());
    }

    @PostMapping("/forgot-password-otp")
    @Operation(summary = "Generate and deliver a 6-digit password reset OTP to Gmail/Email or Mobile Number")
    public ResponseEntity<AuthDtos.ForgotOtpResponse> forgotPasswordOtp(@Valid @RequestBody AuthDtos.ForgotOtpRequest request) {
        return ResponseEntity.ok(authService.requestForgotPasswordOtp(request));
    }

    @PostMapping("/reset-password-otp")
    @Operation(summary = "Verify 6-digit OTP and set a new password")
    public ResponseEntity<AuthDtos.MessageResponse> resetPasswordOtp(
            @Valid @RequestBody AuthDtos.ResetPasswordOtpRequest request,
            HttpServletRequest httpRequest) {
        AuthDtos.MessageResponse res = authService.resetPasswordWithOtp(request);
        authService.findUserByIdentifier(request.identifier())
                .ifPresent(u -> loginAttemptService.recordSuccess(httpRequest.getRemoteAddr(), u.getEmail()));
        activityLogService.log(request.identifier(), "PASSWORD_RESET_OTP", "AUTH", "Password reset verified via 6-digit OTP");
        return ResponseEntity.ok(res);
    }

    private void setJwtCookie(HttpServletRequest req, HttpServletResponse res, String token, Duration maxAge) {
        ResponseCookie cookie = ResponseCookie.from(JwtAuthenticationFilter.JWT_COOKIE_NAME, token)
                .httpOnly(true)
                .secure(cookieSecure || req.isSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(maxAge)
                .build();
        res.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
