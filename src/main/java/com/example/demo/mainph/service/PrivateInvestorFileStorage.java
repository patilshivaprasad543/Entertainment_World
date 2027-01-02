package com.example.demo.mainph.service;

import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.*;
import java.util.Set;
import java.util.UUID;

/**
 * Stores sensitive investor bank proofs and documents OUTSIDE public static directories.
 * Files can only be downloaded via authenticated, role-checked controller endpoints.
 */
@Component
public class PrivateInvestorFileStorage {

    public static final Path PRIVATE_ROOT = Paths.get("private-uploads", "investor-module").toAbsolutePath().normalize();
    private static final Set<String> ALLOWED_EXT = Set.of("pdf", "jpg", "jpeg", "png", "webp");
    private static final Set<String> ALLOWED_CHAT_EXT = Set.of(
            "pdf", "jpg", "jpeg", "png", "webp", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "zip"
    );
    private static final long MAX_BYTES = 10L * 1024L * 1024L;
    private static final long MAX_CHAT_BYTES = 15L * 1024L * 1024L;

    public String storeChatAttachment(MultipartFile file, Long dealId) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File is empty.");
        }
        if (file.getSize() > MAX_CHAT_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chat file exceeds 15 MB limit.");
        }
        String orig = file.getOriginalFilename() == null ? "attachment.pdf" : file.getOriginalFilename();
        String ext = extractExt(orig);
        if (!ALLOWED_CHAT_EXT.contains(ext)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unsupported file type. Allowed: PDF, images, DOC/DOCX, XLS/XLSX, PPT/PPTX, TXT, CSV, ZIP.");
        }
        try {
            Path dir = PRIVATE_ROOT.resolve("chat-deal-" + dealId).normalize();
            if (!dir.startsWith(PRIVATE_ROOT)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid storage path.");
            }
            Files.createDirectories(dir);
            String storedName = UUID.randomUUID() + "." + ext;
            Path target = dir.resolve(storedName).normalize();
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return PRIVATE_ROOT.relativize(target).toString().replace('\\', '/');
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store chat attachment.");
        }
    }

    public String store(MultipartFile file, Long dealId) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Proof file is required.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File exceeds 10 MB limit.");
        }
        String orig = file.getOriginalFilename() == null ? "proof.pdf" : file.getOriginalFilename();
        String ext = extractExt(orig);
        if (!ALLOWED_EXT.contains(ext)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PDF, JPG, JPEG, PNG, and WEBP files are allowed.");
        }
        try {
            Path dir = PRIVATE_ROOT.resolve("deal-" + dealId).normalize();
            if (!dir.startsWith(PRIVATE_ROOT)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid storage path.");
            }
            Files.createDirectories(dir);
            String storedName = UUID.randomUUID() + "." + ext;
            Path target = dir.resolve(storedName).normalize();
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            return PRIVATE_ROOT.relativize(target).toString().replace('\\', '/');
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store proof file securely.");
        }
    }

    public Resource load(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found.");
        }
        try {
            Path path = PRIVATE_ROOT.resolve(storageKey).normalize();
            if (!path.startsWith(PRIVATE_ROOT) || !Files.exists(path)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found.");
            }
            return new UrlResource(path.toUri());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read private file.");
        }
    }

    private String extractExt(String name) {
        int idx = name.lastIndexOf('.');
        if (idx < 0 || idx == name.length() - 1) return "";
        return name.substring(idx + 1).toLowerCase();
    }
}
