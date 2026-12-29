package com.library.service;

import com.library.exception.BadRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

@Service
public class OtpDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(OtpDeliveryService.class);

    public record DeliveryResult(boolean deliveredExternally, String deliveryMode, String devOtpPreview) {}

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${app.otp.twilio-account-sid:}")
    private String twilioSid;

    @Value("${app.otp.twilio-auth-token:}")
    private String twilioToken;

    @Value("${app.otp.twilio-from-number:}")
    private String twilioFrom;

    @Value("${app.otp.dev-preview:false}")
    private boolean devPreviewEnabled;

    public OtpDeliveryService(ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.mailSenderProvider = mailSenderProvider;
    }

    public boolean isEmailConfigured() {
        return mailHost != null && !mailHost.isBlank()
                && mailUsername != null && !mailUsername.isBlank()
                && mailPassword != null && !mailPassword.isBlank()
                && mailSenderProvider.getIfAvailable() != null;
    }

    public boolean isSmsConfigured() {
        return twilioSid != null && !twilioSid.isBlank()
                && twilioToken != null && !twilioToken.isBlank()
                && twilioFrom != null && !twilioFrom.isBlank();
    }

    public boolean isDevPreviewEnabled() {
        return devPreviewEnabled;
    }

    public DeliveryResult sendOtp(String channel, String target, String fullName, String otp) {
        String normalizedChannel = channel != null ? channel.trim().toUpperCase() : "EMAIL";

        if ("EMAIL".equals(normalizedChannel)) {
            if (isEmailConfigured()) {
                sendEmailOtp(target, fullName, otp);
                return new DeliveryResult(true, "EMAIL", null);
            }
            if (devPreviewEnabled) {
                log.info("[DEV OTP PREVIEW] Email SMTP not configured. Generated reset OTP for {} -> {}", target, otp);
                return new DeliveryResult(false, "DEV_PREVIEW", otp);
            }
            throw new BadRequestException("Gmail / SMTP email service is not configured. Configure MAIL_HOST, MAIL_USERNAME, and MAIL_PASSWORD in environment variables.");
        }

        if ("SMS".equals(normalizedChannel)) {
            if (isSmsConfigured()) {
                sendSmsOtp(target, otp);
                return new DeliveryResult(true, "SMS", null);
            }
            if (devPreviewEnabled) {
                log.info("[DEV OTP PREVIEW] SMS gateway not configured. Generated reset OTP for {} -> {}", target, otp);
                return new DeliveryResult(false, "DEV_PREVIEW", otp);
            }
            throw new BadRequestException("Mobile SMS gateway is not configured. Configure SMS_TWILIO_SID, SMS_TWILIO_TOKEN, and SMS_TWILIO_FROM.");
        }

        throw new BadRequestException("Unsupported OTP delivery channel: " + normalizedChannel + ". Use EMAIL or SMS.");
    }

    private void sendEmailOtp(String toEmail, String fullName, String otp) {
        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            throw new BadRequestException("Email sender bean is unavailable.");
        }
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setFrom(mailUsername);
            msg.setTo(toEmail);
            msg.setSubject("LibraNova - Password Reset OTP");
            msg.setText("Hello " + (fullName != null ? fullName : "User") + ",\n\n"
                    + "Your 6-digit OTP to reset your LibraNova password is: " + otp + "\n\n"
                    + "This OTP is valid for 10 minutes. Never share this code with anyone.\n\n"
                    + "Regards,\nLibraNova — Smart Library Management System");
            sender.send(msg);
        } catch (Exception ex) {
            log.error("Failed sending password reset email OTP to {}", toEmail, ex);
            throw new BadRequestException("Unable to send OTP email right now: " + ex.getMessage());
        }
    }

    private void sendSmsOtp(String toPhone, String otp) {
        String normalizedPhone = normalizePhoneForSms(toPhone);
        String bodyText = "LibraNova Password Reset OTP: " + otp + " (valid for 10 minutes). Do not share.";
        String form = "To=" + URLEncoder.encode(normalizedPhone, StandardCharsets.UTF_8)
                + "&From=" + URLEncoder.encode(twilioFrom.trim(), StandardCharsets.UTF_8)
                + "&Body=" + URLEncoder.encode(bodyText, StandardCharsets.UTF_8);

        String auth = Base64.getEncoder().encodeToString((twilioSid.trim() + ":" + twilioToken.trim()).getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.twilio.com/2010-04-01/Accounts/" + twilioSid.trim() + "/Messages.json"))
                .header("Authorization", "Basic " + auth)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .timeout(Duration.ofSeconds(15))
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.error("Twilio SMS delivery failed (HTTP {}): {}", response.statusCode(), response.body());
                throw new BadRequestException("Failed to send SMS OTP (gateway HTTP " + response.statusCode() + ").");
            }
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception ex) {
            log.error("Error invoking SMS gateway for {}", normalizedPhone, ex);
            throw new BadRequestException("Unable to send SMS OTP right now: " + ex.getMessage());
        }
    }

    private String normalizePhoneForSms(String raw) {
        String trimmed = raw.replaceAll("[\\s()-]", "");
        if (trimmed.startsWith("+")) return trimmed;
        String digits = trimmed.replaceAll("[^0-9]", "");
        if (digits.length() == 10) return "+91" + digits;
        return "+" + digits;
    }
}
