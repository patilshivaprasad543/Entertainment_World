package com.example.demo.service;

import com.example.demo.model.EmailOtpVerification;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.repository.EmailOtpVerificationRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.service.PasswordService;
import jakarta.annotation.PostConstruct;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class EmailOtpService {

    private static final Logger log = LoggerFactory.getLogger(EmailOtpService.class);
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int OTP_EXPIRY_MINUTES = 5;
    private static final int RESEND_COOLDOWN_SECONDS = 60;
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int RATE_LIMIT_WINDOW_MINUTES = 15;
    private static final int RATE_LIMIT_MAX_REQUESTS = 5;

    private final EmailOtpVerificationRepository otpRepository;
    private final UserAccountRepository userAccountRepository;
    private final VendorNotificationRepository notificationRepository;
    private final AuditLogService auditLogService;
    private final JavaMailSender mailSender;
    private final CastingCompanyRepository castingCompanyRepository;
    private final PasswordService passwordService;

    @Value("${app.mail.enabled:true}")
    private boolean mailEnabled;

    @Value("${app.mail.dev-fallback:true}")
    private boolean mailDevFallback;

    @Value("${spring.mail.username:}")
    private String mailUsername;

    @Value("${spring.mail.password:}")
    private String mailPassword;

    @Value("${app.mail.from:}")
    private String mailFrom;

    @Value("${spring.mail.host:smtp.gmail.com}")
    private String mailHost;

    @Value("${spring.mail.port:587}")
    private int mailPort;

    @Value("${app.mail.webhook-url:}")
    private String mailWebhookUrl;

    @Value("${app.mail.webhook-secret:}")
    private String mailWebhookSecret;

    @Value("${app.mail.brevo-api-key:}")
    private String brevoApiKey;

    private final HttpClient webhookHttpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public EmailOtpService(
            EmailOtpVerificationRepository otpRepository,
            UserAccountRepository userAccountRepository,
            VendorNotificationRepository notificationRepository,
            AuditLogService auditLogService,
            ObjectProvider<JavaMailSender> mailSenderProvider) {
        this(otpRepository, userAccountRepository, notificationRepository, auditLogService, mailSenderProvider, null, null);
    }

    @Autowired
    public EmailOtpService(
            EmailOtpVerificationRepository otpRepository,
            UserAccountRepository userAccountRepository,
            VendorNotificationRepository notificationRepository,
            AuditLogService auditLogService,
            ObjectProvider<JavaMailSender> mailSenderProvider,
            ObjectProvider<CastingCompanyRepository> castingCompanyRepositoryProvider,
            ObjectProvider<PasswordService> passwordServiceProvider) {
        this.otpRepository = otpRepository;
        this.userAccountRepository = userAccountRepository;
        this.notificationRepository = notificationRepository;
        this.auditLogService = auditLogService;
        this.mailSender = mailSenderProvider.getIfAvailable();
        this.castingCompanyRepository = castingCompanyRepositoryProvider != null ? castingCompanyRepositoryProvider.getIfAvailable() : null;
        this.passwordService = passwordServiceProvider != null ? passwordServiceProvider.getIfAvailable() : null;
    }

    @PostConstruct
    void validateSmtpConfiguration() {
        if (!mailEnabled) {
            log.warn("Email OTP SMTP delivery is disabled (app.mail.enabled=false).");
            return;
        }
        if (isBrevoConfigured()) {
            log.info("Brevo HTTPS API configured for real-time OTP delivery.");
            return;
        }
        if (isWebhookConfigured()) {
            log.info("HTTPS mail webhook configured for real-time OTP delivery.");
            return;
        }
        if (mailSender == null) {
            log.error("SMTP configuration error: JavaMailSender bean is unavailable.");
            return;
        }
        boolean hasUser = mailUsername != null && !mailUsername.isBlank();
        boolean hasPass = mailPassword != null && !mailPassword.isBlank();
        if (!hasUser && !hasPass) {
            log.error("SMTP configuration error: MAIL_USERNAME and MAIL_PASSWORD environment variables are not set.");
        } else if (!hasUser) {
            log.error("SMTP configuration error: MAIL_USERNAME environment variable is not set.");
        } else if (!hasPass) {
            log.error("SMTP configuration error: MAIL_PASSWORD environment variable is not set.");
        } else {
            log.info("SMTP email service configured (host={}, port={}, auth=true, starttls=true).", mailHost, mailPort);
        }
    }

    @Transactional
    public Map<String, Object> sendOtp(String emailRaw, String roleRaw) {
        String email = normalizeEmail(emailRaw);
        UserRole role = parseRegistrableRole(roleRaw);

        if (userAccountRepository.existsByEmailAndRole(email, role)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This email is already registered for " + role.getDisplayName() + ". Please sign in instead.");
        }

        LocalDateTime now = LocalDateTime.now();

        // Resend cooldown (60 seconds)
        otpRepository.findFirstByEmailAndRoleAndInvalidatedFalseAndUsedFalseOrderByIdDesc(email, role)
                .ifPresent(latest -> {
                    if (latest.getResendAvailableAt() != null && latest.getResendAvailableAt().isAfter(now)) {
                        long wait = Math.max(1, Duration.between(now, latest.getResendAvailableAt()).getSeconds());
                        throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                                "Please wait " + wait + " seconds before requesting another OTP.");
                    }
                });

        // Rate limit (max 5 requests in 15 minutes per email+role)
        long recentCount = otpRepository.countByEmailAndRoleAndCreatedAtAfter(
                email, role, now.minusMinutes(RATE_LIMIT_WINDOW_MINUTES));
        if (recentCount >= RATE_LIMIT_MAX_REQUESTS) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many OTP requests. Please try again after 15 minutes.");
        }

        // Invalidate previous active OTPs for this email+role
        List<EmailOtpVerification> previous = otpRepository.findByEmailAndRoleAndInvalidatedFalseAndUsedFalse(email, role);
        for (EmailOtpVerification prev : previous) {
            prev.setInvalidated(true);
        }
        if (!previous.isEmpty()) {
            otpRepository.saveAll(previous);
        }

        String otp = String.format("%06d", 100000 + SECURE_RANDOM.nextInt(900000));
        EmailOtpVerification entity = new EmailOtpVerification();
        entity.setEmail(email);
        entity.setRole(role);
        entity.setOtpHash(sha256Hex(email + ":" + role.name() + ":" + otp));
        entity.setCreatedAt(now);
        entity.setExpiresAt(now.plusMinutes(OTP_EXPIRY_MINUTES));
        entity.setResendAvailableAt(now.plusSeconds(RESEND_COOLDOWN_SECONDS));
        entity.setFailedAttempts(0);
        entity.setVerified(false);
        entity.setUsed(false);
        entity.setInvalidated(false);
        EmailOtpVerification saved = otpRepository.save(entity);

        boolean devFallbackUsed = false;
        if (!isMailDeliveryConfigured()) {
            if (!mailDevFallback) {
                saved.setInvalidated(true);
                otpRepository.save(saved);
                log.error("OTP email send blocked: mail delivery disabled or credentials missing.");
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Email verification service is currently unavailable. Please contact support.");
            }
            devFallbackUsed = true;
            log.info("[DEV OTP FALLBACK] Signup OTP for {} ({}): {}", email, role.name(), otp);
        } else {
            try {
                sendOtpHtmlEmail(email, role, otp);
                log.info("Signup OTP email accepted by SMTP server for {} (role={}).", email, role.name());
            } catch (Exception ex) {
                saved.setInvalidated(true);
                otpRepository.save(saved);
                throw translateSmtpException(ex);
            }
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        if (devFallbackUsed) {
            res.put("deliveryMode", "DEV_FALLBACK");
            res.put("devOtp", otp);
            res.put("message", "SMTP mail is not configured locally. Use verification OTP: " + otp);
        } else {
            res.put("message", "A 6-digit verification OTP has been sent to " + email + ". It expires in 5 minutes (check Spam/Junk if not in Inbox).");
        }
        res.put("email", email);
        res.put("role", role.name());
        res.put("expiresInSeconds", OTP_EXPIRY_MINUTES * 60);
        res.put("resendCooldownSeconds", RESEND_COOLDOWN_SECONDS);
        return res;
    }

    @Transactional
    public Map<String, Object> verifyOtp(String emailRaw, String roleRaw, String otpRaw) {
        String email = normalizeEmail(emailRaw);
        UserRole role = parseRegistrableRole(roleRaw);
        String otp = otpRaw == null ? "" : otpRaw.trim();
        if (!otp.matches("^\\d{6}$")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid 6-digit OTP.");
        }

        EmailOtpVerification record = otpRepository
                .findFirstByEmailAndRoleAndInvalidatedFalseAndUsedFalseOrderByIdDesc(email, role)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "No active OTP found for this email. Please request a new OTP."));

        LocalDateTime now = LocalDateTime.now();
        if (!record.getExpiresAt().isAfter(now)) {
            record.setInvalidated(true);
            otpRepository.save(record);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "OTP has expired. Please request a new OTP.");
        }

        if (record.getFailedAttempts() >= MAX_FAILED_ATTEMPTS) {
            record.setInvalidated(true);
            otpRepository.save(record);
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Maximum incorrect attempts exceeded. Please request a new OTP.");
        }

        String candidateHash = sha256Hex(email + ":" + role.name() + ":" + otp);
        boolean matches = MessageDigest.isEqual(
                record.getOtpHash().getBytes(StandardCharsets.UTF_8),
                candidateHash.getBytes(StandardCharsets.UTF_8));

        if (!matches) {
            int attempts = record.getFailedAttempts() + 1;
            record.setFailedAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                record.setInvalidated(true);
            }
            otpRepository.save(record);
            int remaining = Math.max(0, MAX_FAILED_ATTEMPTS - attempts);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    remaining > 0
                            ? "Invalid OTP. " + remaining + " attempt(s) remaining."
                            : "Invalid OTP. Maximum attempts exceeded. Please request a new OTP.");
        }

        record.setVerified(true);
        record.setVerifiedAt(now);
        otpRepository.save(record);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("verified", true);
        res.put("email", email);
        res.put("role", role.name());
        res.put("message", "Email verified successfully! You may now complete your registration.");
        return res;
    }

    /**
     * Read-only validation that the email currently has an active, verified, unexpired OTP for the exact role.
     * Call before file uploads / entity persistence so failures do not prematurely burn a verified OTP.
     */
    public void assertVerifiedEmailOtp(String emailRaw, UserRole role) {
        validateVerifiedOtpRecord(emailRaw, role);
    }

    /**
     * Server-side enforcement called during registration.
     * Validates that the email was verified by OTP for the exact role and consumes the OTP (one-time use).
     */
    @Transactional
    public void consumeVerifiedEmailOtp(String emailRaw, UserRole role) {
        EmailOtpVerification record = validateVerifiedOtpRecord(emailRaw, role);
        record.setUsed(true);
        record.setUsedAt(LocalDateTime.now());
        otpRepository.save(record);
    }

    private EmailOtpVerification validateVerifiedOtpRecord(String emailRaw, UserRole role) {
        String email = normalizeEmail(emailRaw);
        EmailOtpVerification record = otpRepository
                .findFirstByEmailAndRoleAndInvalidatedFalseAndUsedFalseOrderByIdDesc(email, role)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Email OTP verification is required before completing registration."));

        if (!record.isVerified() || record.getVerifiedAt() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Please verify your email OTP before submitting registration.");
        }
        LocalDateTime now = LocalDateTime.now();
        if (record.getVerifiedAt().plusMinutes(30).isBefore(now)) {
            record.setInvalidated(true);
            otpRepository.save(record);
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Email verification session expired. Please verify a new OTP.");
        }
        return record;
    }

    public void notifyAdminsOfNewRegistration(UserAccount newUser) {
        List<UserAccount> admins = userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.ADMIN));
        for (UserAccount admin : admins) {
            notificationRepository.save(new VendorNotification(
                    admin,
                    "New Registration Pending Approval",
                    newUser.getFullName() + " (" + newUser.getEmail() + ") registered as "
                            + newUser.getRole().getDisplayName() + " and is awaiting Admin approval.",
                    "ADMIN_APPROVAL_REQUIRED",
                    newUser.getId()
            ));
        }
        auditLogService.record(newUser, "USER_REGISTERED_PENDING", "AUTH", newUser.getId(),
                null, "PENDING", "Verified email registration submitted for Admin approval.");
    }

    public void sendGenericEmailAsync(String toEmail, String subject, String htmlBody, String textBody) {
        if (!isMailDeliveryConfigured() || toEmail == null || toEmail.isBlank()) {
            return;
        }
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                deliverEmail(toEmail.trim(), subject, htmlBody, textBody);
            } catch (Exception ex) {
                log.warn("Optional email dispatch failed for {}: {}", toEmail, ex.getMessage());
            }
        });
    }

    public void sendApprovalDecisionEmail(UserAccount user, boolean approved, String reason) {
        if (!isMailDeliveryConfigured()) {
            return;
        }
        try {
            String subject = approved
                    ? "Entertainment World — Account Approved"
                    : "Entertainment World — Account Verification Update";
            String body = approved
                    ? "<div style='font-family:Segoe UI,Arial,sans-serif;max-width:560px;margin:auto;padding:24px;border:1px solid #e2e8f0;border-radius:12px;'>"
                    + "<h2 style='color:#0f172a;margin-top:0;'>Entertainment World</h2>"
                    + "<p>Hello " + escapeHtml(user.getFullName()) + ",</p>"
                    + "<p>Your <strong>" + escapeHtml(user.getRole().getDisplayName()) + "</strong> registration has been <strong style='color:#16a34a;'>APPROVED</strong> by the Admin team.</p>"
                    + "<p>You can now sign in and access your dashboard.</p>"
                    + "</div>"
                    : "<div style='font-family:Segoe UI,Arial,sans-serif;max-width:560px;margin:auto;padding:24px;border:1px solid #e2e8f0;border-radius:12px;'>"
                    + "<h2 style='color:#0f172a;margin-top:0;'>Entertainment World</h2>"
                    + "<p>Hello " + escapeHtml(user.getFullName()) + ",</p>"
                    + "<p>Your <strong>" + escapeHtml(user.getRole().getDisplayName()) + "</strong> registration was <strong style='color:#dc2626;'>REJECTED</strong> by Admin.</p>"
                    + (reason != null && !reason.isBlank() ? "<p><strong>Reason:</strong> " + escapeHtml(reason) + "</p>" : "")
                    + "<p>Please contact support if you believe this was in error.</p>"
                    + "</div>";
            String textBody = approved
                    ? "Hello " + user.getFullName() + ", your " + user.getRole().getDisplayName() + " registration has been APPROVED."
                    : "Hello " + user.getFullName() + ", your " + user.getRole().getDisplayName() + " registration was REJECTED."
                            + (reason != null && !reason.isBlank() ? " Reason: " + reason : "");
            deliverEmail(user.getEmail(), subject, body, textBody);
        } catch (Exception ignored) {
            // Do not fail Admin approval/rejection persistence if outbound notification email fails
        }
    }

    public void sendPlainEmail(String toEmail, String subject, String textBody) {
        if (!isMailDeliveryConfigured()) {
            return;
        }
        try {
            deliverEmail(toEmail, subject, null, textBody);
        } catch (Exception ignored) {
            // Non-blocking outbound invite notification
        }
    }

    private void sendOtpHtmlEmail(String toEmail, UserRole role, String otp) throws Exception {
        if (!isMailDeliveryConfigured()) {
            throw new IllegalStateException("Mail delivery is not configured.");
        }
        String subject = "Entertainment World — Email Verification OTP";
        String html = "<div style='font-family:Segoe UI,Arial,sans-serif;max-width:560px;margin:auto;padding:24px;border:1px solid #e2e8f0;border-radius:12px;background:#ffffff;'>"
                + "<div style='background:#0f172a;color:#ffffff;padding:14px 18px;border-radius:8px;margin-bottom:18px;'>"
                + "<strong style='font-size:16px;'>Entertainment World</strong>"
                + "<div style='font-size:12px;color:#cbd5e1;'>" + escapeHtml(role.getDisplayName()) + " Registration</div>"
                + "</div>"
                + "<p style='color:#1e293b;'>Use the following One-Time Password (OTP) to verify your email address:</p>"
                + "<div style='font-size:30px;font-weight:800;letter-spacing:8px;text-align:center;padding:16px;background:#f8fafc;border:1px dashed #94a3b8;border-radius:10px;color:#0f172a;margin:16px 0;'>"
                + otp
                + "</div>"
                + "<p style='color:#475569;font-size:13px;'>This OTP expires in <strong>" + OTP_EXPIRY_MINUTES + " minutes</strong> and can only be used once.</p>"
                + "<p style='color:#b91c1c;font-size:12px;background:#fef2f2;padding:10px 12px;border-radius:8px;border:1px solid #fecaca;'>"
                + "<strong>Security Warning:</strong> Never share this OTP with anyone. Entertainment World staff will never ask for your verification code."
                + "</p>"
                + "</div>";
        String textBody = "Your Entertainment World " + role.getDisplayName()
                + " verification OTP is: " + otp + ". It expires in " + OTP_EXPIRY_MINUTES + " minutes.";
        deliverEmail(toEmail, subject, html, textBody);
    }

    private ResponseStatusException translateSmtpException(Exception ex) {
        if (ex instanceof MailAuthenticationException || hasCause(ex, jakarta.mail.AuthenticationFailedException.class)) {
            log.error("SMTP authentication failed on host={} port={} (check Gmail App Password).", mailHost, mailPort);
            return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "SMTP authentication failed. Please verify the Gmail App Password configuration.");
        }
        if (hasCause(ex, AddressException.class) || hasCause(ex, SendFailedException.class)) {
            log.warn("OTP email rejected as invalid/undeliverable recipient ({}).", ex.getClass().getSimpleName());
            return new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The recipient email address appears invalid or undeliverable.");
        }
        if (hasCause(ex, SocketTimeoutException.class)) {
            log.error("SMTP connection/read timeout on host={} port={}.", mailHost, mailPort);
            return new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT,
                    "Mail server timed out while sending the verification email. Please try again.");
        }
        if (hasCause(ex, ConnectException.class) || hasCause(ex, UnknownHostException.class)) {
            log.error("Unable to connect to SMTP server host={} port={} ({}).", mailHost, mailPort, ex.getClass().getSimpleName());
            return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to connect to the SMTP mail server. Please try again shortly.");
        }
        log.error("Unexpected SMTP error on host={} port={}: {}", mailHost, mailPort, ex.getClass().getSimpleName());
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Unable to send verification email right now. Please try again shortly.");
    }

    private boolean hasCause(Throwable ex, Class<? extends Throwable> target) {
        Throwable cur = ex;
        while (cur != null) {
            if (target.isInstance(cur)) {
                return true;
            }
            cur = cur.getCause();
        }
        return false;
    }

    private boolean isWebhookConfigured() {
        return mailEnabled && mailWebhookUrl != null && !mailWebhookUrl.isBlank();
    }

    private boolean isBrevoConfigured() {
        return mailEnabled && brevoApiKey != null && !brevoApiKey.isBlank();
    }

    private boolean isMailDeliveryConfigured() {
        return isBrevoConfigured() || isWebhookConfigured() || isSmtpConfigured();
    }

    private boolean isSmtpConfigured() {
        return mailEnabled
                && mailSender != null
                && mailUsername != null && !mailUsername.isBlank()
                && mailPassword != null && !mailPassword.isBlank();
    }

    private void deliverEmail(String toEmail, String subject, String htmlBody, String textBody) throws Exception {
        if (isBrevoConfigured()) {
            sendViaBrevo(toEmail, subject, htmlBody, textBody);
            return;
        }
        if (isWebhookConfigured()) {
            sendViaWebhook(toEmail, subject, htmlBody, textBody);
            return;
        }
        if (!isSmtpConfigured()) {
            throw new IllegalStateException("SMTP is not configured.");
        }
        boolean hasHtml = htmlBody != null && !htmlBody.isBlank();
        MimeMessage message = mailSender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, hasHtml, StandardCharsets.UTF_8.name());
        helper.setFrom(resolveFromAddress());
        helper.setTo(toEmail);
        helper.setSubject(subject);
        if (hasHtml && textBody != null && !textBody.isBlank()) {
            helper.setText(textBody, htmlBody);
        } else if (hasHtml) {
            helper.setText(htmlBody, true);
        } else {
            helper.setText(textBody != null ? textBody : "", false);
        }
        mailSender.send(message);
    }

    private void sendViaWebhook(String toEmail, String subject, String htmlBody, String textBody) throws Exception {
        String secret = mailWebhookSecret == null ? "" : mailWebhookSecret.trim();
        String payload = "{"
                + "\"secret\":" + toJsonString(secret) + ","
                + "\"to\":" + toJsonString(toEmail) + ","
                + "\"subject\":" + toJsonString(subject) + ","
                + "\"html\":" + toJsonString(htmlBody) + ","
                + "\"text\":" + toJsonString(textBody)
                + "}";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(mailWebhookUrl.trim()))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = webhookHttpClient.send(
                request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        int status = response.statusCode();
        String body = response.body() == null ? "" : response.body();
        if (status < 200 || status >= 300) {
            throw new IllegalStateException("Mail webhook returned HTTP " + status + ": " + body);
        }
        if (body.replaceAll("\\s+", "").contains("\"ok\":false")) {
            throw new IllegalStateException("Mail webhook rejected delivery: " + body);
        }
    }


    private void sendViaBrevo(String toEmail, String subject, String htmlBody, String textBody) throws Exception {
        String fromEmail = resolveFromAddress();
        if (fromEmail == null || fromEmail.isBlank()) {
            throw new IllegalStateException("Sender email (app.mail.from / MAIL_USERNAME) is not configured for Brevo.");
        }
        boolean hasHtml = htmlBody != null && !htmlBody.isBlank();
        String bodyField = hasHtml
                ? "\"htmlContent\":" + toJsonString(htmlBody)
                : "\"textContent\":" + toJsonString(textBody != null ? textBody : "");
        String payload = "{"
                + "\"sender\":{\"name\":\"Entertainment World\",\"email\":" + toJsonString(fromEmail) + "},"
                + "\"to\":[{\"email\":" + toJsonString(toEmail) + "}],"
                + "\"subject\":" + toJsonString(subject) + ","
                + bodyField
                + "}";
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.brevo.com/v3/smtp/email"))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("api-key", brevoApiKey.trim())
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = webhookHttpClient.send(
                request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        int status = response.statusCode();
        String body = response.body() == null ? "" : response.body();
        if (status < 200 || status >= 300) {
            log.error("Brevo API delivery failed with HTTP {}: {}", status, body);
            throw new IllegalStateException("Brevo API returned HTTP " + status + ": " + body);
        }
    }

    private static String toJsonString(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(value.length() + 16);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\b':
                    sb.append("\\b");
                    break;
                case '\f':
                    sb.append("\\f");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                    break;
            }
        }
        sb.append('"');
        return sb.toString();
    }

    private String resolveFromAddress() {
        return (mailFrom != null && !mailFrom.isBlank()) ? mailFrom.trim() : mailUsername.trim();
    }

    private String normalizeEmail(String emailRaw) {
        String email = emailRaw == null ? "" : emailRaw.trim().toLowerCase();
        if (email.isEmpty() || !EMAIL_PATTERN.matcher(email).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid email address.");
        }
        return email;
    }

    private UserRole parseRegistrableRole(String roleRaw) {
        if (roleRaw == null || roleRaw.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration role is required.");
        }
        try {
            UserRole role = UserRole.valueOf(roleRaw.trim().toUpperCase());
            if (role == UserRole.ADMIN) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Admin accounts cannot register via OTP.");
            }
            return role;
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid registration role: " + roleRaw);
        }
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ==================== FORGOT PASSWORD OTP & RESET ====================

    private UserRole resolvePasswordResetRole(String email, UserRole requestedRole) {
        if (userAccountRepository.findByEmailAndRole(email, requestedRole).isPresent()) {
            return requestedRole;
        }
        if (Set.of(UserRole.USER, UserRole.ACTOR, UserRole.INFLUENCER).contains(requestedRole)) {
            for (UserRole altRole : List.of(UserRole.USER, UserRole.ACTOR, UserRole.INFLUENCER)) {
                if (altRole != requestedRole && userAccountRepository.findByEmailAndRole(email, altRole).isPresent()) {
                    return altRole;
                }
            }
        }
        return requestedRole;
    }

    @Transactional
    public Map<String, Object> sendPasswordResetOtp(String emailRaw, String roleRaw) {
        String email = normalizeEmail(emailRaw);
        UserRole role = resolvePasswordResetRole(email, parseRegistrableRole(roleRaw));

        boolean exists = userAccountRepository.findByEmailAndRole(email, role).isPresent()
                || (role == UserRole.CASTING && castingCompanyRepository != null
                && castingCompanyRepository.findByCompanyEmailIgnoreCase(email).isPresent());
        if (!exists) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "No " + role.getDisplayName() + " account found with this email address.");
        }

        LocalDateTime now = LocalDateTime.now();
        otpRepository.findFirstByEmailAndRoleAndInvalidatedFalseAndUsedFalseOrderByIdDesc(email, role)
                .ifPresent(latest -> {
                    if (latest.getResendAvailableAt() != null && latest.getResendAvailableAt().isAfter(now)) {
                        long wait = Math.max(1, Duration.between(now, latest.getResendAvailableAt()).getSeconds());
                        throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                                "Please wait " + wait + " seconds before requesting another OTP.");
                    }
                });

        List<EmailOtpVerification> previous = otpRepository.findByEmailAndRoleAndInvalidatedFalseAndUsedFalse(email, role);
        for (EmailOtpVerification prev : previous) {
            prev.setInvalidated(true);
        }
        if (!previous.isEmpty()) {
            otpRepository.saveAll(previous);
        }

        String otp = String.format("%06d", 100000 + SECURE_RANDOM.nextInt(900000));
        EmailOtpVerification entity = new EmailOtpVerification();
        entity.setEmail(email);
        entity.setRole(role);
        entity.setOtpHash(sha256Hex("RESET:" + email + ":" + role.name() + ":" + otp));
        entity.setCreatedAt(now);
        entity.setExpiresAt(now.plusMinutes(OTP_EXPIRY_MINUTES));
        entity.setResendAvailableAt(now.plusSeconds(RESEND_COOLDOWN_SECONDS));
        entity.setFailedAttempts(0);
        entity.setVerified(false);
        entity.setUsed(false);
        entity.setInvalidated(false);
        EmailOtpVerification saved = otpRepository.save(entity);

        boolean devFallbackUsed = false;
        if (!isMailDeliveryConfigured()) {
            if (!mailDevFallback) {
                saved.setInvalidated(true);
                otpRepository.save(saved);
                throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Email service is currently unavailable. Please check MAIL_USERNAME and MAIL_PASSWORD.");
            }
            devFallbackUsed = true;
            log.info("[DEV OTP FALLBACK] Password reset OTP for {} ({}): {}", email, role.name(), otp);
        } else {
            try {
                String subject = "Entertainment World — Password Reset OTP (" + role.getDisplayName() + ")";
                String html = "<div style='font-family:Inter,Arial,sans-serif;max-width:520px;margin:0 auto;padding:24px;border:1px solid #ece6de;border-radius:14px;'>"
                        + "<h2 style='margin:0 0 8px;color:#141418;'>Password Reset Verification</h2>"
                        + "<p style='color:#4b5563;font-size:14px;'>Use the OTP below to reset your <strong>"
                        + escapeHtml(role.getDisplayName()) + "</strong> password:</p>"
                        + "<div style='margin:18px 0;padding:14px;text-align:center;background:#fff1f2;border:1px solid #fecdd3;border-radius:10px;font-size:28px;font-weight:800;letter-spacing:6px;color:#e11d48;'>"
                        + otp + "</div>"
                        + "<p style='color:#6b7280;font-size:12px;'>This OTP expires in 5 minutes. If you did not request a password reset, ignore this email.</p>"
                        + "</div>";
                String textBody = "Your Entertainment World password reset OTP (" + role.getDisplayName()
                        + ") is: " + otp + ". It expires in 5 minutes.";
                deliverEmail(email, subject, html, textBody);
                log.info("Password reset OTP email accepted for delivery to {} (role={}).", email, role.name());
            } catch (Exception ex) {
                saved.setInvalidated(true);
                otpRepository.save(saved);
                throw translateSmtpException(ex);
            }
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("success", true);
        res.put("email", email);
        res.put("role", role.name());
        if (devFallbackUsed) {
            res.put("deliveryMode", "DEV_FALLBACK");
            res.put("devOtp", otp);
            res.put("message", "SMTP mail is not configured locally. Use reset OTP: " + otp);
        } else {
            res.put("message", "Password reset OTP sent to " + email + ". Please check your inbox (or Spam/Junk folder).");
        }
        return res;
    }

    @Transactional
    public Map<String, Object> verifyPasswordResetOtp(String emailRaw, String roleRaw, String otpRaw) {
        String email = normalizeEmail(emailRaw);
        UserRole role = resolvePasswordResetRole(email, parseRegistrableRole(roleRaw));
        String otp = otpRaw == null ? "" : otpRaw.trim();
        if (!otp.matches("^\\d{6}$")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid 6-digit OTP.");
        }

        EmailOtpVerification record = otpRepository
                .findFirstByEmailAndRoleAndInvalidatedFalseAndUsedFalseOrderByIdDesc(email, role)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "No active OTP found for this email. Please request a new OTP."));

        LocalDateTime now = LocalDateTime.now();
        if (!record.getExpiresAt().isAfter(now)) {
            record.setInvalidated(true);
            otpRepository.save(record);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "OTP has expired. Please request a new OTP.");
        }
        if (record.getFailedAttempts() >= MAX_FAILED_ATTEMPTS) {
            record.setInvalidated(true);
            otpRepository.save(record);
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Maximum incorrect attempts exceeded. Please request a new OTP.");
        }

        String candidateHash = sha256Hex("RESET:" + email + ":" + role.name() + ":" + otp);
        boolean matches = MessageDigest.isEqual(
                record.getOtpHash().getBytes(StandardCharsets.UTF_8),
                candidateHash.getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            int attempts = record.getFailedAttempts() + 1;
            record.setFailedAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                record.setInvalidated(true);
            }
            otpRepository.save(record);
            int remaining = Math.max(0, MAX_FAILED_ATTEMPTS - attempts);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    remaining > 0
                            ? "Invalid OTP. " + remaining + " attempt(s) remaining."
                            : "Invalid OTP. Maximum attempts exceeded. Please request a new OTP.");
        }

        record.setVerified(true);
        record.setVerifiedAt(now);
        otpRepository.save(record);

        return Map.of(
                "success", true,
                "verified", true,
                "email", email,
                "role", role.name(),
                "message", "OTP verified! Now enter your new password."
        );
    }

    @Transactional
    public Map<String, Object> resetPasswordWithOtp(
            String emailRaw, String roleRaw, String newPassword, String confirmPassword) {
        String email = normalizeEmail(emailRaw);
        UserRole role = resolvePasswordResetRole(email, parseRegistrableRole(roleRaw));
        if (newPassword == null || newPassword.length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must be at least 6 characters.");
        }
        if (!newPassword.equals(confirmPassword)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password and Confirm password do not match.");
        }

        EmailOtpVerification record = otpRepository
                .findFirstByEmailAndRoleAndInvalidatedFalseAndUsedFalseOrderByIdDesc(email, role)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Please verify your email OTP before resetting your password."));

        LocalDateTime now = LocalDateTime.now();
        if (!record.isVerified()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please verify your OTP first.");
        }
        if (!record.getExpiresAt().isAfter(now)) {
            record.setInvalidated(true);
            otpRepository.save(record);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "OTP has expired. Please request a new OTP.");
        }

        boolean updated = false;
        Optional<UserAccount> userOpt = userAccountRepository.findByEmailAndRole(email, role);
        if (userOpt.isPresent()) {
            UserAccount user = userOpt.get();
            user.setPassword(newPassword);
            userAccountRepository.save(user);
            updated = true;
            auditLogService.record(user, "PASSWORD_RESET", role.name(), user.getId(), null, "RESET",
                    "User reset password via Email OTP");
        }
        if (role == UserRole.CASTING && castingCompanyRepository != null && passwordService != null) {
            Optional<CastingCompany> ccOpt = castingCompanyRepository.findByCompanyEmailIgnoreCase(email);
            if (ccOpt.isPresent()) {
                CastingCompany cc = ccOpt.get();
                cc.setPasswordHash(passwordService.hash(newPassword));
                castingCompanyRepository.save(cc);
                updated = true;
            }
        }
        if (!updated) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "No " + role.getDisplayName() + " account found with this email.");
        }

        record.setUsed(true);
        otpRepository.save(record);

        return Map.of(
                "success", true,
                "message", "Password reset successful! You can now sign in with your new password."
        );
    }
    }
