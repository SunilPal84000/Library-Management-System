package com.library.service;

import com.library.dto.AuthDtos;
import com.library.entity.*;
import com.library.exception.BadRequestException;
import com.library.exception.ResourceNotFoundException;
import com.library.repository.*;
import com.library.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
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

        String token = jwtService.generateToken(user.getEmail(), roleNames, user.getId());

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
        String token = jwtService.generateToken(user.getEmail(), roleNames, user.getId());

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
        userRepository.save(user);

        resetToken.setUsed(true);
        resetTokenRepository.save(resetToken);

        return new AuthDtos.MessageResponse("Password has been reset successfully. You can now login with your new password.");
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

    public AuthDtos.MessageResponse logout(String email) {
        return new AuthDtos.MessageResponse("Logged out successfully for " + email + ". Discard JWT token on client.");
    }

    private String generateUniqueStudentCode() {
        String code;
        do {
            code = "STU-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        } while (studentRepository.existsByStudentCode(code));
        return code;
    }
}
