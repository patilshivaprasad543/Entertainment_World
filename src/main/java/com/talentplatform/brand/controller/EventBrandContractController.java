package com.talentplatform.brand.controller;

import com.example.demo.model.OrganizerProfile;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.OrganizerProfileRepository;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.model.BrandProfessionalContract;
import com.talentplatform.brand.repository.BrandProfessionalContractRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/organizer/brand-contracts")
public class EventBrandContractController {

    private final BrandProfessionalContractRepository contractRepository;
    private final OrganizerProfileRepository organizerProfileRepository;
    private final SessionAuthService sessionAuthService;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    public EventBrandContractController(
            BrandProfessionalContractRepository contractRepository,
            OrganizerProfileRepository organizerProfileRepository,
            SessionAuthService sessionAuthService
    ) {
        this.contractRepository = contractRepository;
        this.organizerProfileRepository = organizerProfileRepository;
        this.sessionAuthService = sessionAuthService;
    }

    @GetMapping
    public List<Map<String, Object>> listContractsForOrganizer(HttpServletRequest request) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        Set<String> emails = resolveOrganizerEmails(org);
        return contractRepository.findAll().stream()
                .filter(c -> c.getProfessionalEmail() != null && emails.contains(c.getProfessionalEmail().trim().toLowerCase(Locale.ROOT)))
                .sorted(Comparator.comparing(BrandProfessionalContract::getId).reversed())
                .map(c -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", c.getId());
                    m.put("contractCode", c.getContractCode());
                    m.put("partyType", c.getPartyType() != null ? c.getPartyType() : c.getContractType());
                    m.put("brandName", c.getBrandName());
                    m.put("title", c.getTitle());
                    m.put("eventName", c.getEventName() != null ? c.getEventName() : "");
                    m.put("scopeOrTier", c.getScopeOrTier() != null ? c.getScopeOrTier() : "");
                    m.put("paymentAmount", c.getPaymentAmount());
                    m.put("startDate", c.getStartDate() != null ? c.getStartDate().toString() : "");
                    m.put("endDate", c.getEndDate() != null ? c.getEndDate().toString() : "");
                    m.put("status", c.getStatus());
                    m.put("signedPdfUrl", c.getSignedPdfUrl() != null ? c.getSignedPdfUrl() : "");
                    return m;
                })
                .toList();
    }

    @PostMapping(value = "/{contractId}/upload-signed-pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public Map<String, Object> uploadSignedPdfByOrganizer(
            @PathVariable("contractId") Long contractId,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request
    ) {
        UserAccount org = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        Set<String> emails = resolveOrganizerEmails(org);
        BrandProfessionalContract c = contractRepository.findById(contractId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found."));
        if (c.getProfessionalEmail() == null || !emails.contains(c.getProfessionalEmail().trim().toLowerCase(Locale.ROOT))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a signed PDF file.");
        }
        String orig = file.getOriginalFilename() != null ? file.getOriginalFilename() : "signed-contract.pdf";
        String stored = UUID.randomUUID().toString().substring(0, 8) + "_" + orig.replaceAll("[^A-Za-z0-9._-]", "_");
        try {
            Path dir = Paths.get(uploadDir, "signed-contracts").toAbsolutePath().normalize();
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(stored), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save signed PDF.");
        }
        c.setSignedPdfUrl("/uploads/signed-contracts/" + stored);
        c.setProfessionalSignedAt(LocalDateTime.now());
        c.setStatus("ACTIVE");
        contractRepository.save(c);
        return Map.of("uploaded", true, "signedPdfUrl", c.getSignedPdfUrl(), "status", c.getStatus());
    }

    private Set<String> resolveOrganizerEmails(UserAccount org) {
        Set<String> emails = new HashSet<>();
        if (org.getEmail() != null && !org.getEmail().isBlank()) emails.add(org.getEmail().trim().toLowerCase(Locale.ROOT));
        organizerProfileRepository.findByUserAccount(org)
                .map(OrganizerProfile::getEmail)
                .filter(e -> !e.isBlank())
                .ifPresent(e -> emails.add(e.trim().toLowerCase(Locale.ROOT)));
        return emails;
    }
}
