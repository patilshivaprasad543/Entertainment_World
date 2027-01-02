package com.example.demo.service;

import com.example.demo.dto.AuthResponse;
import com.example.demo.dto.LoginRequest;
import com.example.demo.model.CategoryVendorProfile;
import com.example.demo.model.InvestorProfile;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorProfile;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.CategoryVendorProfileRepository;
import com.example.demo.repository.InvestorProfileRepository;
import com.example.demo.repository.PlatformSettingRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorProfileRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class RoleAuthService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private static final Set<String> PROFESSIONAL_CATEGORIES = Set.of(
            "Actor",
            "Actress",
            "Influencer",
            "Child Artist",
            "Model",
            "Voice Artist / Dubbing",
            "Dancer / Choreographer",
            "Singer / Musician",
            "Comedian",
            "Anchor / Host",
            "Stunt Performer",
            "Director / Filmmaker",
            "Scriptwriter / Lyricist"
    );

    public static final Path UPLOAD_DIR = Paths.get("uploads", "verification-docs").toAbsolutePath().normalize();
    public static final Path PHOTO_DIR = Paths.get("uploads", "profile-photos").toAbsolutePath().normalize();

    private final UserAccountRepository userAccountRepository;
    private final VendorProfileRepository vendorProfileRepository;
    private final CategoryVendorProfileRepository categoryVendorProfileRepository;
    private final PlatformSettingRepository platformSettingRepository;
    private final InvestorProfileRepository investorProfileRepository;
    private final SessionAuthService sessionAuthService;
    private final PortalBridgeService portalBridgeService;
    private final EmailOtpService emailOtpService;
    private final ObjectProvider<MultiCategoryVendorService> multiCategoryVendorServiceProvider;

    @Autowired(required = false)
    private SmsWhatsAppNotificationService smsWhatsAppNotificationService;

    @Autowired(required = false)
    private UserDashboardFlowService userDashboardFlowService;

    public RoleAuthService(
            UserAccountRepository userAccountRepository,
            VendorProfileRepository vendorProfileRepository,
            CategoryVendorProfileRepository categoryVendorProfileRepository,
            PlatformSettingRepository platformSettingRepository,
            InvestorProfileRepository investorProfileRepository,
            SessionAuthService sessionAuthService,
            PortalBridgeService portalBridgeService,
            EmailOtpService emailOtpService,
            ObjectProvider<MultiCategoryVendorService> multiCategoryVendorServiceProvider) {
        this.userAccountRepository = userAccountRepository;
        this.vendorProfileRepository = vendorProfileRepository;
        this.categoryVendorProfileRepository = categoryVendorProfileRepository;
        this.platformSettingRepository = platformSettingRepository;
        this.investorProfileRepository = investorProfileRepository;
        this.sessionAuthService = sessionAuthService;
        this.portalBridgeService = portalBridgeService;
        this.emailOtpService = emailOtpService;
        this.multiCategoryVendorServiceProvider = multiCategoryVendorServiceProvider;
    }

    public ResponseEntity<AuthResponse> registerProfessional(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String categoryRaw,
            Integer actingStartAge,
            String dateOfBirthRaw,
            String experienceCategoryRaw,
            String genderRaw,
            String phoneRaw,
            String cityRaw,
            String portfolioOrBioRaw,
            MultipartFile photoFile
    ) {
        return registerProfessional(
                fullNameRaw, emailRaw, passwordRaw, categoryRaw, actingStartAge,
                dateOfBirthRaw, experienceCategoryRaw, genderRaw, phoneRaw, cityRaw, portfolioOrBioRaw, photoFile, null);
    }

    public ResponseEntity<AuthResponse> registerProfessional(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String categoryRaw,
            Integer actingStartAge,
            String dateOfBirthRaw,
            String experienceCategoryRaw,
            String genderRaw,
            String phoneRaw,
            String cityRaw,
            String portfolioOrBioRaw,
            MultipartFile photoFile,
            String referralCodeRaw
    ) {
        String fullName = trimOrEmpty(fullNameRaw);
        String email = trimOrEmpty(emailRaw).toLowerCase();
        String password = passwordRaw == null ? "" : passwordRaw;
        String category = trimOrEmpty(categoryRaw);
        String dateOfBirth = trimOrEmpty(dateOfBirthRaw);
        String experienceCategory = trimOrEmpty(experienceCategoryRaw);
        String gender = trimOrEmpty(genderRaw);
        String phone = trimOrEmpty(phoneRaw);
        String city = trimOrEmpty(cityRaw);
        String portfolioOrBio = trimOrEmpty(portfolioOrBioRaw);

        ResponseEntity<AuthResponse> validationError = validateBaseCredentials(fullName, email, password, UserRole.ACTOR);
        if (validationError != null) {
            return validationError;
        }
        if (!PROFESSIONAL_CATEGORIES.contains(category)) {
            return error(HttpStatus.BAD_REQUEST, "Please select a valid professional category.");
        }
        if (actingStartAge == null || actingStartAge < 1 || actingStartAge > 100) {
            return error(HttpStatus.BAD_REQUEST, "Please enter a valid acting/career start age (1–100).");
        }
        if (phone.isEmpty() || city.isEmpty()) {
            return error(HttpStatus.BAD_REQUEST, "Phone number and city are required for your profile.");
        }
        if (photoFile == null || photoFile.isEmpty()) {
            return error(HttpStatus.BAD_REQUEST, "Please upload a profile photo (JPG, PNG, or WEBP).");
        }
        UserAccount referrer;
        try {
            referrer = portalBridgeService.resolveValidReferrer(referralCodeRaw);
        } catch (org.springframework.web.server.ResponseStatusException ex) {
            return error(HttpStatus.BAD_REQUEST, ex.getReason());
        }

        emailOtpService.consumeVerifiedEmailOtp(email, UserRole.ACTOR);

        String storedPhoto;
        try {
            storedPhoto = storeFile(photoFile, PHOTO_DIR);
        } catch (IOException ex) {
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save profile photo.");
        }

        UserAccount account = new UserAccount(fullName, email, password, UserRole.ACTOR);
        account.setProfessionalCategory(category);
        account.setActingStartAge(actingStartAge);
        account.setDateOfBirth(dateOfBirth.isEmpty() ? null : dateOfBirth);
        account.setExperienceCategory(experienceCategory.isEmpty() ? null : experienceCategory);
        account.setGender(gender.isEmpty() ? null : gender);
        account.setProfilePhotoFileName(storedPhoto);
        account.setPhone(phone);
        account.setCity(city);
        account.setPortfolioOrBio(portfolioOrBio);
        account.setEmailVerified(true);
        account.setEmailVerifiedAt(java.time.LocalDateTime.now());
        account.setCreatedAt(java.time.LocalDateTime.now());
        account.setVerificationStatus(VerificationStatus.APPROVED);

        UserAccount saved = userAccountRepository.save(account);
        portalBridgeService.applyValidatedReferral(saved, referrer);
        portalBridgeService.syncProfessionalProfiles(saved);
        sendSignupWelcomeAlert(saved, UserRole.ACTOR);
        return ResponseEntity.status(HttpStatus.CREATED).body(new AuthResponse(
                true,
                category + " profile created successfully! You can now sign in.",
                saved.getFullName(),
                saved.getEmail(),
                UserRole.ACTOR.name(),
                saved.getProfessionalCategory(),
                saved.getActingStartAge(),
                saved.getDateOfBirth(),
                saved.getExperienceCategory(),
                saved.getGender(),
                buildPhotoUrl(saved.getProfilePhotoFileName()),
                UserRole.ACTOR.getDashboardUrl()
        ));
    }

    public ResponseEntity<AuthResponse> registerInfluencer(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String phoneRaw,
            String cityRaw,
            String bioRaw
    ) {
        return registerInfluencer(fullNameRaw, emailRaw, passwordRaw, phoneRaw, cityRaw, bioRaw, null);
    }

    public ResponseEntity<AuthResponse> registerInfluencer(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String phoneRaw,
            String cityRaw,
            String bioRaw,
            String referralCodeRaw
    ) {
        String fullName = trimOrEmpty(fullNameRaw);
        String email = trimOrEmpty(emailRaw).toLowerCase();
        String password = passwordRaw == null ? "" : passwordRaw;

        ResponseEntity<AuthResponse> validationError = validateBaseCredentials(fullName, email, password, UserRole.INFLUENCER);
        if (validationError != null) {
            return validationError;
        }
        UserAccount referrer;
        try {
            referrer = portalBridgeService.resolveValidReferrer(referralCodeRaw);
        } catch (org.springframework.web.server.ResponseStatusException ex) {
            return error(HttpStatus.BAD_REQUEST, ex.getReason());
        }

        String phone = trimOrNull(phoneRaw);

        UserAccount account = new UserAccount(fullName, email, password, UserRole.INFLUENCER);
        account.setProfessionalCategory("Influencer");
        account.setPhone(phone);
        account.setCity(trimOrNull(cityRaw));
        account.setPortfolioOrBio(trimOrNull(bioRaw));
        account.setEmailVerified(true);
        account.setEmailVerifiedAt(java.time.LocalDateTime.now());
        account.setVerificationStatus(VerificationStatus.PENDING);

        UserAccount saved = userAccountRepository.save(account);
        portalBridgeService.applyValidatedReferral(saved, referrer);
        portalBridgeService.syncProfessionalProfiles(saved);
        emailOtpService.notifyAdminsOfNewRegistration(saved);
        sendSignupWelcomeAlert(saved, UserRole.INFLUENCER);
        return ResponseEntity.status(HttpStatus.CREATED).body(new AuthResponse(
                true,
                "Influencer registration submitted! Waiting for Admin approval before sign-in.",
                saved.getFullName(),
                saved.getEmail(),
                UserRole.INFLUENCER.name(),
                "Influencer",
                null,
                null,
                null,
                null,
                null,
                UserRole.INFLUENCER.getDashboardUrl()
        ));
    }

    public ResponseEntity<AuthResponse> registerUser(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String phoneRaw,
            String cityRaw,
            String preferredLanguagesRaw
    ) {
        return registerUser(fullNameRaw, emailRaw, passwordRaw, phoneRaw, cityRaw, preferredLanguagesRaw, null);
    }

    public ResponseEntity<AuthResponse> registerUser(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String phoneRaw,
            String cityRaw,
            String preferredLanguagesRaw,
            String referralCodeRaw
    ) {
        String fullName = trimOrEmpty(fullNameRaw);
        String email = trimOrEmpty(emailRaw).toLowerCase();
        String password = passwordRaw == null ? "" : passwordRaw;

        ResponseEntity<AuthResponse> validationError = validateBaseCredentials(fullName, email, password, UserRole.USER);
        if (validationError != null) {
            return validationError;
        }
        UserAccount referrer;
        try {
            referrer = portalBridgeService.resolveValidReferrer(referralCodeRaw);
        } catch (org.springframework.web.server.ResponseStatusException ex) {
            return error(HttpStatus.BAD_REQUEST, ex.getReason());
        }

        String phone = trimOrNull(phoneRaw);

        UserAccount account = new UserAccount(fullName, email, password, UserRole.USER);
        account.setProfessionalCategory("Audience Member");
        account.setPhone(phone);
        account.setCity(trimOrNull(cityRaw));
        account.setPortfolioOrBio(trimOrNull(preferredLanguagesRaw));
        account.setEmailVerified(true);
        account.setEmailVerifiedAt(java.time.LocalDateTime.now());
        account.setVerificationStatus(VerificationStatus.APPROVED);

        UserAccount saved = userAccountRepository.save(account);
        portalBridgeService.applyValidatedReferral(saved, referrer);
        sendSignupWelcomeAlert(saved, UserRole.USER);
        if (userDashboardFlowService != null) {
            userDashboardFlowService.onUserRegistered(saved);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(new AuthResponse(
                true,
                "User account created successfully!",
                saved.getFullName(),
                saved.getEmail(),
                UserRole.USER.name(),
                saved.getProfessionalCategory(),
                null,
                null,
                null,
                null,
                null,
                UserRole.USER.getDashboardUrl()
        ));
    }

    @Transactional
    public ResponseEntity<AuthResponse> registerInvestor(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String firmNameRaw,
            String minTicketRaw,
            String maxTicketRaw,
            String preferredGenresRaw,
            String investmentModelRaw,
            String bioRaw,
            String cityRaw,
            String documentTypeRaw,
            String documentNumberRaw,
            MultipartFile documentFile
    ) {
        return registerInvestor(
                fullNameRaw, emailRaw, passwordRaw, firmNameRaw, minTicketRaw, maxTicketRaw,
                preferredGenresRaw, investmentModelRaw, bioRaw, cityRaw, documentTypeRaw, documentNumberRaw, documentFile, null);
    }

    @Transactional
    public ResponseEntity<AuthResponse> registerInvestor(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String firmNameRaw,
            String minTicketRaw,
            String maxTicketRaw,
            String preferredGenresRaw,
            String investmentModelRaw,
            String bioRaw,
            String cityRaw,
            String documentTypeRaw,
            String documentNumberRaw,
            MultipartFile documentFile,
            String referralCodeRaw
    ) {
        return registerInvestor(
                fullNameRaw, emailRaw, passwordRaw, firmNameRaw, minTicketRaw, maxTicketRaw,
                preferredGenresRaw, investmentModelRaw, bioRaw, cityRaw, documentTypeRaw, documentNumberRaw,
                documentFile, referralCodeRaw, null);
    }

    @Transactional
    public ResponseEntity<AuthResponse> registerInvestor(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String firmNameRaw,
            String minTicketRaw,
            String maxTicketRaw,
            String preferredGenresRaw,
            String investmentModelRaw,
            String bioRaw,
            String cityRaw,
            String documentTypeRaw,
            String documentNumberRaw,
            MultipartFile documentFile,
            String referralCodeRaw,
            String phoneRaw
    ) {
        return registerInvestor(
                fullNameRaw, emailRaw, passwordRaw, firmNameRaw, minTicketRaw, maxTicketRaw,
                preferredGenresRaw, investmentModelRaw, bioRaw, cityRaw, documentTypeRaw, documentNumberRaw,
                documentFile, referralCodeRaw, phoneRaw, null, null, null, null);
    }

    @Transactional
    public ResponseEntity<AuthResponse> registerInvestor(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String firmNameRaw,
            String minTicketRaw,
            String maxTicketRaw,
            String preferredGenresRaw,
            String investmentModelRaw,
            String bioRaw,
            String cityRaw,
            String documentTypeRaw,
            String documentNumberRaw,
            MultipartFile documentFile,
            String referralCodeRaw,
            String phoneRaw,
            String companyNameRaw,
            String companyRegNumberRaw,
            String companyPanRaw,
            String companyGstNumberRaw
    ) {
        String fullName = trimOrEmpty(fullNameRaw);
        String email = trimOrEmpty(emailRaw).toLowerCase();
        String password = passwordRaw == null ? "" : passwordRaw;
        String firmName = trimOrEmpty(firmNameRaw);
        String investmentModel = trimOrEmpty(investmentModelRaw);
        if (investmentModel.isEmpty()) investmentModel = "Equity";

        ResponseEntity<AuthResponse> validationError = validateBaseCredentials(fullName, email, password, UserRole.INVESTOR);
        if (validationError != null) {
            return validationError;
        }
        UserAccount referrer;
        try {
            referrer = portalBridgeService.resolveValidReferrer(referralCodeRaw);
        } catch (org.springframework.web.server.ResponseStatusException ex) {
            return error(HttpStatus.BAD_REQUEST, ex.getReason());
        }

        String phone = trimOrNull(phoneRaw);

        String storedDoc = null;
        if (documentFile != null && !documentFile.isEmpty()) {
            try {
                storedDoc = storeFile(documentFile, UPLOAD_DIR);
            } catch (IOException ex) {
                return error(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store verification document.");
            }
        }

        UserAccount account = new UserAccount(fullName, email, password, UserRole.INVESTOR);
        account.setPhone(phone);
        account.setEmailVerified(true);
        account.setEmailVerifiedAt(java.time.LocalDateTime.now());
        account.setOrganizationName(firmName.isEmpty() ? fullName : firmName);
        account.setProfessionalCategory(investmentModel);
        account.setCity(trimOrNull(cityRaw));
        account.setPortfolioOrBio(trimOrNull(bioRaw));
        account.setDocumentType(trimOrNull(documentTypeRaw));
        account.setDocumentNumber(trimOrNull(documentNumberRaw));
        account.setDocumentFileName(storedDoc);
        account.setVerificationStatus(VerificationStatus.PENDING);

        UserAccount saved = userAccountRepository.save(account);
        portalBridgeService.applyValidatedReferral(saved, referrer);

        InvestorProfile profile = new InvestorProfile();
        profile.setUserAccount(saved);
        profile.setInvestorName(fullName);
        String companyName = trimOrEmpty(companyNameRaw);
        profile.setFirmName(firmName.isEmpty() ? companyName : firmName);
        profile.setCompanyName(trimOrNull(companyNameRaw));
        profile.setCompanyRegNumber(trimOrNull(companyRegNumberRaw));
        profile.setCompanyPan(trimOrNull(companyPanRaw) != null ? trimOrNull(companyPanRaw).toUpperCase() : null);
        profile.setCompanyGstNumber(trimOrNull(companyGstNumberRaw) != null ? trimOrNull(companyGstNumberRaw).toUpperCase() : null);
        profile.setPanOrCin(trimOrNull(companyRegNumberRaw) != null ? trimOrNull(companyRegNumberRaw) : trimOrNull(companyPanRaw));
        profile.setKycStatus("PENDING_REVIEW");
        profile.setMinTicketSize(parseBigDecimalOrZero(minTicketRaw));
        profile.setMaxTicketSize(parseBigDecimalOrZero(maxTicketRaw));
        profile.setPreferredGenres(trimOrEmpty(preferredGenresRaw));
        profile.setInvestmentModel(investmentModel);
        profile.setBio(trimOrNull(bioRaw));
        profile.setCity(trimOrNull(cityRaw));
        profile.setVerified(false);
        profile.setUpdatedAt(java.time.LocalDateTime.now());
        investorProfileRepository.save(profile);
        emailOtpService.notifyAdminsOfNewRegistration(saved);
        sendSignupWelcomeAlert(saved, UserRole.INVESTOR);

        return ResponseEntity.status(HttpStatus.CREATED).body(new AuthResponse(
                true,
                "Investor account registered! Your account is waiting for Admin approval before sign-in.",
                saved.getFullName(),
                saved.getEmail(),
                UserRole.INVESTOR.name(),
                investmentModel,
                null,
                null,
                null,
                null,
                null,
                UserRole.INVESTOR.getDashboardUrl()
        ));
    }

    private static java.math.BigDecimal parseBigDecimalOrZero(String raw) {
        if (raw == null || raw.isBlank()) return java.math.BigDecimal.ZERO;
        try {
            java.math.BigDecimal v = new java.math.BigDecimal(raw.trim().replace(",", ""));
            return v.compareTo(java.math.BigDecimal.ZERO) < 0 ? java.math.BigDecimal.ZERO : v;
        } catch (NumberFormatException ex) {
            return java.math.BigDecimal.ZERO;
        }
    }

    public ResponseEntity<AuthResponse> registerWithDocuments(
            UserRole role,
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String organizationNameRaw,
            String documentTypeRaw,
            String documentNumberRaw,
            MultipartFile documentFile
    ) {
        return registerWithDocuments(
                role, fullNameRaw, emailRaw, passwordRaw, organizationNameRaw, documentTypeRaw, documentNumberRaw, documentFile, null);
    }

    public ResponseEntity<AuthResponse> registerWithDocuments(
            UserRole role,
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String organizationNameRaw,
            String documentTypeRaw,
            String documentNumberRaw,
            MultipartFile documentFile,
            String referralCodeRaw
    ) {
        return registerWithDocuments(
                role, fullNameRaw, emailRaw, passwordRaw, organizationNameRaw, documentTypeRaw, documentNumberRaw,
                documentFile, referralCodeRaw, null);
    }

    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public ResponseEntity<AuthResponse> registerWithDocuments(
            UserRole role,
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String organizationNameRaw,
            String documentTypeRaw,
            String documentNumberRaw,
            MultipartFile documentFile,
            String referralCodeRaw,
            String phoneRaw
    ) {
        String fullName = truncate(trimOrEmpty(fullNameRaw), 255);
        String email = truncate(trimOrEmpty(emailRaw).toLowerCase(), 255);
        String password = passwordRaw == null ? "" : passwordRaw;
        String organizationName = truncate(trimOrEmpty(organizationNameRaw), 150);
        String documentType = truncate(trimOrEmpty(documentTypeRaw), 100);
        String documentNumber = truncate(trimOrEmpty(documentNumberRaw), 100);

        ResponseEntity<AuthResponse> validationError = validateBaseCredentials(fullName, email, password, role);
        if (validationError != null) {
            return validationError;
        }
        if (organizationName.isEmpty() || documentType.isEmpty() || documentNumber.isEmpty()) {
            return error(HttpStatus.BAD_REQUEST, "Organization name, document type, and document number are required.");
        }
        if (documentFile == null || documentFile.isEmpty()) {
            return error(HttpStatus.BAD_REQUEST, "Please upload a verification document (PDF, JPG, or PNG).");
        }
        UserAccount referrer;
        try {
            referrer = portalBridgeService.resolveValidReferrer(referralCodeRaw);
        } catch (org.springframework.web.server.ResponseStatusException ex) {
            return error(HttpStatus.BAD_REQUEST, ex.getReason());
        }

        emailOtpService.assertVerifiedEmailOtp(email, role);
        String phone = truncate(trimOrNull(phoneRaw), 30);

        String storedFileName;
        try {
            storedFileName = truncate(storeFile(documentFile, UPLOAD_DIR), 255);
        } catch (IOException ex) {
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store verification document.");
        }

        UserAccount account = new UserAccount(fullName, email, password, role);
        account.setPhone(phone);
        account.setOrganizationName(organizationName);
        account.setDocumentType(documentType);
        account.setDocumentNumber(documentNumber);
        account.setDocumentFileName(storedFileName);
        account.setEmailVerified(true);
        account.setEmailVerifiedAt(java.time.LocalDateTime.now());
        account.setCreatedAt(java.time.LocalDateTime.now());
        account.setVerificationStatus(VerificationStatus.PENDING);

        UserAccount saved = userAccountRepository.save(account);
        portalBridgeService.applyValidatedReferral(saved, referrer);
        if (role == UserRole.CASTING) {
            portalBridgeService.ensureCastingCompanyForUser(saved, password);
        }
        emailOtpService.consumeVerifiedEmailOtp(email, role);
        emailOtpService.notifyAdminsOfNewRegistration(saved);
        sendSignupWelcomeAlert(saved, role);
        String msg = "Registration submitted! Your email is verified and your account is waiting for Admin approval.";
        return ResponseEntity.status(HttpStatus.CREATED).body(new AuthResponse(
                true,
                msg,
                saved.getFullName(),
                saved.getEmail(),
                role.name(),
                null,
                null,
                null,
                null,
                null,
                null,
                role.getDashboardUrl()
        ));
    }

    @Transactional
    public ResponseEntity<AuthResponse> registerVendorWithProfile(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String organizationNameRaw,
            String designationRaw,
            String phoneRaw,
            String alternatePhoneRaw,
            Integer yearsInBusiness,
            Integer venuesManaged,
            String countryRaw,
            String stateRaw,
            String cityRaw,
            String pincodeRaw,
            String websiteUrlRaw,
            String bioRaw,
            String aboutUsRaw,
            String documentTypeRaw,
            String documentNumberRaw,
            MultipartFile documentFile,
            MultipartFile logoFile,
            MultipartFile coverFile,
            boolean acceptedTerms,
            boolean acceptedPrivacyPolicy
    ) {
        return registerVendorWithProfile(
                fullNameRaw, emailRaw, passwordRaw, organizationNameRaw, designationRaw,
                phoneRaw, alternatePhoneRaw, yearsInBusiness, venuesManaged,
                countryRaw, stateRaw, cityRaw, pincodeRaw, websiteUrlRaw, bioRaw, aboutUsRaw,
                documentTypeRaw, documentNumberRaw, documentFile, logoFile, coverFile,
                acceptedTerms, acceptedPrivacyPolicy, null, null, null, null, null);
    }

    @Transactional
    public ResponseEntity<AuthResponse> registerVendorWithProfile(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String organizationNameRaw,
            String designationRaw,
            String phoneRaw,
            String alternatePhoneRaw,
            Integer yearsInBusiness,
            Integer venuesManaged,
            String countryRaw,
            String stateRaw,
            String cityRaw,
            String pincodeRaw,
            String websiteUrlRaw,
            String bioRaw,
            String aboutUsRaw,
            String documentTypeRaw,
            String documentNumberRaw,
            MultipartFile documentFile,
            MultipartFile logoFile,
            MultipartFile coverFile,
            boolean acceptedTerms,
            boolean acceptedPrivacyPolicy,
            String referralCodeRaw
    ) {
        return registerVendorWithProfile(
                fullNameRaw, emailRaw, passwordRaw, organizationNameRaw, designationRaw,
                phoneRaw, alternatePhoneRaw, yearsInBusiness, venuesManaged,
                countryRaw, stateRaw, cityRaw, pincodeRaw, websiteUrlRaw, bioRaw, aboutUsRaw,
                documentTypeRaw, documentNumberRaw, documentFile, logoFile, coverFile,
                acceptedTerms, acceptedPrivacyPolicy, referralCodeRaw, null, null, null, null);
    }

    @Transactional
    public ResponseEntity<AuthResponse> registerVendorWithProfile(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String organizationNameRaw,
            String designationRaw,
            String phoneRaw,
            String alternatePhoneRaw,
            Integer yearsInBusiness,
            Integer venuesManaged,
            String countryRaw,
            String stateRaw,
            String cityRaw,
            String pincodeRaw,
            String websiteUrlRaw,
            String bioRaw,
            String aboutUsRaw,
            String documentTypeRaw,
            String documentNumberRaw,
            MultipartFile documentFile,
            MultipartFile logoFile,
            MultipartFile coverFile,
            boolean acceptedTerms,
            boolean acceptedPrivacyPolicy,
            String selectedCategoriesRaw,
            String categoryDetailsJsonRaw
    ) {
        return registerVendorWithProfile(
                fullNameRaw, emailRaw, passwordRaw, organizationNameRaw, designationRaw,
                phoneRaw, alternatePhoneRaw, yearsInBusiness, venuesManaged,
                countryRaw, stateRaw, cityRaw, pincodeRaw, websiteUrlRaw, bioRaw, aboutUsRaw,
                documentTypeRaw, documentNumberRaw, documentFile, logoFile, coverFile,
                acceptedTerms, acceptedPrivacyPolicy, null, selectedCategoriesRaw, categoryDetailsJsonRaw,
                null, null);
    }

    @Transactional
    public ResponseEntity<AuthResponse> registerVendorWithProfile(
            String fullNameRaw,
            String emailRaw,
            String passwordRaw,
            String organizationNameRaw,
            String designationRaw,
            String phoneRaw,
            String alternatePhoneRaw,
            Integer yearsInBusiness,
            Integer venuesManaged,
            String countryRaw,
            String stateRaw,
            String cityRaw,
            String pincodeRaw,
            String websiteUrlRaw,
            String bioRaw,
            String aboutUsRaw,
            String documentTypeRaw,
            String documentNumberRaw,
            MultipartFile documentFile,
            MultipartFile logoFile,
            MultipartFile coverFile,
            boolean acceptedTerms,
            boolean acceptedPrivacyPolicy,
            String referralCodeRaw,
            String selectedCategoriesRaw,
            String categoryDetailsJsonRaw,
            String areaRaw,
            String addressRaw
    ) {
        if (!acceptedTerms || !acceptedPrivacyPolicy) {
            return error(HttpStatus.BAD_REQUEST, "Please accept Terms & Conditions and Privacy Policy.");
        }

        String phone = trimOrNull(phoneRaw);
        String alternatePhone = trimOrNull(alternatePhoneRaw);
        String pincode = trimOrNull(pincodeRaw);
        if (phone != null && phone.length() > 30) {
            return error(HttpStatus.BAD_REQUEST, "Phone number cannot exceed 30 characters.");
        }
        if (alternatePhone != null && alternatePhone.length() > 30) {
            return error(HttpStatus.BAD_REQUEST, "Alternate phone number cannot exceed 30 characters.");
        }
        if (pincode != null && pincode.length() > 20) {
            return error(HttpStatus.BAD_REQUEST, "Pincode cannot exceed 20 characters.");
        }
        if (yearsInBusiness != null && yearsInBusiness < 0) {
            return error(HttpStatus.BAD_REQUEST, "Years in business cannot be negative.");
        }
        if (venuesManaged != null && venuesManaged < 0) {
            return error(HttpStatus.BAD_REQUEST, "Venues managed cannot be negative.");
        }

        ResponseEntity<AuthResponse> baseRes = registerWithDocuments(
                UserRole.VENDOR, fullNameRaw, emailRaw, passwordRaw,
                organizationNameRaw, documentTypeRaw, documentNumberRaw, documentFile, referralCodeRaw, phone);
        if (!baseRes.getStatusCode().is2xxSuccessful() || baseRes.getBody() == null) {
            return baseRes;
        }

        UserAccount savedVendor = userAccountRepository
                .findByEmailAndRole(baseRes.getBody().email(), UserRole.VENDOR)
                .orElseThrow();
        if (phone != null) savedVendor.setPhone(phone);
        String city = trimOrNull(cityRaw);
        if (city != null) savedVendor.setCity(truncate(city, 80));
        userAccountRepository.save(savedVendor);

        VendorProfile profile = new VendorProfile();
        profile.setUserAccount(savedVendor);
        profile.setCompanyName(truncate(trimOrEmpty(organizationNameRaw), 150));
        profile.setContactPerson(truncate(trimOrEmpty(fullNameRaw), 120));
        profile.setBusinessEmail(truncate(savedVendor.getEmail(), 150));
        profile.setDesignation(truncate(trimOrNull(designationRaw), 120));
        profile.setPhone(phone);
        profile.setAlternatePhone(alternatePhone);
        profile.setYearsInBusiness(yearsInBusiness);
        profile.setVenuesManaged(venuesManaged);
        profile.setCountry(truncate(trimOrNull(countryRaw), 80));
        profile.setState(truncate(trimOrNull(stateRaw), 80));
        profile.setCity(truncate(city, 80));
        profile.setArea(truncate(trimOrNull(areaRaw), 120));
        profile.setAddress(truncate(trimOrNull(addressRaw), 255));
        profile.setPincode(pincode);
        profile.setWebsiteUrl(truncate(trimOrNull(websiteUrlRaw), 255));
        profile.setBio(truncate(trimOrNull(bioRaw), 500));
        profile.setAboutUs(truncate(trimOrNull(aboutUsRaw), 2000));
        profile.setAcceptedTerms(true);
        profile.setAcceptedPrivacyPolicy(true);
        profile.setUpdatedAt(java.time.LocalDateTime.now());

        try {
            if (logoFile != null && !logoFile.isEmpty()) {
                profile.setLogoFileName(storeFile(logoFile, VendorPortalService.LOGO_DIR));
            }
            if (coverFile != null && !coverFile.isEmpty()) {
                profile.setCoverImageFileName(storeFile(coverFile, VendorPortalService.COVER_DIR));
            }
        } catch (IOException ex) {
            try {
                TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            } catch (Exception ignored) {
                // No active transaction in direct unit call.
            }
            return error(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store logo or cover image.");
        }

        if (profile.getVendorCode() == null || profile.getVendorCode().isBlank()) {
            profile.setVendorCode("VND" + (1000L + savedVendor.getId()));
        }
        VendorProfile savedProfile = vendorProfileRepository.save(profile);

        MultiCategoryVendorService multiSvc = multiCategoryVendorServiceProvider.getIfAvailable();
        if (multiSvc != null && selectedCategoriesRaw != null && !selectedCategoriesRaw.isBlank()) {
            java.util.List<String> keys = new java.util.ArrayList<>();
            String cleaned = selectedCategoriesRaw.trim();
            if (cleaned.startsWith("[")) {
                cleaned = cleaned.substring(1, Math.max(1, cleaned.length() - 1));
            }
            for (String token : cleaned.split(",")) {
                String k = token.replace("\"", "").trim();
                if (!k.isEmpty()) keys.add(k);
            }
            if (!keys.isEmpty()) {
                java.util.Map<String, Object> detailsMap = new java.util.LinkedHashMap<>();
                if (categoryDetailsJsonRaw != null && !categoryDetailsJsonRaw.isBlank()) {
                    detailsMap.put("_raw", categoryDetailsJsonRaw);
                    for (String k : keys) {
                        detailsMap.put(k, categoryDetailsJsonRaw);
                    }
                }
                multiSvc.assignCategoriesDuringRegistration(savedVendor, savedProfile, keys, detailsMap);
            }
        }
        return baseRes;
    }

    private static String trimOrNull(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static String truncate(String value, int maxLen) {
        if (value == null) return null;
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private in.sp.main.service.PasswordService passwordService;

    public ResponseEntity<AuthResponse> login(UserRole role, LoginRequest request) {
        String email = trimOrEmpty(request.email()).toLowerCase();
        String password = request.password() == null ? "" : request.password();

        if (email.isEmpty() || password.isEmpty()) {
            return error(HttpStatus.BAD_REQUEST, "Email and password are required.");
        }

        Optional<UserAccount> found = userAccountRepository.findByEmailAndRole(email, role)
                .filter(user -> password.equals(user.getPassword())
                        || (passwordService != null && passwordService.matches(password, user.getPassword())));

        if (found.isEmpty() && java.util.Set.of(UserRole.USER, UserRole.ACTOR, UserRole.INFLUENCER).contains(role)) {
            for (UserRole altRole : java.util.List.of(UserRole.USER, UserRole.ACTOR, UserRole.INFLUENCER)) {
                if (altRole == role) continue;
                found = userAccountRepository.findByEmailAndRole(email, altRole)
                        .filter(user -> password.equals(user.getPassword())
                                || (passwordService != null && passwordService.matches(password, user.getPassword())));
                if (found.isPresent()) break;
            }
        }

        if (found.isEmpty()) {
            if (role == UserRole.CASTING && RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                PortalBridgeService.TeamMemberLoginResult teamResult =
                        portalBridgeService.authenticateCastingTeamMember(email, password);
                if (teamResult != null) {
                    if (!teamResult.authenticated()) {
                        return error(teamResult.errorStatus(), teamResult.errorMessage());
                    }
                    portalBridgeService.establishUnifiedSessionFromTeamMember(
                            attrs.getRequest(), teamResult.company(), teamResult.member());
                    return ResponseEntity.ok(new AuthResponse(
                            true,
                            "Welcome to " + teamResult.company().getCompanyName() + ", " + teamResult.member().getFullName() + "!",
                            teamResult.member().getFullName(),
                            teamResult.member().getEmail(),
                            UserRole.CASTING.name(),
                            teamResult.member().getRoleTitle(),
                            null, null, null, null, null,
                            portalBridgeService.computeCastingCompanyRedirect(teamResult.company())
                    ));
                }
            }
            return error(HttpStatus.UNAUTHORIZED, "Invalid credentials for " + role.getDisplayName() + ".");
        }

        UserAccount user = found.get();
        if (user.isSuspended()) {
            return error(HttpStatus.FORBIDDEN,
                    "Your account has been suspended by Admin. Please contact support.");
        }
        UserRole effectiveRole = user.getRole() != null ? user.getRole() : role;
        VerificationStatus status = user.getVerificationStatus();
        boolean skipPendingApproval = effectiveRole == UserRole.ADMIN
                || effectiveRole == UserRole.PRODUCTION_HOUSE
                || effectiveRole == UserRole.ACTOR
                || effectiveRole == UserRole.INFLUENCER
                || effectiveRole == UserRole.USER;
        if (!skipPendingApproval && status == VerificationStatus.PENDING) {
            return error(HttpStatus.FORBIDDEN,
                    "Your registration is waiting for Admin approval.");
        }
        if (!skipPendingApproval && status == VerificationStatus.REJECTED) {
            String reason = user.getRejectionReason();
            return error(HttpStatus.FORBIDDEN,
                    "Your registration was rejected by Admin"
                            + (reason != null && !reason.isBlank() ? ": " + reason : ".")
                            + " Please contact support for assistance.");
        }

        String redirectUrl = effectiveRole.getDashboardUrl();
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            redirectUrl = portalBridgeService.establishUnifiedSession(attrs.getRequest(), user, password);
        } else {
            sessionAuthService.hashCode();
        }
        String categoryLabel = user.getProfessionalCategory();
        if (effectiveRole == UserRole.VENDOR) {
            Optional<CategoryVendorProfile> catProf = categoryVendorProfileRepository.findByUserAccount(user);
            if (catProf.isPresent()) {
                categoryLabel = catProf.get().getVendorCategory();
            }
            redirectUrl = UserRole.VENDOR.getDashboardUrl();
        }

        if (smsWhatsAppNotificationService != null) {
            smsWhatsAppNotificationService.sendLoginAlert(user);
        }

        return ResponseEntity.ok(new AuthResponse(
                true,
                "Welcome to " + effectiveRole.getDisplayName() + ", " + user.getFullName() + "!",
                user.getFullName(),
                user.getEmail(),
                effectiveRole.name(),
                categoryLabel,
                user.getActingStartAge(),
                user.getDateOfBirth(),
                user.getExperienceCategory(),
                user.getGender(),
                buildPhotoUrl(user.getProfilePhotoFileName()),
                redirectUrl
        ));
    }

    private void sendSignupWelcomeAlert(UserAccount saved, UserRole role) {
        if (smsWhatsAppNotificationService == null || saved == null || saved.getPhone() == null || saved.getPhone().isBlank()) {
            return;
        }
        String roleLabel = role != null ? role.getDisplayName() : "Account";
        smsWhatsAppNotificationService.dispatchAsync(
                saved.getPhone(),
                "Welcome to Entertainment World, " + saved.getFullName() + "! Your " + roleLabel + " registration (" + saved.getEmail() + ") is submitted."
        );
    }

    private ResponseEntity<AuthResponse> validateBaseCredentials(
            String fullName, String email, String password, UserRole role) {
        if (fullName.isEmpty() || email.isEmpty() || password.isEmpty()) {
            return error(HttpStatus.BAD_REQUEST, "All required fields must be filled in.");
        }
        if (!EMAIL_PATTERN.matcher(email).matches()) {
            return error(HttpStatus.BAD_REQUEST, "Please enter a valid email address.");
        }
        if (password.length() < 6) {
            return error(HttpStatus.BAD_REQUEST, "Password must be at least 6 characters.");
        }
        if (userAccountRepository.existsByEmailAndRole(email, role)) {
            return error(HttpStatus.CONFLICT,
                    "An account with this email already exists in " + role.getDisplayName() + ".");
        }
        return null;
    }

    private static String storeFile(MultipartFile file, Path targetDir) throws IOException {
        Files.createDirectories(targetDir);
        String original = file.getOriginalFilename() == null ? "file" : Path.of(file.getOriginalFilename()).getFileName().toString();
        String clean = original.replaceAll("[^a-zA-Z0-9._-]", "_");
        if (clean.length() > 140) {
            clean = clean.substring(clean.length() - 140);
        }
        String safeName = UUID.randomUUID() + "_" + clean;
        Files.copy(file.getInputStream(), targetDir.resolve(safeName), StandardCopyOption.REPLACE_EXISTING);
        return safeName;
    }

    private static String buildPhotoUrl(String fileName) {
        return fileName == null || fileName.isBlank() ? null : "/api/auth/actors/photo/" + fileName;
    }

    private static String trimOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static ResponseEntity<AuthResponse> error(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .body(new AuthResponse(false, message, null, null, null, null, null, null, null, null, null, null));
    }
}
