package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.service.PasswordService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class ProductionHouseVerificationService {

    public static final Path PH_DOCS_DIR = Paths.get("uploads", "ph-verification-docs").toAbsolutePath().normalize();
    public static final long MAX_DOC_BYTES = 10L * 1024L * 1024L; // 10 MB per document
    private static final Set<String> ALLOWED_EXT = Set.of("pdf", "jpg", "jpeg", "png");
    private static final Set<String> ALLOWED_MIME = Set.of("application/pdf", "image/jpeg", "image/png", "image/jpg");
    private static final Set<String> COMPANY_TYPES = Set.of("Private Limited", "LLP", "Partnership", "Proprietorship");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<Map<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {};

    private final ProductionHouseRepository phRepo;
    private final VerificationDocumentRepository docRepo;
    private final ProjectProofRepository proofRepo;
    private final AdminActionLogRepository actionLogRepo;
    private final NotificationRepository notifRepo;
    private final UserAccountRepository userRepo;
    private final VendorNotificationRepository vendorNotifRepo;
    private final SessionAuthService sessionAuthService;
    private final EmailOtpService emailOtpService;
    private final AuditLogService auditLogService;

    @Autowired(required = false)
    private PasswordService passwordService;

    @Autowired(required = false)
    private UserFollowRepository userFollowRepo;

    @Autowired(required = false)
    private NetworkConnectionRepository networkConnectionRepo;

    @Autowired(required = false)
    private in.sp.main.service.FileStorageService fileStorageService;

    @Autowired(required = false)
    private MainProductionHouseService mainPhService;

    public ProductionHouseVerificationService(
            ProductionHouseRepository phRepo,
            VerificationDocumentRepository docRepo,
            ProjectProofRepository proofRepo,
            AdminActionLogRepository actionLogRepo,
            NotificationRepository notifRepo,
            UserAccountRepository userRepo,
            VendorNotificationRepository vendorNotifRepo,
            SessionAuthService sessionAuthService,
            EmailOtpService emailOtpService,
            AuditLogService auditLogService
    ) {
        this.phRepo = phRepo;
        this.docRepo = docRepo;
        this.proofRepo = proofRepo;
        this.actionLogRepo = actionLogRepo;
        this.notifRepo = notifRepo;
        this.userRepo = userRepo;
        this.vendorNotifRepo = vendorNotifRepo;
        this.sessionAuthService = sessionAuthService;
        this.emailOtpService = emailOtpService;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public Map<String, Object> registerProductionHouse(
            Map<String, String> params,
            MultipartFile companyRegCert,
            MultipartFile gstOrPan,
            MultipartFile addressProof,
            MultipartFile associationCard,
            HttpServletRequest request
    ) {
        String companyName = reqStr(params.get("companyName"), "Production house name is required.");
        String companyType = reqStr(params.get("companyType"), "Company type is required.");
        if (COMPANY_TYPES.stream().noneMatch(t -> t.equalsIgnoreCase(companyType))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Company type must be Private Limited, LLP, Partnership, or Proprietorship.");
        }
        Integer yearEstablished = parseYear(params.get("yearEstablished"));
        String address = reqStr(params.get("registeredOfficeAddress"), "Registered office address is required.");
        String city = reqStr(params.get("city"), "City is required.");
        String state = reqStr(params.get("state"), "State is required.");
        String officialEmail = reqStr(params.get("officialEmail"), "Official email is required.").toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(officialEmail).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid official email address.");
        }
        String phone = reqStr(params.get("phoneNumber"), "Phone number is required.");
        String whatsapp = trimOrNull(params.get("whatsappNumber"));
        String contactName = reqStr(params.get("contactPersonName"), "Contact person full name is required.");
        String contactDesig = reqStr(params.get("contactPersonDesignation"), "Contact person designation is required.");
        String contactMobile = reqStr(params.get("contactPersonMobile"), "Contact person mobile number is required.");
        String contactEmail = reqStr(params.get("contactPersonEmail"), "Contact person email is required.").toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(contactEmail).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid contact person email address.");
        }

        String password = params.get("password");
        if (password == null || password.length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 6 characters.");
        }
        boolean termsAccepted = Boolean.parseBoolean(String.valueOf(params.getOrDefault("termsAccepted", "false")));
        boolean noFeeDeclared = Boolean.parseBoolean(String.valueOf(params.getOrDefault("noActorFeeDeclared", "false")));
        if (!termsAccepted) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You must accept the Terms & Conditions.");
        }
        if (!noFeeDeclared) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "You must confirm the declaration that you will not charge actors any fee.");
        }

        if (userRepo.existsByEmailAndRole(officialEmail, UserRole.PRODUCTION_HOUSE)
                || phRepo.existsByOfficialEmailIgnoreCase(officialEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A Production House account with this official email already exists.");
        }

        if (companyRegCert == null || companyRegCert.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Company registration certificate (PDF/JPG/PNG) is required.");
        }
        if (gstOrPan == null || gstOrPan.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "GST certificate or Business PAN (PDF/JPG/PNG) is required.");
        }
        validateDocument(companyRegCert, "Company registration certificate");
        validateDocument(gstOrPan, "GST certificate / Business PAN");
        if (addressProof != null && !addressProof.isEmpty()) validateDocument(addressProof, "Address proof");
        if (associationCard != null && !associationCard.isEmpty()) validateDocument(associationCard, "Association membership card");

        boolean newcomer = Boolean.parseBoolean(String.valueOf(params.getOrDefault("newcomerWithoutPastProjects", "false")));
        List<ProjectProof> parsedProofs = parseProjectProofs(params.get("projectProofsJson"), newcomer,
                params.get("sampleWorkNote"), params.get("sampleWorkLinks"));

        String storedPassword = passwordService != null ? passwordService.hash(password) : password;
        UserAccount user = new UserAccount(truncate(contactName, 255), truncate(officialEmail, 255), storedPassword, UserRole.PRODUCTION_HOUSE);
        user.setOrganizationName(truncate(companyName, 150));
        user.setPhone(truncate(phone, 30));
        user.setCity(truncate(city, 80));
        user.setPortfolioOrBio(truncate(trimOrNull(params.get("description")), 500));
        user.setDocumentType("COMPANY_REG_CERT");
        user.setVerificationStatus(VerificationStatus.PENDING);
        user.setCreatedAt(LocalDateTime.now());
        user = userRepo.save(user);

        ProductionHouse ph = new ProductionHouse();
        ph.setUserAccount(user);
        ph.setCompanyName(truncate(companyName, 200));
        ph.setCompanyType(canonicalCompanyType(companyType));
        ph.setYearEstablished(yearEstablished);
        ph.setRegisteredOfficeAddress(truncate(address, 600));
        ph.setCity(truncate(city, 120));
        ph.setState(truncate(state, 120));
        ph.setOfficialEmail(truncate(officialEmail, 180));
        ph.setPhoneNumber(truncate(phone, 40));
        ph.setWhatsappNumber(truncate(whatsapp != null ? whatsapp : phone, 40));
        ph.setWebsiteUrl(truncate(trimOrNull(params.get("websiteUrl")), 300));
        ph.setInstagramUrl(truncate(trimOrNull(params.get("instagramUrl")), 300));
        ph.setYoutubeUrl(truncate(trimOrNull(params.get("youtubeUrl")), 300));
        ph.setLinkedinUrl(truncate(trimOrNull(params.get("linkedinUrl")), 300));
        ph.setDescription(truncate(trimOrNull(params.get("description")), 2000));
        ph.setContactPersonName(truncate(contactName, 160));
        ph.setContactPersonDesignation(truncate(contactDesig, 120));
        ph.setContactPersonMobile(truncate(contactMobile, 40));
        ph.setContactPersonEmail(truncate(contactEmail, 180));
        ph.setNewcomerWithoutPastProjects(newcomer);
        ph.setSampleWorkNote(truncate(trimOrNull(params.get("sampleWorkNote")), 2000));
        ph.setSampleWorkLinks(truncate(trimOrNull(params.get("sampleWorkLinks")), 1000));
        ph.setTermsAccepted(true);
        ph.setNoActorFeeDeclared(true);
        ph.setVerificationStatus("PENDING");
        ph.setVerifiedBadge(false);
        ph.setSuspended(false);
        ph.setSubmittedAt(LocalDateTime.now());
        ph.setUpdatedAt(LocalDateTime.now());
        ph = phRepo.save(ph);

        saveDocument(ph, "COMPANY_REG_CERT", companyRegCert);
        saveDocument(ph, "GST_OR_PAN", gstOrPan);
        if (addressProof != null && !addressProof.isEmpty()) saveDocument(ph, "ADDRESS_PROOF", addressProof);
        if (associationCard != null && !associationCard.isEmpty()) saveDocument(ph, "ASSOCIATION_CARD", associationCard);

        for (ProjectProof proof : parsedProofs) {
            proof.setProductionHouse(ph);
            proofRepo.save(proof);
        }

        recordActionLog(ph, user, "SUBMITTED", null, "PENDING", "Initial Production House registration submitted.");
        notifyAdminsNewApplication(ph, false);
        notifyProductionHouse(ph, "Application Submitted",
                "Your Production House verification is in progress. You can explore your dashboard while Admin reviews your documents.",
                "PH_VERIFICATION_PENDING", ph.getId());

        if (request != null) {
            sessionAuthService.establishSession(request, user);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("success", true);
        out.put("message", "Registration submitted! Verification is in progress.");
        out.put("redirectTarget", UserRole.PRODUCTION_HOUSE.getDashboardUrl());
        out.put("productionHouse", toSummaryMap(ph));
        return out;
    }

    @Transactional
    public Map<String, Object> resubmitApplication(
            UserAccount user,
            Map<String, String> params,
            MultipartFile companyRegCert,
            MultipartFile gstOrPan,
            MultipartFile addressProof,
            MultipartFile associationCard
    ) {
        ProductionHouse ph = requireForUser(user);
        String prev = ph.getVerificationStatus();
        if (!Set.of("REJECTED", "NEED_MORE_INFO", "PENDING").contains(prev)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Application can only be edited and resubmitted when status is Pending, Rejected, or Need More Info.");
        }

        if (notBlank(params.get("companyName"))) ph.setCompanyName(params.get("companyName").trim());
        if (notBlank(params.get("companyType"))) {
            String ct = params.get("companyType").trim();
            if (COMPANY_TYPES.stream().noneMatch(t -> t.equalsIgnoreCase(ct))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid company type.");
            }
            ph.setCompanyType(canonicalCompanyType(ct));
        }
        if (notBlank(params.get("yearEstablished"))) ph.setYearEstablished(parseYear(params.get("yearEstablished")));
        if (notBlank(params.get("registeredOfficeAddress"))) ph.setRegisteredOfficeAddress(params.get("registeredOfficeAddress").trim());
        if (notBlank(params.get("city"))) ph.setCity(params.get("city").trim());
        if (notBlank(params.get("state"))) ph.setState(params.get("state").trim());
        if (notBlank(params.get("phoneNumber"))) ph.setPhoneNumber(params.get("phoneNumber").trim());
        if (params.containsKey("whatsappNumber")) ph.setWhatsappNumber(trimOrNull(params.get("whatsappNumber")));
        if (params.containsKey("websiteUrl")) ph.setWebsiteUrl(trimOrNull(params.get("websiteUrl")));
        if (params.containsKey("instagramUrl")) ph.setInstagramUrl(trimOrNull(params.get("instagramUrl")));
        if (params.containsKey("youtubeUrl")) ph.setYoutubeUrl(trimOrNull(params.get("youtubeUrl")));
        if (params.containsKey("linkedinUrl")) ph.setLinkedinUrl(trimOrNull(params.get("linkedinUrl")));
        if (params.containsKey("description")) ph.setDescription(trimOrNull(params.get("description")));
        if (notBlank(params.get("contactPersonName"))) ph.setContactPersonName(params.get("contactPersonName").trim());
        if (notBlank(params.get("contactPersonDesignation"))) ph.setContactPersonDesignation(params.get("contactPersonDesignation").trim());
        if (notBlank(params.get("contactPersonMobile"))) ph.setContactPersonMobile(params.get("contactPersonMobile").trim());
        if (notBlank(params.get("contactPersonEmail"))) {
            String ce = params.get("contactPersonEmail").trim().toLowerCase(Locale.ROOT);
            if (!EMAIL_PATTERN.matcher(ce).matches()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid contact person email.");
            }
            ph.setContactPersonEmail(ce);
        }

        if (companyRegCert != null && !companyRegCert.isEmpty()) {
            validateDocument(companyRegCert, "Company registration certificate");
            replaceOrSaveDocument(ph, "COMPANY_REG_CERT", companyRegCert);
        }
        if (gstOrPan != null && !gstOrPan.isEmpty()) {
            validateDocument(gstOrPan, "GST certificate / Business PAN");
            replaceOrSaveDocument(ph, "GST_OR_PAN", gstOrPan);
        }
        if (addressProof != null && !addressProof.isEmpty()) {
            validateDocument(addressProof, "Address proof");
            replaceOrSaveDocument(ph, "ADDRESS_PROOF", addressProof);
        }
        if (associationCard != null && !associationCard.isEmpty()) {
            validateDocument(associationCard, "Association membership card");
            replaceOrSaveDocument(ph, "ASSOCIATION_CARD", associationCard);
        }

        if (params.containsKey("projectProofsJson") || params.containsKey("newcomerWithoutPastProjects")) {
            boolean newcomer = Boolean.parseBoolean(String.valueOf(params.getOrDefault("newcomerWithoutPastProjects",
                    String.valueOf(ph.isNewcomerWithoutPastProjects()))));
            String sampleNote = params.containsKey("sampleWorkNote") ? params.get("sampleWorkNote") : ph.getSampleWorkNote();
            String sampleLinks = params.containsKey("sampleWorkLinks") ? params.get("sampleWorkLinks") : ph.getSampleWorkLinks();
            if (notBlank(params.get("projectProofsJson")) || newcomer) {
                List<ProjectProof> newProofs = parseProjectProofs(params.get("projectProofsJson"), newcomer, sampleNote, sampleLinks);
                proofRepo.deleteByProductionHouseId(ph.getId());
                for (ProjectProof p : newProofs) {
                    p.setProductionHouse(ph);
                    proofRepo.save(p);
                }
            }
            ph.setNewcomerWithoutPastProjects(newcomer);
            ph.setSampleWorkNote(trimOrNull(sampleNote));
            ph.setSampleWorkLinks(trimOrNull(sampleLinks));
        }

        ph.setVerificationStatus("PENDING");
        ph.setVerifiedBadge(false);
        ph.setUpdatedAt(LocalDateTime.now());
        phRepo.save(ph);

        user.setOrganizationName(truncate(ph.getCompanyName(), 150));
        user.setFullName(truncate(ph.getContactPersonName(), 255));
        user.setCity(truncate(ph.getCity(), 80));
        user.setPhone(truncate(ph.getPhoneNumber(), 30));
        user.setPortfolioOrBio(truncate(ph.getDescription(), 500));
        user.setVerificationStatus(VerificationStatus.PENDING);
        user.setRejectionReason(null);
        userRepo.save(user);

        recordActionLog(ph, user, "RESUBMITTED", prev, "PENDING",
                notBlank(params.get("resubmitNote")) ? params.get("resubmitNote").trim() : "Production House updated details and resubmitted.");
        notifyAdminsNewApplication(ph, true);
        notifyProductionHouse(ph, "Application Resubmitted",
                "Your updated Production House verification package has been resubmitted for Admin review.",
                "PH_VERIFICATION_RESUBMITTED", ph.getId());

        return Map.of("success", true, "message", "Application updated and resubmitted for verification.",
                "productionHouse", toDetailMap(ph));
    }

    // ==================== ADMIN QUEUE & DECISIONS ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listApplicationsForAdmin(String status, String city, String dateFrom, String dateTo, String q) {
        LocalDate from = notBlank(dateFrom) ? LocalDate.parse(dateFrom.trim()) : null;
        LocalDate to = notBlank(dateTo) ? LocalDate.parse(dateTo.trim()) : null;
        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        String cityFilter = city == null ? "" : city.trim().toLowerCase(Locale.ROOT);
        String stFilter = status == null ? "ALL" : status.trim().toUpperCase(Locale.ROOT);

        return phRepo.findAllByOrderBySubmittedAtDescIdDesc().stream()
                .filter(ph -> "ALL".equals(stFilter) || stFilter.equalsIgnoreCase(ph.getVerificationStatus()))
                .filter(ph -> cityFilter.isEmpty() || (ph.getCity() != null && ph.getCity().toLowerCase(Locale.ROOT).contains(cityFilter)))
                .filter(ph -> {
                    if (from == null && to == null) return true;
                    LocalDate subDate = ph.getSubmittedAt() != null ? ph.getSubmittedAt().toLocalDate() : LocalDate.now();
                    if (from != null && subDate.isBefore(from)) return false;
                    if (to != null && subDate.isAfter(to)) return false;
                    return true;
                })
                .filter(ph -> needle.isEmpty()
                        || (ph.getCompanyName() != null && ph.getCompanyName().toLowerCase(Locale.ROOT).contains(needle))
                        || (ph.getOfficialEmail() != null && ph.getOfficialEmail().toLowerCase(Locale.ROOT).contains(needle))
                        || (ph.getContactPersonName() != null && ph.getContactPersonName().toLowerCase(Locale.ROOT).contains(needle))
                        || (ph.getCity() != null && ph.getCity().toLowerCase(Locale.ROOT).contains(needle)))
                .map(this::toSummaryMap)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getApplicationDetailForAdmin(Long id) {
        ProductionHouse ph = phRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production House application not found."));
        return toDetailMap(ph);
    }

    @Transactional(readOnly = true)
    public DocumentResource loadDocumentForAdmin(Long phId, Long docId) {
        VerificationDocument doc = docRepo.findByIdAndProductionHouseId(docId, phId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Verification document not found."));
        Path path = PH_DOCS_DIR.resolve(doc.getStoredFileName()).normalize();
        if (!path.startsWith(PH_DOCS_DIR) || !Files.exists(path)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document file missing from secure storage.");
        }
        try {
            return new DocumentResource(doc, new UrlResource(path.toUri()));
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read verification document.");
        }
    }

    public record DocumentResource(VerificationDocument document, Resource resource) {}

    @Transactional
    public Map<String, Object> updateApplicationStatus(UserAccount admin, Long phId, String actionRaw, String noteOrReason) {
        ProductionHouse ph = phRepo.findById(phId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production House not found."));
        String action = actionRaw == null ? "" : actionRaw.trim().toUpperCase(Locale.ROOT);
        String note = noteOrReason == null ? "" : noteOrReason.trim();
        String prevStatus = ph.getVerificationStatus();

        switch (action) {
            case "UNDER_REVIEW" -> {
                ph.setVerificationStatus("UNDER_REVIEW");
                ph.setVerifiedBadge(false);
                if (!note.isBlank()) ph.setAdminNote(note);
            }
            case "APPROVE", "APPROVED" -> {
                ph.setVerificationStatus("APPROVED");
                ph.setVerifiedBadge(true);
                ph.setRejectionReason(null);
                if (!note.isBlank()) ph.setAdminNote(note);
                ph.getUserAccount().setVerificationStatus(VerificationStatus.APPROVED);
                ph.getUserAccount().setRejectionReason(null);
            }
            case "REJECT", "REJECTED" -> {
                if (note.isBlank()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rejection reason is required.");
                }
                ph.setVerificationStatus("REJECTED");
                ph.setVerifiedBadge(false);
                ph.setRejectionReason(note);
                ph.setAdminNote(note);
                ph.getUserAccount().setVerificationStatus(VerificationStatus.REJECTED);
                ph.getUserAccount().setRejectionReason(note);
            }
            case "NEED_MORE_INFO" -> {
                if (note.isBlank()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A note explaining required information is mandatory.");
                }
                ph.setVerificationStatus("NEED_MORE_INFO");
                ph.setVerifiedBadge(false);
                ph.setAdminNote(note);
                ph.getUserAccount().setVerificationStatus(VerificationStatus.PENDING);
            }
            case "SUSPEND", "SUSPENDED" -> {
                ph.setSuspended(true);
                ph.getUserAccount().setSuspended(true);
                if (!note.isBlank()) ph.setAdminNote(note);
            }
            case "REACTIVATE", "REACTIVATED" -> {
                ph.setSuspended(false);
                ph.getUserAccount().setSuspended(false);
                if (!note.isBlank()) ph.setAdminNote(note);
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported admin action: " + actionRaw);
        }

        ph.setReviewedBy(admin.getFullName());
        ph.setReviewedAt(LocalDateTime.now());
        ph.setUpdatedAt(LocalDateTime.now());
        userRepo.save(ph.getUserAccount());
        phRepo.save(ph);

        String logAction = switch (action) {
            case "APPROVE" -> "APPROVED";
            case "REJECT" -> "REJECTED";
            case "SUSPEND" -> "SUSPENDED";
            case "REACTIVATE" -> "REACTIVATED";
            default -> action;
        };
        recordActionLog(ph, admin, logAction, prevStatus, ph.getVerificationStatus(), note);
        auditLogService.record(admin, "PH_" + logAction, "PRODUCTION_HOUSE_VERIFICATION", ph.getId(),
                prevStatus, ph.getVerificationStatus(),
                "Admin " + logAction + " for Production House " + ph.getCompanyName() + (note.isBlank() ? "" : ": " + note));

        notifyDecisionToProductionHouseAndAdmins(ph, admin, logAction, note);

        return toDetailMap(ph);
    }

    @Transactional
    public Map<String, Object> updateProfile(UserAccount user, Map<String, String> params, MultipartFile logoFile) {
        ProductionHouse ph = requireForUser(user);
        if (params != null) {
            if (notBlank(params.get("companyName"))) ph.setCompanyName(params.get("companyName").trim());
            if (notBlank(params.get("city"))) ph.setCity(params.get("city").trim());
            if (notBlank(params.get("state"))) ph.setState(params.get("state").trim());
            if (notBlank(params.get("phoneNumber"))) ph.setPhoneNumber(params.get("phoneNumber").trim());
            if (params.containsKey("whatsappNumber")) ph.setWhatsappNumber(trimOrNull(params.get("whatsappNumber")));
            if (params.containsKey("websiteUrl")) ph.setWebsiteUrl(trimOrNull(params.get("websiteUrl")));
            if (params.containsKey("instagramUrl")) ph.setInstagramUrl(trimOrNull(params.get("instagramUrl")));
            if (params.containsKey("youtubeUrl")) ph.setYoutubeUrl(trimOrNull(params.get("youtubeUrl")));
            if (params.containsKey("linkedinUrl")) ph.setLinkedinUrl(trimOrNull(params.get("linkedinUrl")));
            if (params.containsKey("description")) ph.setDescription(trimOrNull(params.get("description")));
            if (params.containsKey("gstin")) {
                String g = trimOrNull(params.get("gstin"));
                ph.setGstin(g != null ? g.toUpperCase(Locale.ROOT) : null);
            }
            if (params.containsKey("panNumber")) {
                String p = trimOrNull(params.get("panNumber"));
                ph.setPanNumber(p != null ? p.toUpperCase(Locale.ROOT) : null);
            }
            if (notBlank(params.get("contactPersonName"))) ph.setContactPersonName(params.get("contactPersonName").trim());
            if (notBlank(params.get("contactPersonDesignation"))) ph.setContactPersonDesignation(params.get("contactPersonDesignation").trim());
            if (notBlank(params.get("contactPersonMobile"))) ph.setContactPersonMobile(params.get("contactPersonMobile").trim());
            if (notBlank(params.get("contactPersonEmail"))) ph.setContactPersonEmail(params.get("contactPersonEmail").trim());
        }
        if (logoFile != null && !logoFile.isEmpty() && fileStorageService != null) {
            ph.setLogoUrl(fileStorageService.store(logoFile, "logos"));
        } else if (params != null && notBlank(params.get("logoUrl"))) {
            ph.setLogoUrl(trimOrNull(params.get("logoUrl")));
        }
        ph.setUpdatedAt(LocalDateTime.now());
        phRepo.save(ph);
        user.setOrganizationName(ph.getCompanyName());
        user.setCity(ph.getCity());
        user.setPhone(ph.getPhoneNumber());
        user.setFullName(ph.getContactPersonName());
        userRepo.save(user);
        return toDetailMap(ph);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSocialGraph(UserAccount user) {
        ProductionHouse ph = requireForUser(user);
        UserAccount ua = ph.getUserAccount();
        List<UserFollow> rawFollowers = (ua != null && userFollowRepo != null) ? userFollowRepo.findByFollowing(ua) : List.of();
        List<UserFollow> rawFollowing = (ua != null && userFollowRepo != null) ? userFollowRepo.findByFollower(ua) : List.of();
        List<Map<String, Object>> followers = rawFollowers.stream().map(f -> toSafeSocialUser(f.getFollower(), f.getCreatedAt())).toList();
        List<Map<String, Object>> following = rawFollowing.stream().map(f -> toSafeSocialUser(f.getFollowing(), f.getCreatedAt())).toList();
        List<Map<String, Object>> requests = new ArrayList<>();
        if (ua != null && networkConnectionRepo != null) {
            for (NetworkConnection nc : networkConnectionRepo.findByRecipientAndStatusOrderByCreatedAtDesc(ua, "PENDING")) {
                UserAccount reqU = nc.getRequester();
                if (reqU == null || reqU.isSuspended()) continue;
                Map<String, Object> row = new LinkedHashMap<>(toSafeSocialUser(reqU, nc.getCreatedAt()));
                row.put("requestId", nc.getId());
                requests.add(row);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("followersCount", followers.size());
        out.put("followingCount", following.size());
        out.put("requestsCount", requests.size());
        out.put("followers", followers);
        out.put("following", following);
        out.put("incomingRequests", requests);
        return out;
    }

    @Transactional
    public Map<String, Object> respondToFollowRequest(UserAccount user, Long requestId, String actionRaw) {
        ProductionHouse ph = requireForUser(user);
        UserAccount ua = ph.getUserAccount();
        if (ua == null || networkConnectionRepo == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found.");
        }
        NetworkConnection nc = networkConnectionRepo.findById(requestId)
                .filter(c -> c.getRecipient() != null && c.getRecipient().getId().equals(ua.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found."));
        String action = actionRaw == null ? "" : actionRaw.trim().toUpperCase(Locale.ROOT);
        if ("ACCEPT".equals(action)) {
            nc.setStatus("ACCEPTED");
            networkConnectionRepo.save(nc);
            if (userFollowRepo != null && nc.getRequester() != null && userFollowRepo.findByFollowerAndFollowing(nc.getRequester(), ua).isEmpty()) {
                userFollowRepo.save(new UserFollow(nc.getRequester(), ua));
            }
        } else {
            nc.setStatus("DECLINED");
            networkConnectionRepo.save(nc);
        }
        return Map.of("success", true, "status", nc.getStatus());
    }

    @Transactional
    public List<Map<String, Object>> addShowreel(UserAccount user, String title, String category, String description, String videoUrl, MultipartFile videoFile) {
        ProductionHouse ph = requireForUser(user);
        String finalUrl = trimOrNull(videoUrl);
        if (videoFile != null && !videoFile.isEmpty() && fileStorageService != null) {
            finalUrl = fileStorageService.store(videoFile, "reels");
        }
        if (!notBlank(title) || !notBlank(finalUrl)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Title and video file or video URL are required.");
        }
        List<Map<String, Object>> list = new ArrayList<>(parseShowreels(ph.getShowreelVideosJson()));
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("title", title.trim());
        item.put("category", notBlank(category) ? category.trim() : "Movie Teaser");
        item.put("description", trimOrNull(description));
        item.put("videoUrl", finalUrl);
        item.put("createdAt", LocalDateTime.now().toString());
        list.add(0, item);
        try { ph.setShowreelVideosJson(JSON.writeValueAsString(list)); } catch (Exception ex) { throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save reel."); }
        ph.setUpdatedAt(LocalDateTime.now());
        phRepo.save(ph);
        return list;
    }

    @Transactional
    public List<Map<String, Object>> deleteShowreel(UserAccount user, int index) {
        ProductionHouse ph = requireForUser(user);
        List<Map<String, Object>> list = new ArrayList<>(parseShowreels(ph.getShowreelVideosJson()));
        if (index < 0 || index >= list.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Reel not found.");
        }
        list.remove(index);
        try { ph.setShowreelVideosJson(JSON.writeValueAsString(list)); } catch (Exception ex) { throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to update reels."); }
        ph.setUpdatedAt(LocalDateTime.now());
        phRepo.save(ph);
        return list;
    }

    private Map<String, Object> toSafeSocialUser(UserAccount u, LocalDateTime at) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", u.getId());
        m.put("name", notBlank(u.getOrganizationName()) ? u.getOrganizationName() : u.getFullName());
        m.put("role", u.getRole() != null ? u.getRole().getDisplayName() : "Member");
        m.put("city", u.getCity());
        m.put("at", at != null ? at.toString() : "");
        return m;
    }

    private List<Map<String, Object>> parseShowreels(String json) {
        if (!notBlank(json)) return List.of();
        try { return JSON.readValue(json, LIST_MAP_TYPE); } catch (Exception ignored) { return List.of(); }
    }

    public ProductionHouse requireForUser(UserAccount user) {
        if (user != null && user.getRole() == UserRole.ADMIN && mainPhService != null) {
            return mainPhService.ensureMainProductionHouse(user);
        }
        return phRepo.findByUserAccountId(user.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production House profile not found."));
    }

    public ProductionHouse requireApprovedProductionHouse(UserAccount user) {
        ProductionHouse ph = requireForUser(user);
        if (ph.isSuspended() || user.isSuspended()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your Production House account is suspended by Admin.");
        }
        if (!"APPROVED".equalsIgnoreCase(ph.getVerificationStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only Admin-approved Production Houses can perform this action. Current status: " + ph.getVerificationStatus());
        }
        return ph;
    }

    // ==================== MAPPERS & HELPERS ====================

    public Map<String, Object> toSummaryMap(ProductionHouse ph) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", ph.getId());
        m.put("userAccountId", ph.getUserAccount() != null ? ph.getUserAccount().getId() : null);
        m.put("companyName", ph.getCompanyName());
        m.put("companyType", ph.getCompanyType());
        m.put("yearEstablished", ph.getYearEstablished());
        m.put("city", ph.getCity());
        m.put("state", ph.getState());
        m.put("officialEmail", ph.getOfficialEmail());
        m.put("phoneNumber", ph.getPhoneNumber());
        m.put("whatsappNumber", ph.getWhatsappNumber());
        m.put("contactPersonName", ph.getContactPersonName());
        m.put("contactPersonDesignation", ph.getContactPersonDesignation());
        m.put("contactPersonMobile", ph.getContactPersonMobile());
        m.put("contactPersonEmail", ph.getContactPersonEmail());
        m.put("verificationStatus", ph.getVerificationStatus());
        m.put("approved", "APPROVED".equalsIgnoreCase(ph.getVerificationStatus()) && !ph.isSuspended());
        m.put("verifiedBadge", ph.isVerifiedBadge());
        m.put("suspended", ph.isSuspended());
        m.put("mainProductionHouse", ph.isMainProductionHouse());
        m.put("adminNote", ph.getAdminNote());
        m.put("rejectionReason", ph.getRejectionReason());
        m.put("reviewedBy", ph.getReviewedBy());
        m.put("reviewedAt", ph.getReviewedAt() != null ? ph.getReviewedAt().toString() : null);
        m.put("submittedAt", ph.getSubmittedAt() != null ? ph.getSubmittedAt().toString() : null);
        m.put("submittedDate", ph.getSubmittedAt() != null ? ph.getSubmittedAt().toLocalDate().toString() : "");
        m.put("logoUrl", ph.getLogoUrl());
        m.put("websiteUrl", ph.getWebsiteUrl());
        m.put("instagramUrl", ph.getInstagramUrl());
        m.put("youtubeUrl", ph.getYoutubeUrl());
        m.put("linkedinUrl", ph.getLinkedinUrl());
        m.put("description", ph.getDescription());
        UserAccount ua = ph.getUserAccount();
        long followersCnt = (ua != null && userFollowRepo != null) ? userFollowRepo.countByFollowing(ua) : 0L;
        long followingCnt = (ua != null && userFollowRepo != null) ? userFollowRepo.countByFollower(ua) : 0L;
        long reqsCnt = (ua != null && networkConnectionRepo != null) ? networkConnectionRepo.findByRecipientAndStatusOrderByCreatedAtDesc(ua, "PENDING").size() : 0L;
        m.put("followersCount", followersCnt);
        m.put("followingCount", followingCnt);
        m.put("followRequestsCount", reqsCnt);
        List<Map<String, Object>> showreels = parseShowreels(ph.getShowreelVideosJson());
        m.put("showreels", showreels);
        m.put("showreelsCount", showreels.size());
        m.put("documents", docRepo.findByProductionHouseIdOrderByIdAsc(ph.getId()).stream().map(d -> {
            Map<String, Object> dm = new LinkedHashMap<>();
            dm.put("id", d.getId());
            dm.put("documentType", d.getDocumentType());
            dm.put("originalFileName", d.getOriginalFileName());
            dm.put("contentType", d.getContentType());
            dm.put("fileSizeBytes", d.getFileSizeBytes());
            dm.put("adminUrl", "/api/admin/production-houses/" + ph.getId() + "/documents/" + d.getId());
            dm.put("uploadedAt", d.getUploadedAt() != null ? d.getUploadedAt().toString() : null);
            return dm;
        }).toList());
        return m;
    }

    public Map<String, Object> toDetailMap(ProductionHouse ph) {
        Map<String, Object> m = toSummaryMap(ph);
        m.put("registeredOfficeAddress", ph.getRegisteredOfficeAddress());
        m.put("websiteUrl", ph.getWebsiteUrl());
        m.put("instagramUrl", ph.getInstagramUrl());
        m.put("youtubeUrl", ph.getYoutubeUrl());
        m.put("linkedinUrl", ph.getLinkedinUrl());
        m.put("description", ph.getDescription());
        m.put("logoUrl", ph.getLogoUrl());
        m.put("gstin", ph.getGstin());
        m.put("panNumber", ph.getPanNumber());
        m.put("newcomerWithoutPastProjects", ph.isNewcomerWithoutPastProjects());
        m.put("sampleWorkNote", ph.getSampleWorkNote());
        m.put("sampleWorkLinks", ph.getSampleWorkLinks());
        m.put("noActorFeeDeclared", ph.isNoActorFeeDeclared());
        m.put("projectProofs", proofRepo.findByProductionHouseIdOrderByIdAsc(ph.getId()).stream().map(p -> {
            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("id", p.getId());
            pm.put("projectName", p.getProjectName());
            pm.put("projectType", p.getProjectType());
            pm.put("releaseYear", p.getReleaseYear());
            pm.put("roleDescription", p.getRoleDescription());
            pm.put("projectLink", p.getProjectLink());
            pm.put("posterOrImdbLink", p.getPosterOrImdbLink());
            return pm;
        }).toList());
        m.put("actionLogs", actionLogRepo.findByProductionHouseIdOrderByActionAtDescIdDesc(ph.getId()).stream().map(l -> {
            Map<String, Object> lm = new LinkedHashMap<>();
            lm.put("id", l.getId());
            lm.put("adminName", l.getAdminName());
            lm.put("adminEmail", l.getAdminEmail());
            lm.put("action", l.getAction());
            lm.put("previousStatus", l.getPreviousStatus());
            lm.put("newStatus", l.getNewStatus());
            lm.put("noteOrReason", l.getNoteOrReason());
            lm.put("actionAt", l.getActionAt() != null ? l.getActionAt().toString() : null);
            return lm;
        }).toList());
        return m;
    }

    private void validateDocument(MultipartFile file, String label) {
        if (file.getSize() > MAX_DOC_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    label + " exceeds maximum allowed size of 10 MB.");
        }
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        String ext = "";
        int idx = original.lastIndexOf('.');
        if (idx >= 0) ext = original.substring(idx + 1).toLowerCase(Locale.ROOT);
        String mime = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXT.contains(ext) && !ALLOWED_MIME.contains(mime)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    label + " must be a PDF, JPG, or PNG file.");
        }
    }

    private void saveDocument(ProductionHouse ph, String docType, MultipartFile file) {
        try {
            Files.createDirectories(PH_DOCS_DIR);
            String original = file.getOriginalFilename() == null ? "doc" : Path.of(file.getOriginalFilename()).getFileName().toString();
            String cleanOriginal = truncate(original, 200);
            String cleanSafe = cleanOriginal.replaceAll("[^a-zA-Z0-9._-]", "_");
            if (cleanSafe.length() > 140) cleanSafe = cleanSafe.substring(cleanSafe.length() - 140);
            String safeName = UUID.randomUUID() + "_" + cleanSafe;
            Path target = PH_DOCS_DIR.resolve(safeName).normalize();
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);

            VerificationDocument vd = new VerificationDocument();
            vd.setProductionHouse(ph);
            vd.setDocumentType(docType);
            vd.setOriginalFileName(cleanOriginal);
            vd.setStoredFileName(safeName);
            vd.setContentType(file.getContentType() != null ? file.getContentType() : "application/octet-stream");
            vd.setFileSizeBytes(file.getSize());
            vd.setUploadedAt(LocalDateTime.now());
            docRepo.save(vd);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store verification document securely.");
        }
    }

    private void replaceOrSaveDocument(ProductionHouse ph, String docType, MultipartFile file) {
        docRepo.findFirstByProductionHouseIdAndDocumentType(ph.getId(), docType).ifPresent(docRepo::delete);
        saveDocument(ph, docType, file);
    }

    private List<ProjectProof> parseProjectProofs(String jsonRaw, boolean newcomer, String sampleNote, String sampleLinks) {
        List<ProjectProof> out = new ArrayList<>();
        if (notBlank(jsonRaw)) {
            try {
                List<Map<String, Object>> items = JSON.readValue(jsonRaw, LIST_MAP_TYPE);
                for (Map<String, Object> item : items) {
                    String name = trimOrNull(item.get("projectName") == null ? null : String.valueOf(item.get("projectName")));
                    String link = trimOrNull(item.get("projectLink") == null ? null : String.valueOf(item.get("projectLink")));
                    if (name == null && link == null) continue;
                    if (name == null || link == null) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each past project requires both Project Name and Link.");
                    }
                    ProjectProof p = new ProjectProof();
                    p.setProjectName(truncate(name, 200));
                    p.setProjectType(truncate(notBlank(strObj(item.get("projectType"))) ? strObj(item.get("projectType")).trim() : "Film", 60));
                    Integer yr = parseYear(strObj(item.get("releaseYear")));
                    p.setReleaseYear(yr != null ? yr : LocalDate.now().getYear());
                    p.setRoleDescription(truncate(notBlank(strObj(item.get("roleDescription"))) ? strObj(item.get("roleDescription")).trim() : "Producer", 120));
                    p.setProjectLink(truncate(link, 500));
                    p.setPosterOrImdbLink(truncate(trimOrNull(strObj(item.get("posterOrImdbLink"))), 500));
                    out.add(p);
                }
            } catch (ResponseStatusException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid past projects format.");
            }
        }
        if (!newcomer && out.size() < 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Please provide 2 to 3 past project links, or select 'New company without past projects' and provide a sample work note/links.");
        }
        if (out.size() > 3) {
            out = out.subList(0, 3);
        }
        if (newcomer && out.isEmpty() && !notBlank(sampleNote) && !notBlank(sampleLinks)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "For new production houses, please enter a short note or sample work links.");
        }
        return out;
    }

    private void recordActionLog(ProductionHouse ph, UserAccount actor, String action, String prev, String next, String note) {
        AdminActionLog log = new AdminActionLog();
        log.setProductionHouse(ph);
        log.setAdminUserId(actor != null ? actor.getId() : null);
        log.setAdminName(actor != null ? actor.getFullName() : "System");
        log.setAdminEmail(actor != null ? actor.getEmail() : "system@entertainmentworld.com");
        log.setAction(action);
        log.setPreviousStatus(prev);
        log.setNewStatus(next);
        log.setNoteOrReason(trimOrNull(note));
        log.setActionAt(LocalDateTime.now());
        actionLogRepo.save(log);
    }

    private void notifyAdminsNewApplication(ProductionHouse ph, boolean resubmitted) {
        String title = resubmitted ? "Production House Application Resubmitted" : "New Production House Application";
        String msg = ph.getCompanyName() + " (" + ph.getCity() + ", " + ph.getState() + ") "
                + (resubmitted ? "resubmitted verification documents." : "submitted a Production House verification request.");
        List<UserAccount> admins = userRepo.findByRoleInOrderByIdDesc(List.of(UserRole.ADMIN));
        for (UserAccount admin : admins) {
            vendorNotifRepo.save(new VendorNotification(admin, title, msg, "PH_ADMIN_REVIEW", ph.getId()));
            Notification n = new Notification();
            n.setRecipientUserId(admin.getId());
            n.setProductionHouseId(null);
            n.setRecipientRole("ADMIN");
            n.setTitle(title);
            n.setMessage(msg);
            n.setType("PH_ADMIN_REVIEW");
            n.setReferenceId(ph.getId());
            notifRepo.save(n);
            emailOtpService.sendGenericEmailAsync(admin.getEmail(),
                    "Entertainment World — " + title,
                    "<p>" + msg + "</p><p>Review it in Super Admin → Production House Applications.</p>",
                    msg);
        }
    }

    private void notifyDecisionToProductionHouseAndAdmins(ProductionHouse ph, UserAccount admin, String action, String note) {
        String title = switch (action) {
            case "APPROVED" -> "Production House Approved & Verified";
            case "REJECTED" -> "Production House Verification Rejected";
            case "NEED_MORE_INFO" -> "More Info Required for Production House Verification";
            case "UNDER_REVIEW" -> "Production House Application Under Review";
            case "SUSPENDED" -> "Production House Account Suspended";
            case "REACTIVATED" -> "Production House Account Reactivated";
            default -> "Production House Verification Update";
        };
        String msg = switch (action) {
            case "APPROVED" -> "Congratulations! " + ph.getCompanyName() + " is now Approved & Verified. Face Request and Fundraising tools are unlocked.";
            case "REJECTED" -> "Your application was rejected. Reason: " + note + ". You can edit and resubmit from your dashboard.";
            case "NEED_MORE_INFO" -> "Admin requested additional information: " + note + ". Please update your details and resubmit.";
            case "UNDER_REVIEW" -> "An Admin is actively reviewing your Production House verification documents.";
            case "SUSPENDED" -> "Your Production House account was suspended by Admin." + (note.isBlank() ? "" : " Note: " + note);
            case "REACTIVATED" -> "Your Production House account has been reactivated by Admin.";
            default -> "Your verification status changed to " + ph.getVerificationStatus() + ".";
        };
        notifyProductionHouse(ph, title, msg, "PH_STATUS_" + action, ph.getId());
        emailOtpService.sendGenericEmailAsync(ph.getOfficialEmail(), "Entertainment World — " + title, "<p>" + msg + "</p>", msg);

        String adminMsg = admin.getFullName() + " marked " + ph.getCompanyName() + " as " + ph.getVerificationStatus()
                + (note.isBlank() ? "" : " (" + note + ")");
        List<UserAccount> admins = userRepo.findByRoleInOrderByIdDesc(List.of(UserRole.ADMIN));
        for (UserAccount adm : admins) {
            Notification an = new Notification();
            an.setRecipientUserId(adm.getId());
            an.setProductionHouseId(null);
            an.setRecipientRole("ADMIN");
            an.setTitle("PH Decision Recorded: " + ph.getVerificationStatus());
            an.setMessage(adminMsg);
            an.setType("PH_STATUS_" + action);
            an.setReferenceId(ph.getId());
            notifRepo.save(an);
            emailOtpService.sendGenericEmailAsync(adm.getEmail(),
                    "Entertainment World — Production House Status: " + ph.getVerificationStatus(),
                    "<p>" + adminMsg + "</p>", adminMsg);
        }
    }

    public void notifyProductionHouse(ProductionHouse ph, String title, String msg, String type, Long refId) {
        Notification n = new Notification();
        n.setRecipientUserId(ph.getUserAccount() != null ? ph.getUserAccount().getId() : null);
        n.setProductionHouseId(ph.getId());
        n.setRecipientRole("PRODUCTION_HOUSE");
        n.setTitle(title.length() > 175 ? title.substring(0, 175) : title);
        n.setMessage(msg.length() > 990 ? msg.substring(0, 990) : msg);
        n.setType(type);
        n.setReferenceId(refId);
        n.setCreatedAt(LocalDateTime.now());
        notifRepo.save(n);
    }

    public void notifyAdmins(String title, String msg, String type, Long refId) {
        List<UserAccount> admins = userRepo.findByRoleInOrderByIdDesc(List.of(UserRole.ADMIN));
        String safeTitle = title != null && title.length() > 175 ? title.substring(0, 175) : (title == null ? "Platform Update" : title);
        String safeMsg = msg != null && msg.length() > 990 ? msg.substring(0, 990) : (msg == null ? "" : msg);
        for (UserAccount adm : admins) {
            Notification an = new Notification();
            an.setRecipientUserId(adm.getId());
            an.setProductionHouseId(null);
            an.setRecipientRole("ADMIN");
            an.setTitle(safeTitle);
            an.setMessage(safeMsg);
            an.setType(type != null ? type : "SYSTEM");
            an.setReferenceId(refId);
            an.setCreatedAt(LocalDateTime.now());
            notifRepo.save(an);
            emailOtpService.sendGenericEmailAsync(adm.getEmail(), "Entertainment World — " + safeTitle, "<p>" + safeMsg + "</p>", safeMsg);
        }
    }

    private static String reqStr(String v, String err) {
        if (v == null || v.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, err);
        return v.trim();
    }

    private static String trimOrNull(String v) {
        return v == null || v.isBlank() ? null : v.trim();
    }

    private static String truncate(String v, int maxLen) {
        if (v == null) return null;
        String trimmed = v.trim();
        return trimmed.length() <= maxLen ? trimmed : trimmed.substring(0, maxLen);
    }

    private static boolean notBlank(String v) {
        return v != null && !v.isBlank();
    }

    private static String strObj(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private static String canonicalCompanyType(String raw) {
        return COMPANY_TYPES.stream().filter(t -> t.equalsIgnoreCase(raw.trim())).findFirst().orElse("Private Limited");
    }

    private static Integer parseYear(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            int y = Integer.parseInt(raw.trim());
            int max = LocalDate.now().getYear() + 1;
            if (y < 1900 || y > max) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Year established must be between 1900 and " + max + ".");
            }
            return y;
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid year.");
        }
    }
}
