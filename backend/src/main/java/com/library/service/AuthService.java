package com.library.service;

import com.library.dto.AuthDtos;
import com.library.entity.*;
import com.library.exception.BadRequestException;
import com.library.exception.ResourceNotFoundException;
import com.library.repository.*;
import com.library.security.JwtService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final StudentRepository studentRepository;
    private final LibrarianRepository librarianRepository;
    private final PasswordResetTokenRepository resetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final SecureRandom secureRandom = new SecureRandom();
    private OtpDeliveryService otpDeliveryService;

    public AuthService(UserRepository userRepository, RoleRepository roleRepository,
                       StudentRepository studentRepository, LibrarianRepository librarianRepository,
                       PasswordResetTokenRepository resetTokenRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, AuthenticationManager authenticationManager) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.studentRepository = studentRepository;
        this.librarianRepository = librarianRepository;
        this.resetTokenRepository = resetTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
    }

    @Autowired(required = false)
    public void setOtpDeliveryService(OtpDeliveryService otpDeliveryService) {
        this.otpDeliveryService = otpDeliveryService;
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim().toLowerCase(), request.password())
        );

        User user = userRepository.findByEmailIgnoreCase(request.email())
                .orElseThrow(() -> new BadRequestException("Invalid credentials"));

        if (!user.isActive()) {
            throw new BadRequestException("Your account is deactivated. Please contact the administrator.");
        }

        Set<String> roleNames = user.getRoles().stream()
                .map(r -> r.getName().name())
                .collect(Collectors.toSet());

        Long profileId = null;
        String code = null;

        if (roleNames.contains(RoleName.ROLE_STUDENT.name())) {
            var student = studentRepository.findByUserId(user.getId()).orElse(null);
            if (student != null) {
                profileId = student.getId();
                code = student.getStudentCode();
            }
        } else if (roleNames.contains(RoleName.ROLE_LIBRARIAN.name())) {
            var librarian = librarianRepository.findByUserId(user.getId()).orElse(null);
            if (librarian != null) {
                profileId = librarian.getId();
                code = librarian.getEmployeeCode();
            }
        }

        String token = jwtService.generateToken(user.getEmail(), roleNames, user.getId(), user.getTokenVersion());

        return new AuthDtos.AuthResponse(token, user.getEmail(), user.getFullName(), roleNames, user.getId(), profileId, code);
    }

    @Transactional
    public AuthDtos.AuthResponse registerStudent(AuthDtos.StudentRegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new BadRequestException("An account with email '" + email + "' already exists.");
        }

        Role studentRole = roleRepository.findByName(RoleName.ROLE_STUDENT)
                .orElseGet(() -> roleRepository.save(new Role(RoleName.ROLE_STUDENT)));

        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setPhone(request.phone() != null && !request.phone().isBlank() ? request.phone().trim() : null);
        user.setActive(true);
        user.setRoles(Set.of(studentRole));
        user = userRepository.save(user);

        Student student = new Student();
        student.setUser(user);
        student.setStudentCode(generateUniqueStudentCode());
        student.setPhone(request.phone());
        student.setDepartment(request.department());
        student.setSemester(request.semester());
        student.setAddress(request.address());
        student.setMembershipStatus(MembershipStatus.ACTIVE);
        student = studentRepository.save(student);

        Set<String> roleNames = Set.of(RoleName.ROLE_STUDENT.name());
        String token = jwtService.generateToken(user.getEmail(), roleNames, user.getId(), user.getTokenVersion());

        return new AuthDtos.AuthResponse(token, user.getEmail(), user.getFullName(), roleNames, user.getId(), student.getId(), student.getStudentCode());
    }

    @Transactional
    public AuthDtos.MessageResponse forgotPassword(AuthDtos.ForgotPasswordRequest request) {
        var userOpt = userRepository.findByEmailIgnoreCase(request.email().trim());
        if (userOpt.isPresent()) {
            User user = userOpt.get();
            String rawToken = UUID.randomUUID().toString();
            PasswordResetToken resetToken = new PasswordResetToken();
            resetToken.setUser(user);
            resetToken.setTokenHash(hashToken(rawToken));
            resetToken.setExpiryDate(LocalDateTime.now().plusHours(1));
            resetTokenRepository.save(resetToken);
            // In a production deployment with SMTP, send rawToken via email instead of returning it
            return new AuthDtos.MessageResponse("Password reset token generated: " + rawToken);
        }
        return new AuthDtos.MessageResponse("If the email is registered, password reset instructions have been generated.");
    }

    @Transactional
    public AuthDtos.MessageResponse resetPassword(AuthDtos.ResetPasswordRequest request) {
        String tokenHash = hashToken(request.token().trim());
        PasswordResetToken resetToken = resetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BadRequestException("Invalid or expired password reset token."));

        if (resetToken.isUsed() || resetToken.isExpired()) {
            throw new BadRequestException("Password reset token has expired or already been used.");
        }

        User user = resetToken.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.incrementTokenVersion();
        userRepository.save(user);

        resetToken.setUsed(true);
        resetTokenRepository.save(resetToken);

        return new AuthDtos.MessageResponse("Password has been reset successfully. You can now login with your new password.");
    }

    // ─── 6-Digit OTP Forgot / Reset Password (Email / Mobile) ───────

    public AuthDtos.OtpChannelStatusResponse getOtpChannels() {
        if (otpDeliveryService == null) {
            return new AuthDtos.OtpChannelStatusResponse(false, false, false);
        }
        return new AuthDtos.OtpChannelStatusResponse(
                otpDeliveryService.isEmailConfigured(),
                otpDeliveryService.isSmsConfigured(),
                otpDeliveryService.isDevPreviewEnabled()
        );
    }

    @Transactional
    public AuthDtos.ForgotOtpResponse requestForgotPasswordOtp(AuthDtos.ForgotOtpRequest request) {
        User user = findUserByIdentifier(request.identifier())
                .orElseThrow(() -> new ResourceNotFoundException("No active account found matching: " + request.identifier().trim()));

        if (!user.isActive()) {
            throw new BadRequestException("Your account is deactivated. Please contact the system administrator.");
        }

        String channel = request.channel().trim().toUpperCase();
        String target;
        String masked;
        if ("EMAIL".equals(channel)) {
            target = (user.getRecoveryEmail() != null && !user.getRecoveryEmail().isBlank())
                    ? user.getRecoveryEmail().trim()
                    : user.getEmail();
            masked = maskEmail(target);
        } else if ("SMS".equals(channel)) {
            if (user.getPhone() == null || user.getPhone().isBlank()) {
                throw new BadRequestException("No mobile number is registered for this account. Please set your Mobile Number in Admin/Profile settings or choose Email OTP.");
            }
            target = user.getPhone().trim();
            masked = maskPhone(target);
        } else {
            throw new BadRequestException("Unsupported OTP channel: " + channel + ". Choose EMAIL or SMS.");
        }

        resetTokenRepository.invalidateOpenOtpTokensForUser(user.getId());

        String otp = String.format("%06d", secureRandom.nextInt(1_000_000));
        PasswordResetToken resetToken = new PasswordResetToken();
        resetToken.setUser(user);
        resetToken.setTokenHash(hashToken(user.getId() + ":OTP:" + otp));
        resetToken.setExpiryDate(LocalDateTime.now().plusMinutes(10));
        resetToken.setUsed(false);
        resetToken.setOtpMode(true);
        resetToken.setAttempts(0);
        resetToken.setDeliveryChannel(channel);
        resetTokenRepository.save(resetToken);

        OtpDeliveryService.DeliveryResult delivery = otpDeliveryService != null
                ? otpDeliveryService.sendOtp(channel, target, user.getFullName(), otp)
                : new OtpDeliveryService.DeliveryResult(false, "DEV_PREVIEW", otp);

        String message = delivery.deliveredExternally()
                ? "6-digit OTP sent to " + masked + " via " + channel + " (valid for 10 minutes)."
                : "Dev Preview Mode (" + channel + " gateway not configured in .env yet): OTP generated for " + masked + ".";

        return new AuthDtos.ForgotOtpResponse(message, delivery.deliveryMode(), masked, delivery.devOtpPreview());
    }

    @Transactional(noRollbackFor = BadRequestException.class)
    public AuthDtos.MessageResponse resetPasswordWithOtp(AuthDtos.ResetPasswordOtpRequest request) {
        User user = findUserByIdentifier(request.identifier())
                .orElseThrow(() -> new BadRequestException("Invalid Gmail / Mobile Number or expired OTP."));

        PasswordResetToken resetToken = resetTokenRepository
                .findTopByUserIdAndOtpModeTrueAndUsedFalseOrderByIdDesc(user.getId())
                .orElseThrow(() -> new BadRequestException("No active OTP request found. Please request a new 6-digit OTP."));

        if (resetToken.isExpired()) {
            resetToken.setUsed(true);
            resetTokenRepository.save(resetToken);
            throw new BadRequestException("OTP has expired. Please request a new OTP.");
        }

        if (resetToken.getAttempts() >= 5) {
            resetToken.setUsed(true);
            resetTokenRepository.save(resetToken);
            throw new BadRequestException("Too many wrong OTP attempts. Please request a new OTP.");
        }

        String candidateHash = hashToken(user.getId() + ":OTP:" + request.otp().trim());
        boolean matched = MessageDigest.isEqual(
                candidateHash.getBytes(StandardCharsets.UTF_8),
                resetToken.getTokenHash().getBytes(StandardCharsets.UTF_8)
        );

        if (!matched) {
            int nextAttempts = resetToken.getAttempts() + 1;
            resetToken.setAttempts(nextAttempts);
            if (nextAttempts >= 5) {
                resetToken.setUsed(true);
            }
            resetTokenRepository.save(resetToken);
            int remaining = Math.max(0, 5 - nextAttempts);
            throw new BadRequestException(remaining > 0
                    ? "Invalid OTP. " + remaining + " attempt(s) remaining."
                    : "Invalid OTP. Maximum attempts reached; please request a new OTP.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        user.incrementTokenVersion();
        userRepository.save(user);

        resetToken.setUsed(true);
        resetTokenRepository.save(resetToken);

        return new AuthDtos.MessageResponse("Password updated successfully via OTP! You can now sign in with your new password.");
    }

    public Optional<User> findUserByIdentifier(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return Optional.empty();
        }
        String trimmed = identifier.trim();
        if (trimmed.contains("@")) {
            return userRepository.findByEmailIgnoreCase(trimmed)
                    .or(() -> userRepository.findByRecoveryEmailIgnoreCase(trimmed));
        }
        String digits = trimmed.replaceAll("[^0-9]", "");
        if (digits.length() < 10) {
            return Optional.empty();
        }
        String lastTen = digits.substring(digits.length() - 10);
        return userRepository.findFirstByPhoneEndingWith(lastTen);
    }

    private String maskEmail(String email) {
        int at = email.indexOf('@');
        if (at <= 2) return "***" + (at >= 0 ? email.substring(at) : "");
        return email.substring(0, 2) + "***" + email.substring(at);
    }

    private String maskPhone(String phone) {
        String digits = phone.replaceAll("[^0-9]", "");
        if (digits.length() <= 4) return "****";
        return "******" + digits.substring(digits.length() - 4);
    }

    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encoded = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(encoded);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    public AuthDtos.AuthResponse getCurrentUser(String email) {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));

        Set<String> roleNames = user.getRoles().stream()
                .map(r -> r.getName().name())
                .collect(Collectors.toSet());

        Long profileId = null;
        String code = null;
        if (roleNames.contains(RoleName.ROLE_STUDENT.name())) {
            var student = studentRepository.findByUserId(user.getId()).orElse(null);
            if (student != null) {
                profileId = student.getId();
                code = student.getStudentCode();
            }
        } else if (roleNames.contains(RoleName.ROLE_LIBRARIAN.name())) {
            var librarian = librarianRepository.findByUserId(user.getId()).orElse(null);
            if (librarian != null) {
                profileId = librarian.getId();
                code = librarian.getEmployeeCode();
            }
        }

        return new AuthDtos.AuthResponse(null, user.getEmail(), user.getFullName(), roleNames, user.getId(), profileId, code);
    }

    @Transactional
    public AuthDtos.MessageResponse logout(String email) {
        if (email != null && !"anonymous".equalsIgnoreCase(email)) {
            userRepository.findByEmailIgnoreCase(email).ifPresent(user -> {
                user.incrementTokenVersion();
                userRepository.save(user);
            });
        }
        return new AuthDtos.MessageResponse("Logged out successfully for " + email + ". Session invalidated.");
    }

    public AuthDtos.AdminRecoveryProfileResponse getRecoveryProfile(String email) {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));
        return new AuthDtos.AdminRecoveryProfileResponse(
                user.getEmail(),
                user.getRecoveryEmail(),
                user.getPhone(),
                getOtpChannels()
        );
    }

    @Transactional
    public AuthDtos.AdminRecoveryProfileResponse updateRecoveryProfile(String email, AuthDtos.AdminRecoveryUpdateRequest req) {
        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + email));

        String recEmail = req.recoveryEmail() != null && !req.recoveryEmail().isBlank()
                ? req.recoveryEmail().trim().toLowerCase() : null;
        String phone = req.phone() != null && !req.phone().isBlank()
                ? req.phone().trim() : null;

        if (phone != null && phone.replaceAll("[^0-9]", "").length() < 10) {
            throw new BadRequestException("Please enter a valid 10+ digit mobile number (e.g. +919876543210).");
        }

        user.setRecoveryEmail(recEmail);
        user.setPhone(phone);
        user = userRepository.save(user);

        // Sync phone onto Student or Librarian profile if present
        final String syncedPhone = phone;
        studentRepository.findByUserId(user.getId()).ifPresent(s -> {
            s.setPhone(syncedPhone);
            studentRepository.save(s);
        });
        librarianRepository.findByUserId(user.getId()).ifPresent(l -> {
            l.setPhone(syncedPhone);
            librarianRepository.save(l);
        });

        return new AuthDtos.AdminRecoveryProfileResponse(
                user.getEmail(),
                user.getRecoveryEmail(),
                user.getPhone(),
                getOtpChannels()
        );
    }

    private String generateUniqueStudentCode() {
        String code;
        do {
            code = "STU-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        } while (studentRepository.existsByStudentCode(code));
        return code;
    }
}
