package com.example.demo.service;

import com.example.demo.model.InvestorProfile;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.InvestorProfileRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingTeamMember;
import in.sp.main.entity.SuperAdmin;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingTeamMemberRepository;
import in.sp.main.repository.SuperAdminRepository;
import in.sp.main.service.DataSeedService;
import in.sp.main.service.PasswordService;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Bridges UserAccount authentication/profiles across the core demo portal,
 * Casting Productions / Super Admin (in.sp.main), and Brand Promotions modules.
 */
@Service
public class PortalBridgeService {

    private final UserAccountRepository userAccountRepository;
    private final ArtistProfileRepository artistRepo;
    private final CastingCompanyRepository companyRepo;
    private final SuperAdminRepository adminRepo;
    private final DataSeedService seedService;
    private final PasswordService passwordService;
    private final SessionAuthHelper authHelper;
    private final SessionAuthService sessionAuthService;
    private final BrandProfileRepository brandRepo;
    private final TalentProfileRepository talentRepo;
    private final InvestorProfileRepository investorProfileRepo;
    private final VendorNotificationRepository notificationRepository;
    private final CastingTeamMemberRepository castingTeamMemberRepo;

    public PortalBridgeService(
            UserAccountRepository userAccountRepository,
            ArtistProfileRepository artistRepo,
            CastingCompanyRepository companyRepo,
            SuperAdminRepository adminRepo,
            DataSeedService seedService,
            PasswordService passwordService,
            SessionAuthHelper authHelper,
            SessionAuthService sessionAuthService,
            BrandProfileRepository brandRepo,
            TalentProfileRepository talentRepo,
            InvestorProfileRepository investorProfileRepo,
            VendorNotificationRepository notificationRepository,
            CastingTeamMemberRepository castingTeamMemberRepo
    ) {
        this.userAccountRepository = userAccountRepository;
        this.artistRepo = artistRepo;
        this.companyRepo = companyRepo;
        this.adminRepo = adminRepo;
        this.seedService = seedService;
        this.passwordService = passwordService;
        this.authHelper = authHelper;
        this.sessionAuthService = sessionAuthService;
        this.brandRepo = brandRepo;
        this.talentRepo = talentRepo;
        this.investorProfileRepo = investorProfileRepo;
        this.notificationRepository = notificationRepository;
        this.castingTeamMemberRepo = castingTeamMemberRepo;
    }

    @Transactional
    public String establishUnifiedSession(HttpServletRequest request, UserAccount user, String rawPassword) {
        sessionAuthService.establishSession(request, user);
        HttpSession session = request.getSession(true);

        return switch (user.getRole()) {
            case ADMIN -> {
                SuperAdmin admin = ensureSuperAdminForUser(user, rawPassword);
                authHelper.establishAdminSession(session, admin);
                yield UserRole.ADMIN.getDashboardUrl();
            }
            case CASTING -> {
                CastingCompany company = ensureCastingCompanyForUser(user, rawPassword);
                authHelper.clearTeamMemberSession(session);
                authHelper.establishCompanySession(session, company);
                yield authHelper.computeRedirectTarget(company);
            }
            case BRAND -> {
                ensureBrandProfileForUser(user);
                yield UserRole.BRAND.getDashboardUrl();
            }
            case ACTOR, INFLUENCER -> {
                syncProfessionalProfiles(user);
                yield user.getRole().getDashboardUrl();
            }
            case INVESTOR -> {
                ensureInvestorProfileForUser(user);
                yield UserRole.INVESTOR.getDashboardUrl();
            }
            case PRODUCTION_HOUSE -> UserRole.PRODUCTION_HOUSE.getDashboardUrl();
            case VENDOR, EVENT_MANAGEMENT, USER -> user.getRole().getDashboardUrl();
        };
    }

    @Transactional
    public void establishUnifiedSessionFromAdmin(HttpServletRequest request, SuperAdmin admin, String rawPassword) {
        HttpSession session = request.getSession(true);
        authHelper.establishAdminSession(session, admin);
        String email = normalizeEmail(admin.getEmail());
        if (email.isBlank()) return;

        UserAccount adminUser = userAccountRepository.findByEmailAndRole(email, UserRole.ADMIN)
                .orElseGet(() -> {
                    String pwd = (rawPassword != null && !rawPassword.isBlank()) ? rawPassword : UUID.randomUUID().toString();
                    UserAccount acc = new UserAccount(admin.getFullName(), email, pwd, UserRole.ADMIN);
                    acc.setVerificationStatus(VerificationStatus.APPROVED);
                    return userAccountRepository.save(acc);
                });
        if (!adminUser.isSuspended()) {
            sessionAuthService.establishSession(request, adminUser);
        }
    }

    @Transactional
    public void establishUnifiedSessionFromCompany(HttpServletRequest request, CastingCompany company, String rawPassword) {
        HttpSession session = request.getSession(true);
        authHelper.establishCompanySession(session, company);
        UserAccount castingUser = syncUserAccountFromCastingCompany(company, rawPassword);
        if (!castingUser.isSuspended()) {
            sessionAuthService.establishSession(request, castingUser);
        }
    }

    public record TeamMemberLoginResult(
            CastingTeamMember member,
            CastingCompany company,
            HttpStatus errorStatus,
            String errorMessage
    ) {
        public boolean authenticated() {
            return member != null && company != null && errorStatus == null;
        }
    }

    public TeamMemberLoginResult authenticateCastingTeamMember(String identifier, String rawPassword) {
        String key = identifier == null ? "" : identifier.trim().toLowerCase(Locale.ROOT);
        if (key.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            return null;
        }
        java.util.List<CastingTeamMember> candidates = new java.util.ArrayList<>(castingTeamMemberRepo.findAllByLoginIdIgnoreCase(key));
        for (CastingTeamMember byEmail : castingTeamMemberRepo.findAllByEmailIgnoreCase(key)) {
            if (candidates.stream().noneMatch(c -> Objects.equals(c.getId(), byEmail.getId()))) {
                candidates.add(byEmail);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        CastingTeamMember matched = candidates.stream()
                .filter(tm -> tm.getPasswordHash() != null && passwordService.matches(rawPassword, tm.getPasswordHash()))
                .findFirst()
                .orElse(null);
        if (matched == null) {
            boolean anyWithoutPassword = candidates.stream()
                    .anyMatch(tm -> tm.getPasswordHash() == null || tm.getPasswordHash().isBlank());
            if (anyWithoutPassword) {
                return new TeamMemberLoginResult(null, null, HttpStatus.UNAUTHORIZED,
                        "No login password is set for this team member yet. Ask your Casting Manager to set a password under Casting Team Management.");
            }
            return null;
        }
        if (!matched.isActive()) {
            return new TeamMemberLoginResult(null, null, HttpStatus.FORBIDDEN,
                    "Your casting team member access has been disabled by your Casting Company.");
        }
        CastingCompany company = companyRepo.findById(matched.getCompanyId()).orElse(null);
        if (company == null) {
            return new TeamMemberLoginResult(null, null, HttpStatus.FORBIDDEN,
                    "Parent Casting Company account not found.");
        }
        if ("Suspended".equalsIgnoreCase(company.getAccountSuspension())) {
            return new TeamMemberLoginResult(null, null, HttpStatus.FORBIDDEN,
                    "Your parent Casting Company account is suspended.");
        }
        if (!"Approved".equalsIgnoreCase(company.getAccountStatus())) {
            return new TeamMemberLoginResult(null, null, HttpStatus.FORBIDDEN,
                    "Your parent Casting Company is not approved yet.");
        }
        return new TeamMemberLoginResult(matched, company, null, null);
    }

    @Transactional
    public void establishUnifiedSessionFromTeamMember(HttpServletRequest request, CastingCompany company, CastingTeamMember member) {
        establishUnifiedSessionFromCompany(request, company, null);
        HttpSession session = request.getSession(true);
        authHelper.establishTeamMemberSession(session, company, member);
    }

    public String computeCastingCompanyRedirect(CastingCompany company) {
        return authHelper.computeRedirectTarget(company);
    }

    @Transactional
    public UserAccount syncUserAccountFromCastingCompany(CastingCompany company, String rawPassword) {
        String email = truncate(normalizeEmail(company.getCompanyEmail()), 255);
        UserAccount user = userAccountRepository.findByEmailAndRole(email, UserRole.CASTING)
                .orElseGet(() -> {
                    String pwd = (rawPassword != null && !rawPassword.isBlank()) ? rawPassword : UUID.randomUUID().toString();
                    return new UserAccount(truncate(nonBlank(company.getRepresentativeName(), "Casting Studio"), 255), email, pwd, UserRole.CASTING);
                });
        user.setFullName(truncate(nonBlank(company.getRepresentativeName(), user.getFullName()), 255));
        user.setOrganizationName(truncate(company.getCompanyName(), 150));
        user.setPhone(truncate(company.getContactNumber(), 30));
        user.setCity(truncate(company.getCity(), 80));
        user.setPortfolioOrBio(truncate(company.getCompanyDescription(), 500));
        if (user.getDocumentType() == null) user.setDocumentType("Company KYC");
        if (user.getDocumentNumber() == null) {
            user.setDocumentNumber(truncate(nonBlank(company.getGstNumber(), nonBlank(company.getPanNumber(), "KYC-" + company.getId())), 100));
        }
        if ("Approved".equalsIgnoreCase(company.getAccountStatus())) {
            user.setVerificationStatus(VerificationStatus.APPROVED);
        } else if ("Rejected".equalsIgnoreCase(company.getAccountStatus())) {
            user.setVerificationStatus(VerificationStatus.REJECTED);
        } else {
            user.setVerificationStatus(VerificationStatus.PENDING);
        }
        user.setSuspended("Suspended".equalsIgnoreCase(company.getAccountSuspension()));
        return userAccountRepository.save(user);
    }

    private static String truncate(String val, int maxLen) {
        if (val == null) return null;
        String trimmed = val.trim();
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen);
    }

    @Transactional
    public void syncCastingCompanyApproval(UserAccount castingUser, VerificationStatus status, String verifiedBy) {
        if (castingUser == null || castingUser.getEmail() == null) return;
        companyRepo.findByCompanyEmailIgnoreCase(castingUser.getEmail()).ifPresent(company -> {
            boolean approved = status == VerificationStatus.APPROVED;
            company.setAccountStatus(approved ? "Approved" : (status == VerificationStatus.REJECTED ? "Rejected" : "Pending"));
            company.setDocumentVerification(approved ? "Verified" : (status == VerificationStatus.REJECTED ? "Rejected" : "Pending"));
            company.setEmailVerification(approved ? "Verified" : "Not verified");
            if (company.getAccountSuspension() == null || company.getAccountSuspension().isBlank()) {
                company.setAccountSuspension("Active");
            }
            company.setVerifiedBadge(approved && !"Suspended".equalsIgnoreCase(company.getAccountSuspension()));
            company.setVerificationDate(LocalDate.now());
            company.setVerifiedBy(nonBlank(verifiedBy, "Platform Admin"));
            companyRepo.save(company);
        });
    }

    @Transactional
    public void syncCastingCompanySuspension(UserAccount castingUser, boolean suspended) {
        if (castingUser == null || castingUser.getEmail() == null) return;
        companyRepo.findByCompanyEmailIgnoreCase(castingUser.getEmail()).ifPresent(company -> {
            company.setAccountSuspension(suspended ? "Suspended" : "Active");
            company.setVerifiedBadge("Approved".equalsIgnoreCase(company.getAccountStatus()) && !suspended);
            companyRepo.save(company);
        });
    }

    @Transactional
    public BrandProfile ensureBrandProfileForUser(UserAccount brandUser) {
        String email = normalizeEmail(brandUser.getEmail());
        return brandRepo.findByAccountEmailIgnoreCase(email).orElseGet(() -> {
            BrandProfile profile = new BrandProfile();
            profile.setAccountEmail(email);
            profile.setBrandName(nonBlank(brandUser.getOrganizationName(), brandUser.getFullName()));
            profile.setContactPerson(brandUser.getFullName());
            profile.setIndustryCategory("Entertainment & Media");
            profile.setAboutCompany(brandUser.getPortfolioOrBio());
            profile.setPlanType(PlanType.FREE);
            return brandRepo.save(profile);
        });
    }

    @Transactional
    public void syncProfessionalProfiles(UserAccount user) {
        if (user == null || user.getEmail() == null || (user.getRole() != UserRole.ACTOR && user.getRole() != UserRole.INFLUENCER)) {
            return;
        }
        String email = normalizeEmail(user.getEmail());
        String photoUrl = buildPhotoUrl(user.getProfilePhotoFileName());
        String category = nonBlank(user.getProfessionalCategory(), user.getRole() == UserRole.INFLUENCER ? "Influencer" : "Actor");
        String city = nonBlank(user.getCity(), "Not specified");
        String phone = nonBlank(user.getPhone(), "Not provided");

        ArtistProfile artist = artistRepo.findByEmailIgnoreCase(email).orElseGet(ArtistProfile::new);
        artist.setEmail(email);
        artist.setFullName(user.getFullName());
        artist.setCategory(category);
        artist.setGender(nonBlank(user.getGender(), "Not specified"));
        artist.setAge(user.getActingStartAge() != null && user.getActingStartAge() > 0 ? user.getActingStartAge() : 18);
        artist.setCity(city);
        artist.setPhone(phone);
        if (artist.getAgencyName() == null || artist.getAgencyName().isBlank()) artist.setAgencyName("Independent");
        artist.setExpertise(nonBlank(user.getExperienceCategory(), "Standard"));
        if (artist.getLanguages() == null || artist.getLanguages().isBlank()) artist.setLanguages("English, Hindi");
        if (artist.getSkills() == null || artist.getSkills().isBlank()) artist.setSkills(category + ", Camera Facing, Auditions");
        if (user.getPortfolioOrBio() != null) artist.setBio(user.getPortfolioOrBio());
        artist.setAvatarUrl(photoUrl);
        artist.setProfileVerified(user.getVerificationStatus() == VerificationStatus.APPROVED);
        artist.setVerificationStatus(user.getVerificationStatus() == VerificationStatus.APPROVED ? "Verified" : "Pending");
        artistRepo.save(artist);

        TalentProfile talent = talentRepo.findByAccountEmailIgnoreCase(email).orElseGet(TalentProfile::new);
        talent.setAccountEmail(email);
        talent.setFullName(user.getFullName());
        talent.setCategory(category);
        if (talent.getSpecialty() == null || talent.getSpecialty().isBlank()) talent.setSpecialty(category);
        talent.setGender(nonBlank(user.getGender(), "Not specified"));
        talent.setCity(city);
        if (talent.getLanguages() == null || talent.getLanguages().isBlank()) talent.setLanguages("English, Hindi");
        if (talent.getContractTypes() == null || talent.getContractTypes().isBlank()) talent.setContractTypes("Per-Shoot, Campaign, Event");
        if (talent.getBaseRate() == null) talent.setBaseRate(BigDecimal.ZERO);
        talent.setVerified(user.getVerificationStatus() == VerificationStatus.APPROVED);
        talent.setPhotoUrl(photoUrl);
        if (user.getPortfolioOrBio() != null) talent.setBio(user.getPortfolioOrBio());
        talentRepo.save(talent);
    }

    public void syncInfluencerStats(UserAccount user, Long followerCount, String influencerPlatform) {
        if (user == null || user.getEmail() == null) return;
        String cat = user.getProfessionalCategory() == null ? "" : user.getProfessionalCategory().toLowerCase(Locale.ROOT);
        boolean isInfluencer = user.getRole() == UserRole.INFLUENCER
                || cat.contains("influencer") || cat.contains("creator") || cat.contains("ugc");
        if (!isInfluencer) return;
        String email = normalizeEmail(user.getEmail());
        TalentProfile talent = talentRepo.findByAccountEmailIgnoreCase(email).orElse(null);
        if (talent == null) return;
        if (followerCount != null && followerCount >= 0) {
            talent.setFollowerCount(followerCount);
        }
        if (influencerPlatform != null && !influencerPlatform.isBlank()) {
            String bio = talent.getBio() == null ? "" : talent.getBio();
            if (!bio.toLowerCase(Locale.ROOT).contains(influencerPlatform.toLowerCase(Locale.ROOT))) {
                talent.setBio((bio.isBlank() ? "" : bio + "\n") + "Platform: " + influencerPlatform.trim());
            }
        }
        talentRepo.save(talent);
    }

    public SuperAdmin ensureSuperAdminForUser(UserAccount adminUser, String rawPassword) {
        String email = normalizeEmail(adminUser.getEmail());
        return adminRepo.findByEmailIgnoreCase(email).orElseGet(() -> {
            SuperAdmin sa = new SuperAdmin();
            sa.setAdminCode("EW-ADM-" + adminUser.getId());
            sa.setFullName(adminUser.getFullName());
            sa.setEmail(email);
            String pwd = (rawPassword != null && !rawPassword.isBlank()) ? rawPassword : UUID.randomUUID().toString();
            sa.setPasswordHash(passwordService.hash(pwd));
            sa.setRoleTitle("Super Admin");
            sa.setActive(!adminUser.isSuspended());
            return adminRepo.save(sa);
        });
    }

    public CastingCompany ensureCastingCompanyForUser(UserAccount user, String rawPassword) {
        String email = normalizeEmail(user.getEmail());
        Optional<CastingCompany> existing = companyRepo.findByCompanyEmailIgnoreCase(email);
        if (existing.isPresent()) {
            seedService.createDefaultFolders(existing.get().getId());
            return existing.get();
        }
        CastingCompany c = new CastingCompany();
        c.setRepresentativeName(nonBlank(user.getFullName(), "Casting Director"));
        c.setCompanyName(nonBlank(user.getOrganizationName(), user.getFullName()));
        c.setCompanyEmail(email);
        c.setContactNumber(nonBlank(user.getPhone(), "Not provided"));
        String pwd = (rawPassword != null && !rawPassword.isBlank()) ? rawPassword : UUID.randomUUID().toString();
        c.setPasswordHash(passwordService.hash(pwd));
        c.setCompanyLogoPath("");
        c.setCompanyAddress("Not provided");
        c.setCity(nonBlank(user.getCity(), "Not specified"));
        c.setState("India");
        c.setCountry("India");
        c.setCompanyDescription(nonBlank(user.getPortfolioOrBio(), "Registered casting studio"));
        boolean approved = user.getVerificationStatus() == VerificationStatus.APPROVED;
        c.setAccountStatus(approved ? "Approved" : (user.getVerificationStatus() == VerificationStatus.REJECTED ? "Rejected" : "Pending"));
        c.setDocumentVerification(approved ? "Verified" : "Pending");
        c.setEmailVerification(approved ? "Verified" : "Not verified");
        c.setMobileVerification("Not verified");
        c.setAccountSuspension(user.isSuspended() ? "Suspended" : "Active");
        c.setVerifiedBadge(approved && !user.isSuspended());
        c.setSubscriptionActive(false);
        CastingCompany saved = companyRepo.save(c);
        seedService.createDefaultFolders(saved.getId());
        return saved;
    }

    @Transactional
    public InvestorProfile ensureInvestorProfileForUser(UserAccount investorUser) {
        return investorProfileRepo.findByUserAccount(investorUser).orElseGet(() -> {
            InvestorProfile profile = new InvestorProfile();
            profile.setUserAccount(investorUser);
            profile.setInvestorName(nonBlank(investorUser.getFullName(), "Investor"));
            profile.setFirmName(nonBlank(investorUser.getOrganizationName(), ""));
            profile.setCity(nonBlank(investorUser.getCity(), ""));
            profile.setBio(nonBlank(investorUser.getPortfolioOrBio(), ""));
            profile.setInvestmentModel("Equity");
            profile.setMinTicketSize(BigDecimal.ZERO);
            profile.setMaxTicketSize(BigDecimal.ZERO);
            profile.setVerified(investorUser.getVerificationStatus() == VerificationStatus.APPROVED && !investorUser.isSuspended());
            profile.setUpdatedAt(java.time.LocalDateTime.now());
            return investorProfileRepo.save(profile);
        });
    }

    @Transactional
    public void syncInvestorVerification(UserAccount investorUser) {
        if (investorUser == null || investorUser.getRole() != UserRole.INVESTOR) return;
        InvestorProfile profile = ensureInvestorProfileForUser(investorUser);
        profile.setVerified(investorUser.getVerificationStatus() == VerificationStatus.APPROVED && !investorUser.isSuspended());
        profile.setUpdatedAt(java.time.LocalDateTime.now());
        investorProfileRepo.save(profile);
    }

    public Optional<UserAccount> findAuthenticatedCastingUser(String email, String rawPassword) {
        if (email == null || rawPassword == null) return Optional.empty();
        return userAccountRepository.findByEmailAndRole(normalizeEmail(email), UserRole.CASTING)
                .filter(u -> rawPassword.equals(u.getPassword()) || passwordService.matches(rawPassword, u.getPassword()));
    }

    public Map<String, Object> toSessionUserMap(UserAccount user) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", user.getId());
        m.put("fullName", user.getFullName());
        m.put("email", user.getEmail());
        m.put("role", user.getRole().name());
        m.put("displayName", user.getRole().getDisplayName());
        m.put("dashboardUrl", user.getRole().getDashboardUrl());
        m.put("organizationName", user.getOrganizationName() == null ? "" : user.getOrganizationName());
        m.put("professionalCategory", user.getProfessionalCategory() == null ? "" : user.getProfessionalCategory());
        m.put("actingStartAge", user.getActingStartAge());
        m.put("dateOfBirth", user.getDateOfBirth() == null ? "" : user.getDateOfBirth());
        m.put("experienceCategory", user.getExperienceCategory() == null ? "" : user.getExperienceCategory());
        m.put("gender", user.getGender() == null ? "" : user.getGender());
        m.put("phone", user.getPhone() == null ? "" : user.getPhone());
        m.put("city", user.getCity() == null ? "" : user.getCity());
        m.put("shippingAddress", user.getShippingAddress() == null ? "" : user.getShippingAddress());
        m.put("shippingPinCode", user.getShippingPinCode() == null ? "" : user.getShippingPinCode());
        m.put("portfolioOrBio", user.getPortfolioOrBio() == null ? "" : user.getPortfolioOrBio());
        m.put("profilePhotoUrl", buildPhotoUrl(user.getProfilePhotoFileName()));
        m.put("verificationStatus", user.getVerificationStatus() == null ? VerificationStatus.APPROVED.name() : user.getVerificationStatus().name());
        m.put("publicProfile", user.isPublicProfile());
        m.put("emailAlerts", user.isEmailAlerts());
        m.put("auditionReminders", user.isAuditionReminders());
        m.put("availabilityLabel", user.getAvailabilityLabel());
        if (user.getEmail() != null) {
            talentRepo.findByAccountEmailIgnoreCase(normalizeEmail(user.getEmail())).ifPresent(tp -> {
                m.put("followerCount", tp.getFollowerCount() != null ? tp.getFollowerCount() : 0L);
            });
        }
        populateReferralFields(user, userAccountRepository, m);
        return m;
    }

    public static String ensureReferralCode(UserAccount user, UserAccountRepository repo) {
        if (user == null) return "";
        if (user.getReferralCode() == null || user.getReferralCode().isBlank()) {
            String candidate;
            int attempts = 0;
            do {
                candidate = UserAccount.generateReferralCode();
                attempts++;
            } while (repo.findByReferralCodeIgnoreCase(candidate).isPresent() && attempts < 10);
            user.setReferralCode(candidate);
            repo.save(user);
        }
        return user.getReferralCode();
    }

    public static void populateReferralFields(UserAccount user, UserAccountRepository repo, Map<String, Object> target) {
        if (user == null || target == null) return;
        target.put("referralCode", ensureReferralCode(user, repo));
        target.put("referredByCode", user.getReferredByCode() == null ? "" : user.getReferredByCode());
        target.put("referralCount", user.getReferralCount());
    }

    public UserAccount resolveValidReferrer(String referralCodeRaw) {
        return resolveValidReferrer(referralCodeRaw, userAccountRepository);
    }

    public static UserAccount resolveValidReferrer(String referralCodeRaw, UserAccountRepository repo) {
        if (referralCodeRaw == null || referralCodeRaw.isBlank()) {
            return null;
        }
        String code = referralCodeRaw.trim().toUpperCase(Locale.ROOT);
        return repo.findByReferralCodeIgnoreCase(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid referral code."));
    }

    @Transactional
    public void applyValidatedReferral(UserAccount newUser, UserAccount referrer) {
        applyValidatedReferral(newUser, referrer, userAccountRepository, notificationRepository);
    }

    public static void applyValidatedReferral(
            UserAccount newUser,
            UserAccount referrer,
            UserAccountRepository userRepo,
            VendorNotificationRepository notifRepo
    ) {
        if (newUser == null || referrer == null) return;
        if (Objects.equals(newUser.getId(), referrer.getId())) return;
        if (newUser.getReferredByCode() != null && !newUser.getReferredByCode().isBlank()) return;
        newUser.setReferredByCode(referrer.getReferralCode());
        userRepo.save(newUser);
        referrer.setReferralCount(referrer.getReferralCount() + 1);
        userRepo.save(referrer);
        if (notifRepo != null) {
            notifRepo.save(new VendorNotification(
                    referrer,
                    "New Referral Joined!",
                    newUser.getFullName() + " (" + newUser.getRole().getDisplayName() + ") signed up using your referral code " + referrer.getReferralCode() + ".",
                    "REFERRAL_JOINED",
                    newUser.getId()
            ));
        }
    }

    public static String buildPhotoUrl(String fileName) {
        return fileName == null || fileName.isBlank() ? "" : "/api/auth/actors/photo/" + fileName;
    }

    private static String normalizeEmail(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static String nonBlank(String candidate, String fallback) {
        return (candidate != null && !candidate.isBlank()) ? candidate.trim() : fallback;
    }
}
