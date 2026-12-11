package com.talentplatform.brand.controller;

import com.talentplatform.brand.model.BrandProfessionalContract;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.repository.BrandProfessionalContractRepository;
import com.talentplatform.brand.service.WorkspaceAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@RestController
@RequestMapping("/api/v1/brand/{brandId}/contracts")
public class BrandUnifiedContractController {

    private final BrandProfessionalContractRepository contractRepository;
    private final WorkspaceAccessService accessService;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    public BrandUnifiedContractController(
            BrandProfessionalContractRepository contractRepository,
            WorkspaceAccessService accessService
    ) {
        this.contractRepository = contractRepository;
        this.accessService = accessService;
    }

    @PostMapping(value = "/upload-signed-pdf", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> uploadSignedPdf(
            @PathVariable("brandId") Long brandId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "contractType", defaultValue = "EVENT_SPONSORSHIP") String contractType,
            @RequestParam(value = "contractCode", required = false, defaultValue = "") String contractCode,
            @RequestParam("title") String title,
            @RequestParam("counterpartyName") String counterpartyName,
            @RequestParam(value = "counterpartyEmail", required = false, defaultValue = "") String counterpartyEmail,
            @RequestParam(value = "eventName", required = false, defaultValue = "") String eventName,
            @RequestParam(value = "eventCity", required = false, defaultValue = "") String eventCity,
            @RequestParam(value = "startDate", required = false, defaultValue = "") String startDate,
            @RequestParam(value = "endDate", required = false, defaultValue = "") String endDate,
            @RequestParam(value = "baseAmount", required = false, defaultValue = "0") BigDecimal baseAmount,
            @RequestParam(value = "gstAdded", required = false, defaultValue = "true") boolean gstAdded,
            HttpServletRequest request
    ) {
        BrandProfile brand = accessService.requireAccess(request, brandId).brand();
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

        BigDecimal base = baseAmount != null ? baseAmount : BigDecimal.ZERO;
        BigDecimal gst = gstAdded ? base.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal total = base.add(gst);

        BrandProfessionalContract c = new BrandProfessionalContract();
        c.setBrandId(brandId);
        c.setBrandName(firstNonBlank(brand.getBrandName(), "Brand Partner"));
        c.setContractCode(contractCode != null && !contractCode.isBlank() ? contractCode.trim() : generateContractCode());
        c.setContractType(contractType);
        c.setTemplateType("UPLOADED_SIGNED_PDF");
        c.setTitle(title.trim());
        c.setProfessionalName(counterpartyName.trim());
        c.setProfessionalEmail(counterpartyEmail.trim());
        c.setEventName(eventName.trim());
        c.setEventCity(eventCity.trim());
        c.setStartDate(parseDate(startDate));
        c.setEndDate(parseDate(endDate));
        c.setBaseAmount(base);
        c.setGstAdded(gstAdded);
        c.setGstAmount(gst);
        c.setPaymentAmount(total);
        c.setSignedPdfUrl("/uploads/signed-contracts/" + stored);
        c.setStatus("ACTIVE");
        c.setBrandCountersignedAt(LocalDateTime.now());
        c.setLegalTerms("Externally signed PDF agreement uploaded and logged by Brand.");
        c.setTerminationTerms("Governed by uploaded signed PDF agreement.");

        BrandProfessionalContract saved = contractRepository.save(c);
        return Map.of(
                "contractCode", saved.getContractCode(),
                "signedPdfUrl", saved.getSignedPdfUrl(),
                "status", saved.getStatus()
        );
    }

    @PostMapping("/event")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Map<String, Object> createEventContract(
            @PathVariable("brandId") Long brandId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        BrandProfile brand = accessService.requireAccess(request, brandId).brand();
        String subType = firstNonBlank(str(body.get("contractType")), "EVENT_SPONSORSHIP");
        String eventCompanyName = str(body.get("counterpartyName"));
        String eventCompanyEmail = str(body.get("counterpartyEmail"));
        String eventName = str(body.get("eventName"));
        if (eventCompanyName.isBlank() || eventName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event Company Name and Event Name are required.");
        }

        BigDecimal base = parseDecimal(body.get("baseAmount"));
        boolean gstAdded = Boolean.parseBoolean(String.valueOf(body.getOrDefault("gstAdded", true)));
        boolean tdsDeducted = Boolean.parseBoolean(String.valueOf(body.getOrDefault("tdsDeducted", false)));
        BigDecimal gst = gstAdded ? base.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal tds = tdsDeducted ? base.multiply(new BigDecimal("0.02")).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;
        BigDecimal total = base.add(gst).subtract(tds);

        BrandProfessionalContract c = new BrandProfessionalContract();
        c.setBrandId(brandId);
        c.setBrandName(firstNonBlank(brand.getBrandName(), "Brand Partner"));
        c.setContractCode(generateContractCode());
        c.setContractType(subType);
        c.setTemplateType(subType);
        c.setTitle(firstNonBlank(str(body.get("title")), eventName + " — " + subType.replace('_', ' ')));
        c.setProfessionalName(eventCompanyName);
        c.setProfessionalEmail(eventCompanyEmail);
        c.setCounterpartyGstin(trimToNull(str(body.get("counterpartyGstin"))));
        c.setEventName(eventName);
        c.setEventVenue(trimToNull(str(body.get("eventVenue"))));
        c.setEventCity(trimToNull(str(body.get("eventCity"))));
        c.setEventDates(trimToNull(str(body.get("eventDates"))));
        c.setStartDate(parseDate(str(body.get("startDate"))));
        c.setEndDate(parseDate(str(body.get("endDate"))));
        c.setSponsorshipTier(trimToNull(str(body.get("sponsorshipTier"))));
        c.setScopeOfWork(firstNonBlank(str(body.get("scopeOfWork")), "Event Production / Sponsorship Execution"));
        c.setDeliverables(firstNonBlank(str(body.get("deliverables")), "Stage branding, LED video loop, execution proof photos"));
        c.setBaseAmount(base);
        c.setGstAdded(gstAdded);
        c.setGstAmount(gst);
        c.setTdsDeducted(tdsDeducted);
        c.setTdsAmount(tds);
        c.setPaymentAmount(total);
        c.setPayoutSplit(firstNonBlank(str(body.get("payoutSplit")), "50/50"));
        c.setPayoutWindowDays(parseInt(body.get("payoutWindowDays"), 7));
        c.setLateInterestPct(firstNonBlank(str(body.get("lateInterestPct")), "1.5%/month"));
        c.setBreachCureHours(parseInt(body.get("breachCureHours"), 48));
        c.setRefundTiersJson(str(body.get("refundTiersJson")));
        c.setLegalTerms(str(body.get("legalTerms")));
        c.setTerminationTerms(str(body.get("terminationTerms")));
        c.setStatus("ACTIVE");

        BrandProfessionalContract saved = contractRepository.save(c);
        return Map.of(
                "contractCode", saved.getContractCode(),
                "totalAmount", saved.getPaymentAmount(),
                "status", saved.getStatus()
        );
    }

    @PostMapping("/{contractId}/approve-proof")
    @Transactional
    public Map<String, Object> approveExecutionProof(
            @PathVariable("brandId") Long brandId,
            @PathVariable("contractId") Long contractId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId);
        BrandProfessionalContract c = contractRepository.findById(contractId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found."));
        if (!Objects.equals(c.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        if (body != null && body.get("executionProofUrl") != null) {
            c.setExecutionProofUrl(str(body.get("executionProofUrl")));
        }
        c.setExecutionProofApproved(true);
        c.setStatus("COMPLETED");
        contractRepository.save(c);
        return Map.of("approved", true, "status", c.getStatus());
    }

    @PostMapping("/{contractId}/calculate-refund")
    @Transactional
    public Map<String, Object> calculateOrExecuteRefund(
            @PathVariable("brandId") Long brandId,
            @PathVariable("contractId") Long contractId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        accessService.requireAccess(request, brandId);
        BrandProfessionalContract c = contractRepository.findById(contractId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found."));
        if (!Objects.equals(c.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        String cancelledBy = body != null ? firstNonBlank(str(body.get("cancelledBy")), "BRAND") : "BRAND";
        boolean confirm = body != null && Boolean.parseBoolean(String.valueOf(body.getOrDefault("confirm", false)));
        LocalDate evDate = c.getStartDate() != null ? c.getStartDate() : LocalDate.now();
        long daysLeft = ChronoUnit.DAYS.between(LocalDate.now(), evDate);

        int refundPct;
        String ruleApplied;
        if ("EVENT_COMPANY".equalsIgnoreCase(cancelledBy)) {
            refundPct = 100;
            ruleApplied = "100% refund (cancelled/postponed by Event Company)";
        } else if (daysLeft > 30) {
            refundPct = 100;
            ruleApplied = ">30 days before event: 100% advance refund";
        } else if (daysLeft >= 15) {
            refundPct = 50;
            ruleApplied = "15–30 days before event: 50% advance refund";
        } else {
            refundPct = 0;
            ruleApplied = "<15 days before event: 0% refund";
        }

        BigDecimal total = c.getPaymentAmount() != null ? c.getPaymentAmount() : BigDecimal.ZERO;
        BigDecimal advancePaid = total.multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal refundAmount = advancePaid.multiply(new BigDecimal(refundPct)).divide(new BigDecimal(100), 2, RoundingMode.HALF_UP);

        if (confirm) {
            c.setStatus("CANCELLED");
            contractRepository.save(c);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("contractCode", c.getContractCode());
        out.put("daysLeft", daysLeft);
        out.put("refundPercent", refundPct);
        out.put("ruleApplied", ruleApplied);
        out.put("advancePaidEstimate", advancePaid);
        out.put("refundAmount", refundAmount);
        out.put("cancelled", confirm);
        return out;
    }

    private static String generateContractCode() {
        return "EW-CON-" + (1000 + new Random().nextInt(9000));
    }

    private static String str(Object v) { return v == null ? "" : String.valueOf(v).trim(); }
    private static String trimToNull(String v) { return v == null || v.isBlank() ? null : v.trim(); }
    private static String firstNonBlank(String... vals) {
        for (String v : vals) if (v != null && !v.isBlank()) return v.trim();
        return "";
    }
    private static LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        try { return LocalDate.parse(s.trim()); } catch (Exception e) { return null; }
    }
    private static BigDecimal parseDecimal(Object v) {
        if (v == null) return BigDecimal.ZERO;
        try {
            String s = String.valueOf(v).replace(",", "").trim();
            return s.isEmpty() ? BigDecimal.ZERO : new BigDecimal(s);
        } catch (Exception e) { return BigDecimal.ZERO; }
    }
    private static int parseInt(Object v, int def) {
        if (v == null) return def;
        try { return Integer.parseInt(String.valueOf(v).trim()); } catch (Exception e) { return def; }
    }
}
