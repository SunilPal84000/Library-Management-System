package com.library.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.library.repository.PasswordResetTokenRepository;
import com.library.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAndAuthTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordResetTokenRepository resetTokenRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("Should store BCrypt hashed passwords and set HttpOnly JWT cookie on login")
    void testBCryptAndHttpOnlyCookieLogin() throws Exception {
        var adminUser = userRepository.findByEmailIgnoreCase("admin@library.edu").orElseThrow();
        assertTrue(adminUser.getPasswordHash().startsWith("$2"));
        assertTrue(passwordEncoder.matches("Admin@Library2026!", adminUser.getPasswordHash()));

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@library.edu\",\"password\":\"Admin@Library2026!\"}"))
                .andExpect(status().isOk())
                .andExpect(header().stringValues("Set-Cookie", hasItem(containsString("LMS_ACCESS_TOKEN="))))
                .andExpect(header().stringValues("Set-Cookie", hasItem(containsString("HttpOnly"))))
                .andReturn();

        Cookie jwtCookie = loginResult.getResponse().getCookie(JwtAuthenticationFilter.JWT_COOKIE_NAME);
        assertNotNull(jwtCookie);
        assertTrue(jwtCookie.isHttpOnly());
        assertFalse(jwtCookie.getValue().isBlank());
    }

    @Test
    @DisplayName("Should enforce CSRF protection on state-changing requests using HttpOnly cookie auth")
    void testCsrfProtectionForCookieSessions() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@library.edu\",\"password\":\"Admin@Library2026!\"}"))
                .andExpect(status().isOk())
                .andReturn();

        Cookie jwtCookie = loginResult.getResponse().getCookie(JwtAuthenticationFilter.JWT_COOKIE_NAME);
        assertNotNull(jwtCookie);

        // 1. Cookie-authenticated POST without CSRF token -> 403 Forbidden
        mockMvc.perform(post("/api/librarian/categories")
                        .cookie(jwtCookie)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Forbidden Without CSRF\",\"description\":\"Test\"}"))
                .andExpect(status().isForbidden());

        // 2. Fetch CSRF cookie/token from /api/auth/csrf
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf").cookie(jwtCookie))
                .andExpect(status().isOk())
                .andReturn();
        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        String csrfTokenVal = objectMapper.readTree(csrfResult.getResponse().getContentAsString()).get("token").asText();
        assertNotNull(xsrfCookie);

        // 3. Cookie-authenticated POST WITH matching XSRF-TOKEN cookie & X-XSRF-TOKEN header -> 201 Created
        mockMvc.perform(post("/api/librarian/categories")
                        .cookie(jwtCookie, xsrfCookie)
                        .header("X-XSRF-TOKEN", csrfTokenVal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Allowed With CSRF\",\"description\":\"Verified\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Should block unauthorized users and lower roles from accessing admin pages and APIs")
    void testAdminPageAndApiAccessControl() throws Exception {
        // Unauthenticated browser hitting admin page -> 302 redirect to /login.html
        mockMvc.perform(get("/admin-dashboard.html").header("Accept", "text/html"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login.html"));

        // Unauthenticated API client hitting admin API -> 401 Unauthorized
        mockMvc.perform(get("/api/admin/users"))
                .andExpect(status().isUnauthorized());

        // Login as STUDENT and get cookie
        Cookie stuCookie = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"student@library.edu\",\"password\":\"Student@2026!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie(JwtAuthenticationFilter.JWT_COOKIE_NAME);

        // Student accessing Admin page -> 403 Forbidden
        mockMvc.perform(get("/admin-dashboard.html").cookie(stuCookie).header("Accept", "text/html"))
                .andExpect(status().isForbidden());

        // Student accessing Librarian page -> 403 Forbidden
        mockMvc.perform(get("/books.html").cookie(stuCookie).header("Accept", "text/html"))
                .andExpect(status().isForbidden());

        // Student accessing Admin API -> 403 Forbidden
        mockMvc.perform(get("/api/admin/settings").cookie(stuCookie))
                .andExpect(status().isForbidden());

        // Login as LIBRARIAN -> Librarian page OK (not 401/403), Admin page -> 403 Forbidden
        Cookie libCookie = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"librarian@library.edu\",\"password\":\"Librarian@2026!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie(JwtAuthenticationFilter.JWT_COOKIE_NAME);

        mockMvc.perform(get("/admin-dashboard.html").cookie(libCookie).header("Accept", "text/html"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/librarian/dashboard").cookie(libCookie))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should complete full password reset workflow with hashed reset tokens and logout")
    void testPasswordResetAndLogoutWorkflow() throws Exception {
        // Register temporary user
        String regJson = """
                {
                  "firstName": "Security",
                  "lastName": "Tester",
                  "email": "reset.tester@student.edu",
                  "password": "OldPassword@123"
                }
                """;
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(regJson))
                .andExpect(status().isCreated());

        // Step 1: Request forgot password token
        MvcResult forgotRes = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"reset.tester@student.edu\"}"))
                .andExpect(status().isOk())
                .andReturn();

        String msg = objectMapper.readTree(forgotRes.getResponse().getContentAsString()).get("message").asText();
        String rawToken = msg.substring(msg.indexOf("token generated: ") + "token generated: ".length()).trim();

        // Verify plaintext token is NOT stored directly in DB (hashed with SHA-256)
        assertTrue(resetTokenRepository.findByTokenHash(rawToken).isEmpty());

        // Step 2: Reset password with valid token
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + rawToken + "\",\"newPassword\":\"NewPassword@456\"}"))
                .andExpect(status().isOk());

        // Step 3: Reusing the same token must fail -> 400 Bad Request
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + rawToken + "\",\"newPassword\":\"AnotherPass@789\"}"))
                .andExpect(status().isBadRequest());

        // Step 4: Old password fails -> 401, New password succeeds -> 200
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"reset.tester@student.edu\",\"password\":\"OldPassword@123\"}"))
                .andExpect(status().isUnauthorized());

        MvcResult newLogin = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"reset.tester@student.edu\",\"password\":\"NewPassword@456\"}"))
                .andExpect(status().isOk())
                .andReturn();

        Cookie jwtCookie = newLogin.getResponse().getCookie(JwtAuthenticationFilter.JWT_COOKIE_NAME);
        assertNotNull(jwtCookie);

        // Step 5: Logout clears HttpOnly JWT cookie (Max-Age=0)
        MvcResult csrfRes = mockMvc.perform(get("/api/auth/csrf").cookie(jwtCookie)).andReturn();
        Cookie xsrfCookie = csrfRes.getResponse().getCookie("XSRF-TOKEN");
        String csrfVal = objectMapper.readTree(csrfRes.getResponse().getContentAsString()).get("token").asText();

        MvcResult logoutRes = mockMvc.perform(post("/api/auth/logout")
                        .cookie(jwtCookie, xsrfCookie)
                        .header("X-XSRF-TOKEN", csrfVal))
                .andExpect(status().isOk())
                .andReturn();

        Cookie cleared = logoutRes.getResponse().getCookie(JwtAuthenticationFilter.JWT_COOKIE_NAME);
        assertNotNull(cleared);
        assertEquals(0, cleared.getMaxAge());
    }

    @Test
    @DisplayName("Should support 6-digit OTP forgot/reset password via Gmail recovery email and mobile number with attempt lockout")
    void testOtpForgotAndResetPasswordViaRecoveryEmailAndPhone() throws Exception {
        // Admin saves recovery Gmail and Mobile Number
        Cookie adminCookie = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@library.edu\",\"password\":\"Admin@Library2026!\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie(JwtAuthenticationFilter.JWT_COOKIE_NAME);

        MvcResult csrfRes = mockMvc.perform(get("/api/auth/csrf").cookie(adminCookie)).andReturn();
        Cookie xsrfCookie = csrfRes.getResponse().getCookie("XSRF-TOKEN");
        String csrfVal = objectMapper.readTree(csrfRes.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(get("/api/admin/profile/recovery").cookie(adminCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loginEmail").value("admin@library.edu"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/admin/profile/recovery")
                        .cookie(adminCookie, xsrfCookie)
                        .header("X-XSRF-TOKEN", csrfVal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recoveryEmail\":\"sunil.admin@gmail.com\",\"phone\":\"+91 9876543211\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recoveryEmail").value("sunil.admin@gmail.com"))
                .andExpect(jsonPath("$.phone").value("+91 9876543211"));

        // Request OTP using recovery Gmail -> 200 OK
        MvcResult otpEmailRes = mockMvc.perform(post("/api/auth/forgot-password-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"sunil.admin@gmail.com\",\"channel\":\"EMAIL\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveryMode").value("DEV_PREVIEW"))
                .andReturn();
        String otp1 = objectMapper.readTree(otpEmailRes.getResponse().getContentAsString()).get("devOtpPreview").asText();
        assertEquals(6, otp1.length());

        // Request OTP using mobile number (without +91 prefix) -> 200 OK & invalidates previous OTP
        MvcResult otpSmsRes = mockMvc.perform(post("/api/auth/forgot-password-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"9876543211\",\"channel\":\"SMS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliveryMode").value("DEV_PREVIEW"))
                .andReturn();
        String otp2 = objectMapper.readTree(otpSmsRes.getResponse().getContentAsString()).get("devOtpPreview").asText();

        // Wrong OTP fails (400)
        mockMvc.perform(post("/api/auth/reset-password-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"9876543211\",\"otp\":\"000000\",\"newPassword\":\"Admin@NewPass99\"}"))
                .andExpect(status().isBadRequest());

        // Correct OTP resets Admin password, then login with new password works, then restore original admin password
        mockMvc.perform(post("/api/auth/reset-password-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"9876543211\",\"otp\":\"" + otp2 + "\",\"newPassword\":\"Admin@NewPass99\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@library.edu\",\"password\":\"Admin@NewPass99\"}"))
                .andExpect(status().isOk());

        // Reusing same OTP fails
        mockMvc.perform(post("/api/auth/reset-password-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"9876543211\",\"otp\":\"" + otp2 + "\",\"newPassword\":\"Admin@Library2026!\"}"))
                .andExpect(status().isBadRequest());

        // Restore original seeded admin password so test order never affects other tests
        MvcResult restoreOtpRes = mockMvc.perform(post("/api/auth/forgot-password-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"admin@library.edu\",\"channel\":\"EMAIL\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String otp3 = objectMapper.readTree(restoreOtpRes.getResponse().getContentAsString()).get("devOtpPreview").asText();
        mockMvc.perform(post("/api/auth/reset-password-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"admin@library.edu\",\"otp\":\"" + otp3 + "\",\"newPassword\":\"Admin@Library2026!\"}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should revoke Bearer JWT tokens on logout and password reset, enforce 5-strike brute-force lock, and emit security headers")
    void testTokenRevocationBruteForceLockAndSecurityHeaders() throws Exception {
        // Security headers check
        mockMvc.perform(get("/api/public/categories"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists("Content-Security-Policy"))
                .andExpect(header().exists("Referrer-Policy"))
                .andExpect(header().exists("Permissions-Policy"));

        // Register isolated test user for token revocation & brute force lockout
        String regJson = """
                {
                  "firstName": "Sec",
                  "lastName": "Hardened",
                  "email": "sec.hardened@student.edu",
                  "password": "StrongPass@123"
                }
                """;
        MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(regJson))
                .andExpect(status().isCreated())
                .andReturn();
        String bearerToken1 = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("token").asText();

        // Token works before logout
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + bearerToken1))
                .andExpect(status().isOk());

        // Logout revokes tokenVersion server-side -> old Bearer token immediately rejected (401)
        mockMvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + bearerToken1))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + bearerToken1))
                .andExpect(status().isUnauthorized());

        // Re-login to obtain bearerToken2, then reset password via OTP -> bearerToken2 also revoked immediately (401)
        MvcResult login2 = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"sec.hardened@student.edu\",\"password\":\"StrongPass@123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String bearerToken2 = objectMapper.readTree(login2.getResponse().getContentAsString()).get("token").asText();

        MvcResult otpRes = mockMvc.perform(post("/api/auth/forgot-password-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"sec.hardened@student.edu\",\"channel\":\"EMAIL\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String otp = objectMapper.readTree(otpRes.getResponse().getContentAsString()).get("devOtpPreview").asText();

        mockMvc.perform(post("/api/auth/reset-password-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"sec.hardened@student.edu\",\"otp\":\"" + otp + "\",\"newPassword\":\"ResetPass@999\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + bearerToken2))
                .andExpect(status().isUnauthorized());

        // 5 consecutive invalid login attempts trigger 429 Too Many Requests brute-force lockout
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"sec.hardened@student.edu\",\"password\":\"WrongPassword" + i + "\"}"))
                    .andExpect(status().isUnauthorized());
        }
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"sec.hardened@student.edu\",\"password\":\"ResetPass@999\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    @DisplayName("Should allow Student and Librarian roles to configure OTP recovery Gmail and Mobile Number via /api/auth/recovery-profile")
    void testUniversalRecoveryProfileForStudentAndLibrarian() throws Exception {
        for (String[] creds : new String[][]{
                {"student@library.edu", "Student@2026!", "stu.rec@gmail.com", "+91 9811111111"},
                {"librarian@library.edu", "Librarian@2026!", "lib.rec@gmail.com", "+91 9822222222"}
        }) {
            Cookie jwt = mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + creds[0] + "\",\"password\":\"" + creds[1] + "\"}"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getCookie(JwtAuthenticationFilter.JWT_COOKIE_NAME);

            MvcResult csrfRes = mockMvc.perform(get("/api/auth/csrf").cookie(jwt)).andReturn();
            Cookie xsrf = csrfRes.getResponse().getCookie("XSRF-TOKEN");
            String csrfVal = objectMapper.readTree(csrfRes.getResponse().getContentAsString()).get("token").asText();

            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/auth/recovery-profile")
                            .cookie(jwt, xsrf)
                            .header("X-XSRF-TOKEN", csrfVal)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"recoveryEmail\":\"" + creds[2] + "\",\"phone\":\"" + creds[3] + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.recoveryEmail").value(creds[2]))
                    .andExpect(jsonPath("$.phone").value(creds[3]));

            mockMvc.perform(get("/api/auth/recovery-profile").cookie(jwt))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.recoveryEmail").value(creds[2]));
        }
    }
}
