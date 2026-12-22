package com.example.demo.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * AES-256-GCM encryption for sensitive actor KYC/bank details (PAN, bank account, IFSC, UPI)
 * and encrypted storage of uploaded payment receipts / dispute attachments.
 */
@Service
public class SensitiveFieldCryptoService {

    public static final Path SECURE_RECEIPTS_DIR = Paths.get("uploads", "fr-secure-receipts").toAbsolutePath().normalize();
    private static final int GCM_IV_LEN = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final Set<String> ALLOWED_EXT = Set.of("pdf", "jpg", "jpeg", "png");
    private static final long MAX_BYTES = 10L * 1024L * 1024L;

    private final SecretKey secretKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public SensitiveFieldCryptoService(
            @Value("${app.crypto.secret:${EW_CRYPTO_SECRET:${razorpay.key.secret:ew-default-dev-aes-key-2026}}}") String rawSecret
    ) {
        this.secretKey = deriveAes256Key(rawSecret);
    }

    private static SecretKey deriveAes256Key(String secret) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] keyBytes = md.digest((secret != null ? secret : "ew-fallback").getBytes(StandardCharsets.UTF_8));
            return new SecretKeySpec(keyBytes, "AES");
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to initialize AES-256 key.", ex);
        }
    }

    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isBlank()) return null;
        try {
            byte[] iv = new byte[GCM_IV_LEN];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plaintext.trim().getBytes(StandardCharsets.UTF_8));
            byte[] packed = ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
            return "ENCv1:" + Base64.getEncoder().encodeToString(packed);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Encryption failed.");
        }
    }

    public String decrypt(String cipherText) {
        if (cipherText == null || cipherText.isBlank()) return null;
        if (!cipherText.startsWith("ENCv1:")) {
            return cipherText;
        }
        try {
            byte[] packed = Base64.getDecoder().decode(cipherText.substring("ENCv1:".length()));
            ByteBuffer buf = ByteBuffer.wrap(packed);
            byte[] iv = new byte[GCM_IV_LEN];
            buf.get(iv);
            byte[] encrypted = new byte[buf.remaining()];
            buf.get(encrypted);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Decryption failed.");
        }
    }

    public byte[] encryptBytes(byte[] plainBytes) {
        try {
            byte[] iv = new byte[GCM_IV_LEN];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plainBytes);
            return ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array();
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Binary encryption failed.");
        }
    }

    public byte[] decryptBytes(byte[] packed) {
        try {
            ByteBuffer buf = ByteBuffer.wrap(packed);
            byte[] iv = new byte[GCM_IV_LEN];
            buf.get(iv);
            byte[] encrypted = new byte[buf.remaining()];
            buf.get(encrypted);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, secretKey, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return cipher.doFinal(encrypted);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Binary decryption failed.");
        }
    }

    public String storeEncryptedReceipt(MultipartFile file, String prefix) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt/attachment file is required.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt file size cannot exceed 10 MB.");
        }
        String orig = file.getOriginalFilename() == null ? "receipt.pdf" : Path.of(file.getOriginalFilename()).getFileName().toString();
        String ext = "";
        int dot = orig.lastIndexOf('.');
        if (dot >= 0 && dot < orig.length() - 1) {
            ext = orig.substring(dot + 1).toLowerCase(Locale.ROOT);
        }
        if (!ALLOWED_EXT.contains(ext)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt file must be PDF, JPG, or PNG.");
        }
        try {
            Files.createDirectories(SECURE_RECEIPTS_DIR);
            String safePrefix = (prefix == null || prefix.isBlank()) ? "rcpt" : prefix.replaceAll("[^a-zA-Z0-9_-]", "");
            String storedName = safePrefix + "_" + UUID.randomUUID() + "_" + ext + ".enc";
            Path target = SECURE_RECEIPTS_DIR.resolve(storedName).normalize();
            if (!target.startsWith(SECURE_RECEIPTS_DIR)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file path.");
            }
            byte[] cipherBytes = encryptBytes(file.getBytes());
            Files.write(target, cipherBytes);
            return storedName;
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to store encrypted receipt.");
        }
    }

    public DecryptedFile loadDecryptedReceipt(String storedName) {
        if (storedName == null || storedName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Receipt not found.");
        }
        String fileOnly = Path.of(storedName).getFileName().toString();
        Path p = SECURE_RECEIPTS_DIR.resolve(fileOnly).normalize();
        if (!p.startsWith(SECURE_RECEIPTS_DIR) || !Files.exists(p)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Receipt file not found.");
        }
        try {
            byte[] decrypted = decryptBytes(Files.readAllBytes(p));
            String lower = fileOnly.toLowerCase(Locale.ROOT);
            String contentType = "application/pdf";
            String ext = "pdf";
            if (lower.contains("_jpg.") || lower.contains("_jpeg.")) {
                contentType = "image/jpeg";
                ext = "jpg";
            } else if (lower.contains("_png.")) {
                contentType = "image/png";
                ext = "png";
            }
            Resource res = new ByteArrayResource(decrypted);
            return new DecryptedFile(res, contentType, "receipt." + ext);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read encrypted receipt.");
        }
    }

    public static String maskAccount(String accountNo) {
        if (accountNo == null || accountNo.isBlank()) return "";
        String trimmed = accountNo.trim();
        if (trimmed.length() <= 4) return "XXXX" + trimmed;
        return "X".repeat(Math.max(4, trimmed.length() - 4)) + trimmed.substring(trimmed.length() - 4);
    }

    public static String maskUpi(String upiId) {
        if (upiId == null || upiId.isBlank()) return "";
        String t = upiId.trim();
        int at = t.indexOf('@');
        if (at <= 2) return "***" + (at >= 0 ? t.substring(at) : "");
        return t.substring(0, 2) + "***" + t.substring(at);
    }

    public static String maskPan(String pan) {
        if (pan == null || pan.isBlank()) return "";
        String t = pan.trim().toUpperCase(Locale.ROOT);
        if (t.length() < 6) return "XXXXX";
        return t.substring(0, 2) + "XXXX" + t.substring(t.length() - 4);
    }

    public record DecryptedFile(Resource resource, String contentType, String downloadFileName) {}
}
