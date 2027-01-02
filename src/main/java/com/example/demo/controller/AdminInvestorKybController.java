package com.example.demo.controller;

import com.example.demo.model.InvestorProfile;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.InvestorProfileRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/admin/investor-kyb")
public class AdminInvestorKybController {

    private final SessionAuthService sessionAuthService;
    private final InvestorProfileRepository investorProfileRepo;
    private final UserAccountRepository userRepo;

    public AdminInvestorKybController(
            SessionAuthService sessionAuthService,
            InvestorProfileRepository investorProfileRepo,
            UserAccountRepository userRepo
    ) {
        this.sessionAuthService = sessionAuthService;
        this.investorProfileRepo = investorProfileRepo;
        this.userRepo = userRepo;
    }

    @GetMapping
    public List<Map<String, Object>> listAll(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.ADMIN);
        return investorProfileRepo.findAllByOrderByIdDesc().stream().map(this::toMap).toList();
    }

    @PostMapping("/{id}/decision")
    @Transactional
    public Map<String, Object> decide(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        InvestorProfile ip = investorProfileRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Investor profile not found."));
        String action = body != null && body.get("action") != null ? body.get("action").trim().toUpperCase(Locale.ROOT) : "";
        String remarks = body != null ? body.getOrDefault("remarks", "") : "";
        UserAccount ua = ip.getUserAccount();

        if ("APPROVE".equals(action) || "APPROVED".equals(action)) {
            ip.setKycStatus("APPROVED");
            ip.setVerified(true);
            if (ua != null) {
                ua.setVerificationStatus(VerificationStatus.APPROVED);
                ua.setVerifiedAt(LocalDateTime.now());
                ua.setVerifiedBy(admin.getEmail());
                ua.setRejectionReason(null);
                userRepo.save(ua);
            }
        } else if ("REJECT".equals(action) || "REJECTED".equals(action)) {
            ip.setKycStatus("REJECTED");
            ip.setVerified(false);
            if (ua != null) {
                ua.setVerificationStatus(VerificationStatus.REJECTED);
                ua.setRejectionReason(remarks);
                userRepo.save(ua);
            }
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "action must be APPROVE or REJECT");
        }
        ip.setKycRemarks(remarks);
        ip.setKycReviewedBy(admin.getEmail());
        ip.setKycReviewedByAdminAt(LocalDateTime.now());
        ip.setUpdatedAt(LocalDateTime.now());
        return toMap(investorProfileRepo.save(ip));
    }

    private Map<String, Object> toMap(InvestorProfile ip) {
        UserAccount ua = ip.getUserAccount();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", ip.getId());
        m.put("userAccountId", ua != null ? ua.getId() : null);
        m.put("investorName", ip.getInvestorName());
        m.put("email", ua != null ? ua.getEmail() : null);
        m.put("phone", ua != null ? ua.getPhone() : null);
        m.put("firmName", ip.getFirmName());
        m.put("companyName", ip.getCompanyName());
        m.put("companyRegNumber", ip.getCompanyRegNumber());
        m.put("companyPan", ip.getCompanyPan());
        m.put("companyGstNumber", ip.getCompanyGstNumber());
        m.put("city", ip.getCity());
        m.put("kycStatus", ip.getKycStatus());
        m.put("verified", ip.isVerified());
        m.put("kycRemarks", ip.getKycRemarks());
        m.put("accountVerificationStatus", ua != null && ua.getVerificationStatus() != null ? ua.getVerificationStatus().name() : null);
        return m;
    }
}
