package com.example.demo.config;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.MainProductionHouseService;
import in.sp.main.entity.SuperAdmin;
import in.sp.main.repository.SuperAdminRepository;
import in.sp.main.service.PasswordService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Provisions an initial Super Admin account in both UserAccount and SuperAdmin tables
 * only when explicit bootstrap credentials are provided via configuration/env vars.
 */
@Component
public class AdminBootstrapInitializer implements CommandLineRunner {

    private final UserAccountRepository userAccountRepository;
    private final SuperAdminRepository superAdminRepository;
    private final PasswordService passwordService;
    private final MainProductionHouseService mainProductionHouseService;
    private final String adminName;
    private final String adminEmail;
    private final String adminPassword;

    public AdminBootstrapInitializer(
            UserAccountRepository userAccountRepository,
            SuperAdminRepository superAdminRepository,
            PasswordService passwordService,
            MainProductionHouseService mainProductionHouseService,
            @Value("${app.bootstrap.admin.name:Platform Super Admin}") String adminName,
            @Value("${app.bootstrap.admin.email:}") String adminEmail,
            @Value("${app.bootstrap.admin.password:}") String adminPassword
    ) {
        this.userAccountRepository = userAccountRepository;
        this.superAdminRepository = superAdminRepository;
        this.passwordService = passwordService;
        this.mainProductionHouseService = mainProductionHouseService;
        this.adminName = adminName;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    public void run(String... args) {
        String email = adminEmail == null ? "" : adminEmail.trim().toLowerCase(Locale.ROOT);
        if (email.isBlank() || adminPassword == null || adminPassword.isBlank()) {
            return;
        }
        String displayName = (adminName == null || adminName.isBlank()) ? "Platform Super Admin" : adminName.trim();

        UserAccount adminAccount = userAccountRepository.findByEmailAndRole(email, UserRole.ADMIN).orElseGet(() -> {
            UserAccount account = new UserAccount(displayName, email, adminPassword, UserRole.ADMIN);
            account.setVerificationStatus(VerificationStatus.APPROVED);
            return userAccountRepository.save(account);
        });

        try {
            mainProductionHouseService.ensureMainProductionHouse(adminAccount);
        } catch (Exception ignored) {
            // Will be provisioned lazily when Admin opens Main Production House
        }

        superAdminRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            SuperAdmin admin = new SuperAdmin();
            admin.setAdminCode("EW-ADMIN-01");
            admin.setFullName(displayName);
            admin.setEmail(email);
            admin.setPasswordHash(passwordService.hash(adminPassword));
            admin.setRoleTitle("Super Admin");
            admin.setActive(true);
            return superAdminRepository.save(admin);
        });
    }
}
