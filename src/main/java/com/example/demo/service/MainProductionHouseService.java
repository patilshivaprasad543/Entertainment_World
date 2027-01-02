package com.example.demo.service;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.ProductionHouseRepository;
import com.example.demo.repository.UserAccountRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Manages the single platform-owned Main Production House (owned by ADMIN).
 * Enforces both application-level and database-level uniqueness via mainPhSingletonKey = 1.
 */
@Service
public class MainProductionHouseService {

    public static final String DEFAULT_MAIN_PH_NAME = "Entertainment World Main Production House";

    private final ProductionHouseRepository phRepo;
    private final UserAccountRepository userRepo;

    public MainProductionHouseService(ProductionHouseRepository phRepo, UserAccountRepository userRepo) {
        this.phRepo = phRepo;
        this.userRepo = userRepo;
    }

    public Optional<ProductionHouse> findMainProductionHouse() {
        return phRepo.findFirstByMainProductionHouseTrue();
    }

    public Long getMainProductionHouseIdOrNull() {
        return findMainProductionHouse().map(ProductionHouse::getId).orElse(null);
    }

    public boolean isMainProductionHouse(ProductionHouse ph) {
        return ph != null && ph.isMainProductionHouse();
    }

    public boolean isMainProductionHouseId(Long phId) {
        if (phId == null) return false;
        return findMainProductionHouse().map(m -> phId.equals(m.getId())).orElse(false);
    }

    /**
     * Auto-provisions the Admin-owned Main Production House profile on startup so it
     * is always ready in MySQL before Admin clicks Main Production House.
     */
    @EventListener(ApplicationReadyEvent.class)
    public void provisionOnStartup() {
        try {
            if (!phRepo.existsByMainProductionHouseTrue()) {
                ensureMainProductionHouse(null);
            }
        } catch (Exception ignored) {
            // Safe if no ADMIN account exists yet in a fresh DB
        }
    }

    /**
     * Returns the existing Main Production House, or auto-creates one owned by the given ADMIN user
     * (without touching or modifying any other ProductionHouse records).
     * Uses REQUIRES_NEW so it succeeds even when triggered from a read-only transaction.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public ProductionHouse ensureMainProductionHouse(UserAccount adminUser) {
        Optional<ProductionHouse> existing = phRepo.findFirstByMainProductionHouseTrue();
        if (existing.isPresent()) {
            return existing.get();
        }
        UserAccount owner = adminUser;
        if (owner == null || owner.getRole() != UserRole.ADMIN) {
            owner = userRepo.findAll().stream()
                    .filter(u -> u.getRole() == UserRole.ADMIN)
                    .findFirst()
                    .orElse(null);
        }
        if (owner == null) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No ADMIN account exists to own the Main Production House.");
        }
        if (owner.getVerificationStatus() != VerificationStatus.APPROVED) {
            owner.setVerificationStatus(VerificationStatus.APPROVED);
            owner = userRepo.save(owner);
        }

        // Handle rare case where this admin already has a PH record
        Optional<ProductionHouse> adminOwned = phRepo.findByUserAccountId(owner.getId());
        if (adminOwned.isPresent()) {
            ProductionHouse ph = adminOwned.get();
            ph.setMainProductionHouse(true);
            ph.setVerificationStatus("APPROVED");
            ph.setVerifiedBadge(true);
            ph.setSuspended(false);
            ph.setUpdatedAt(LocalDateTime.now());
            return phRepo.save(ph);
        }

        ProductionHouse ph = new ProductionHouse();
        ph.setUserAccount(owner);
        ph.setCompanyName(DEFAULT_MAIN_PH_NAME);
        ph.setCompanyType("Private Limited");
        ph.setYearEstablished(LocalDateTime.now().getYear());
        ph.setRegisteredOfficeAddress("Entertainment World HQ");
        ph.setCity("Hyderabad");
        ph.setState("Telangana");
        ph.setOfficialEmail(owner.getEmail());
        ph.setPhoneNumber(owner.getPhone() != null && !owner.getPhone().isBlank() ? owner.getPhone() : "+91 00000 00000");
        ph.setContactPersonName(owner.getFullName() != null && !owner.getFullName().isBlank() ? owner.getFullName() : "Platform Admin");
        ph.setContactPersonDesignation("Owner / Managing Producer");
        ph.setContactPersonMobile(ph.getPhoneNumber());
        ph.setContactPersonEmail(owner.getEmail());
        ph.setDescription("Official Main Production House owned and operated by Entertainment World Admin.");
        ph.setTermsAccepted(true);
        ph.setNoActorFeeDeclared(true);
        ph.setVerificationStatus("APPROVED");
        ph.setVerifiedBadge(true);
        ph.setSuspended(false);
        ph.setMainProductionHouse(true);
        ph.setSubmittedAt(LocalDateTime.now());
        ph.setUpdatedAt(LocalDateTime.now());
        return phRepo.save(ph);
    }

    public ProductionHouse requireMainProductionHouse() {
        return findMainProductionHouse().orElseGet(() -> ensureMainProductionHouse(null));
    }

    public void assertMainProductionHouse(ProductionHouse ph) {
        if (!isMainProductionHouse(ph)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only the Main Production House (owned by Admin) is authorized for investor operations.");
        }
    }

    public void assertSameOrMainAdmin(UserAccount actor, ProductionHouse target) {
        if (actor == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required.");
        }
        if (actor.getRole() == UserRole.ADMIN) {
            return;
        }
        if (target == null || target.getUserAccount() == null || !actor.getId().equals(target.getUserAccount().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You are not authorized to access this Production House's private data.");
        }
    }
}
