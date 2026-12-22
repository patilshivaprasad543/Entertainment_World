package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.util.DateRangeHelper;
import com.example.demo.util.DateRangeHelper.DateRange;
import com.example.demo.util.SimplePdfGenerator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
import java.time.YearMonth;
import java.util.*;

@Service
public class CategoryVendorService {

    public static final Path CAT_LOGO_DIR = Paths.get("uploads", "category-vendor-logos").toAbsolutePath().normalize();
    public static final Path CAT_DOC_DIR = Paths.get("uploads", "category-vendor-docs").toAbsolutePath().normalize();
    public static final Path CAT_SERVICE_MEDIA_DIR = Paths.get("uploads", "category-vendor-media").toAbsolutePath().normalize();

    public static final Set<String> ALLOWED_CATEGORIES = Set.of(
            "Venue & Studio Services",
            "Production & Camera Services",
            "Video Editing & Post-Production",
            "Audio & Music Production",
            "Lighting & Equipment Rental",
            "Art, Set, Costume & Makeup",
            "Event & Logistics Services",
            "Marketing & Promotion Services",
            "Other Entertainment Services"
    );

    private final UserAccountRepository userAccountRepository;
    private final CategoryVendorProfileRepository profileRepository;
    private final CategoryVendorServiceItemRepository serviceRepository;
    private final CategoryVendorBookingRepository bookingRepository;
    private final CategoryVendorAvailabilityRepository availabilityRepository;
    private final CategoryVendorProjectRepository projectRepository;
    private final CategoryVendorQuotationRepository quotationRepository;
    private final CategoryVendorInvoiceRepository invoiceRepository;
    private final CategoryVendorDocumentRepository documentRepository;
    private final CategoryVendorTeamMemberRepository teamRepository;
    private final CategoryVendorClientRepository clientRepository;
    private final VendorNotificationRepository notificationRepository;
    private final SubscriptionService subscriptionService;
    private final EventRepository eventRepository;
    private final EventExpenseRepository expenseRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final BookingReviewRepository reviewRepository;
    private final AuditLogService auditLogService;
    private final PlatformPaymentService platformPaymentService;
    private final PlatformPaymentRecordRepository platformPaymentRepository;
    private final EmailOtpService emailOtpService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private VendorEnhancementService vendorEnhancementService;

    public CategoryVendorService(
            UserAccountRepository userAccountRepository,
            CategoryVendorProfileRepository profileRepository,
            CategoryVendorServiceItemRepository serviceRepository,
            CategoryVendorBookingRepository bookingRepository,
            CategoryVendorAvailabilityRepository availabilityRepository,
            CategoryVendorProjectRepository projectRepository,
            CategoryVendorQuotationRepository quotationRepository,
            CategoryVendorInvoiceRepository invoiceRepository,
            CategoryVendorDocumentRepository documentRepository,
            CategoryVendorTeamMemberRepository teamRepository,
            CategoryVendorClientRepository clientRepository,
            VendorNotificationRepository notificationRepository,
            SubscriptionService subscriptionService,
            EventRepository eventRepository,
            EventExpenseRepository expenseRepository,
            ChatMessageRepository chatMessageRepository,
            BookingReviewRepository reviewRepository,
            AuditLogService auditLogService,
            PlatformPaymentService platformPaymentService,
            PlatformPaymentRecordRepository platformPaymentRepository,
            EmailOtpService emailOtpService
    ) {
        this.userAccountRepository = userAccountRepository;
        this.profileRepository = profileRepository;
        this.serviceRepository = serviceRepository;
        this.bookingRepository = bookingRepository;
        this.availabilityRepository = availabilityRepository;
        this.projectRepository = projectRepository;
        this.quotationRepository = quotationRepository;
        this.invoiceRepository = invoiceRepository;
        this.documentRepository = documentRepository;
        this.teamRepository = teamRepository;
        this.clientRepository = clientRepository;
        this.notificationRepository = notificationRepository;
        this.subscriptionService = subscriptionService;
        this.eventRepository = eventRepository;
        this.expenseRepository = expenseRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.reviewRepository = reviewRepository;
        this.auditLogService = auditLogService;
        this.platformPaymentService = platformPaymentService;
        this.platformPaymentRepository = platformPaymentRepository;
        this.emailOtpService = emailOtpService;
    }

    @Transactional
    public Map<String, Object> registerCategoryVendor(
            String vendorCategory, String businessName, String contactPerson, String emailRaw,
            String phone, String password, String confirmPassword, String country, String state,
            String city, String areaLocality, String address, String pincode, String mapLink,
            String aboutBusiness, String categoryDetailsJson, MultipartFile logoFile
    ) {
        return registerCategoryVendor(
                vendorCategory, businessName, contactPerson, emailRaw, phone, password, confirmPassword,
                country, state, city, areaLocality, address, pincode, mapLink, aboutBusiness, categoryDetailsJson, logoFile, null
        );
    }

    @Transactional
    public Map<String, Object> registerCategoryVendor(
            String vendorCategory, String businessName, String contactPerson, String emailRaw,
            String phone, String password, String confirmPassword, String country, String state,
            String city, String areaLocality, String address, String pincode, String mapLink,
            String aboutBusiness, String categoryDetailsJson, MultipartFile logoFile, String referralCodeRaw
    ) {
        if (!isNotBlank(vendorCategory) || !ALLOWED_CATEGORIES.contains(vendorCategory.trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a valid new vendor category.");
        }
        if (!isNotBlank(businessName) || !isNotBlank(contactPerson) || !isNotBlank(emailRaw) || !isNotBlank(phone)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Business Name, Contact Person, Email, and Mobile Number are required.");
        }
        String email = emailRaw.trim().toLowerCase();
        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please enter a valid email address.");
        }
        if (password == null || password.length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 6 characters.");
        }
        if (!password.equals(confirmPassword)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password and Confirm Password do not match.");
        }
        if (!isNotBlank(country) || !isNotBlank(state) || !isNotBlank(city) || !isNotBlank(areaLocality) || !isNotBlank(address) || !isNotBlank(pincode)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "All address fields are required.");
        }
        String normalizedPhone = phone.trim();
        String normalizedPincode = pincode.trim();
        if (normalizedPhone.length() > 30) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Mobile Number cannot exceed 30 characters.");
        }
        if (normalizedPincode.length() > 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PIN Code cannot exceed 20 characters.");
        }
        String normalizedMapLink = mapLink == null ? "" : mapLink.trim();
        if (!normalizedMapLink.isEmpty() && !normalizedMapLink.matches("^(?i)https?://.+")) {
            if (normalizedMapLink.matches("^(?i)(www\\.|maps\\.|goo\\.gl/|maps\\.app\\.goo\\.gl/).+")) {
                normalizedMapLink = "https://" + normalizedMapLink;
            }
        }
        if (!isNotBlank(normalizedMapLink) || !normalizedMapLink.matches("^(?i)https?://.+")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid Google Maps Location URL (starting with https:// or http://) is required.");
        }
        if (!isNotBlank(aboutBusiness)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "About Business is required.");
        }
        if (userAccountRepository.existsByEmailAndRole(email, UserRole.VENDOR)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists in Vendors.");
        }
        UserAccount referrer = PortalBridgeService.resolveValidReferrer(referralCodeRaw, userAccountRepository);

        emailOtpService.consumeVerifiedEmailOtp(email, UserRole.VENDOR);

        UserAccount account = new UserAccount(contactPerson.trim(), email, password, UserRole.VENDOR);
        account.setOrganizationName(truncate(businessName.trim(), 150));
        account.setPhone(normalizedPhone);
        account.setCity(truncate(city.trim(), 80));
        account.setPortfolioOrBio(truncate(aboutBusiness.trim(), 480));
        account.setEmailVerified(true);
        account.setEmailVerifiedAt(LocalDateTime.now());
        account.setCreatedAt(LocalDateTime.now());
        account.setVerificationStatus(VerificationStatus.PENDING);
        UserAccount savedAccount = userAccountRepository.save(account);
        PortalBridgeService.applyValidatedReferral(savedAccount, referrer, userAccountRepository, notificationRepository);
        emailOtpService.notifyAdminsOfNewRegistration(savedAccount);

        CategoryVendorProfile profile = new CategoryVendorProfile();
        profile.setUserAccount(savedAccount);
        profile.setVendorCategory(vendorCategory.trim());
        profile.setBusinessName(truncate(businessName.trim(), 150));
        profile.setContactPerson(truncate(contactPerson.trim(), 120));
        profile.setEmail(email);
        profile.setPhone(normalizedPhone);
        profile.setCountry(truncate(country.trim(), 80));
        profile.setState(truncate(state.trim(), 80));
        profile.setCity(truncate(city.trim(), 80));
        profile.setAreaLocality(truncate(areaLocality.trim(), 120));
        profile.setAddress(truncate(address.trim(), 500));
        profile.setPincode(normalizedPincode);
        profile.setMapLink(truncate(normalizedMapLink, 500));
        profile.setAboutBusiness(truncate(aboutBusiness.trim(), 2000));
        profile.setCategoryDetailsJson(isNotBlank(categoryDetailsJson) ? categoryDetailsJson : "{}");
        profile.setCreatedAt(LocalDateTime.now());
        profile.setUpdatedAt(LocalDateTime.now());

        if (logoFile != null && !logoFile.isEmpty()) {
            try {
                profile.setLogoFileName(storeFile(logoFile, CAT_LOGO_DIR));
            } catch (IOException ex) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save business logo.");
            }
        }

        CategoryVendorProfile savedProfile = profileRepository.save(profile);
        subscriptionService.ensureActiveOrDefaultFree(savedAccount);

        return Map.of(
                "success", true,
                "message", "Registered successfully under " + savedProfile.getVendorCategory() + "!",
                "email", savedAccount.getEmail(),
                "vendorCategory", savedProfile.getVendorCategory(),
                "redirectUrl", "/dashboards/service-vendor.html"
        );
    }

    @Transactional
    public CategoryVendorProfile requireCategoryProfile(UserAccount vendor) {
        if (vendor == null || vendor.getRole() != UserRole.VENDOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Vendor account required.");
        }
        return profileRepository.findByUserAccount(vendor).orElseGet(() -> {
            CategoryVendorProfile p = new CategoryVendorProfile();
            p.setUserAccount(vendor);
            p.setVendorCategory("EVENT_PRODUCTION");
            p.setBusinessName(isNotBlank(vendor.getFullName()) ? truncate(vendor.getFullName().trim(), 150) : "Vendor Studio");
            p.setContactPerson(isNotBlank(vendor.getFullName()) ? truncate(vendor.getFullName().trim(), 120) : "Vendor");
            p.setEmail(vendor.getEmail() != null ? vendor.getEmail() : "vendor@entertainmentworld.local");
            p.setPhone("0000000000");
            p.setCountry("India");
            p.setState("Telangana");
            p.setCity("Hyderabad");
            p.setAreaLocality("Central");
            p.setAddress("Entertainment World Partner");
            p.setPincode("500001");
            p.setAboutBusiness("Verified Entertainment World Vendor");
            p.setCategoryDetailsJson("{}");
            p.setCreatedAt(LocalDateTime.now());
            p.setUpdatedAt(LocalDateTime.now());
            return profileRepository.save(p);
        });
    }

    // ==================== DASHBOARD OVERVIEW ====================

    @Transactional
    public Map<String, Object> getDashboard(UserAccount vendor, String range) {
        CategoryVendorProfile profile = requireCategoryProfile(vendor);
        List<CategoryVendorServiceItem> services = serviceRepository.findByVendorOrderByIdDesc(vendor);
        List<CategoryVendorBooking> bookings = bookingRepository.findByVendorOrderByIdDesc(vendor);
        List<CategoryVendorQuotation> quotations = quotationRepository.findByVendorOrderByIdDesc(vendor);
        List<CategoryVendorProject> projects = projectRepository.findByVendorOrderByIdDesc(vendor);
        List<CategoryVendorInvoice> invoices = invoiceRepository.findByVendorOrderByIdDesc(vendor);
        UserSubscription sub = subscriptionService.ensureActiveOrDefaultFree(vendor);

        long newEnq = bookings.stream().filter(b -> "ENQUIRY".equals(b.getStatus())).count();
        long unreadEnq = bookings.stream().filter(b -> "ENQUIRY".equals(b.getStatus()) || "VIEWED".equals(b.getStatus())).count();
        long pendQuot = quotations.stream().filter(q -> "DRAFT".equals(q.getStatus()) || "SENT".equals(q.getStatus())).count();
        long confirmed = bookings.stream().filter(b -> "CONFIRMED".equals(b.getStatus()) || "IN_PROGRESS".equals(b.getStatus())).count();
        long activeProj = projects.stream().filter(p -> !"COMPLETED".equals(p.getStatus())).count();
        long compProj = projects.stream().filter(p -> "COMPLETED".equals(p.getStatus())).count();

        BigDecimal monthlyRev = invoices.stream()
                .map(i -> i.getPaidAmount() == null ? BigDecimal.ZERO : i.getPaidAmount())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal pendingPay = invoices.stream()
                .filter(i -> !"PAID".equals(i.getPaymentStatus()))
                .map(i -> i.getTotalAmount().subtract(i.getPaidAmount() == null ? BigDecimal.ZERO : i.getPaidAmount()).max(BigDecimal.ZERO))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        double convRate = bookings.isEmpty() ? 0.0 : BigDecimal.valueOf((confirmed * 100.0) / bookings.size())
                .setScale(1, RoundingMode.HALF_UP).doubleValue();

        List<Map<String, Object>> monthlyChart = new ArrayList<>();
        YearMonth now = YearMonth.now();
        for (int i = 5; i >= 0; i--) {
            YearMonth ym = now.minusMonths(i);
            long bCount = bookings.stream().filter(b -> b.getEventDate() != null && YearMonth.from(b.getEventDate()).equals(ym)).count();
            BigDecimal rev = bookings.stream()
                    .filter(b -> b.getEventDate() != null && YearMonth.from(b.getEventDate()).equals(ym)
                            && ("CONFIRMED".equals(b.getStatus()) || "COMPLETED".equals(b.getStatus())))
                    .map(b -> b.getQuotedAmount() == null ? BigDecimal.ZERO : b.getQuotedAmount())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            monthlyChart.add(Map.of("month", ym.toString(), "bookings", bCount, "revenue", rev));
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("profile", toProfileMap(profile, vendor));
        res.put("profileCompletion", computeProfileCompletion(profile));
        res.put("totalServices", services.size());
        res.put("activeServices", services.stream().filter(CategoryVendorServiceItem::isActive).count());
        res.put("newEnquiries", newEnq);
        res.put("unreadEnquiries", unreadEnq);
        res.put("pendingQuotations", pendQuot);
        res.put("confirmedBookings", confirmed);
        res.put("activeProjects", activeProj);
        res.put("completedProjects", compProj);
        res.put("monthlyRevenue", monthlyRev);
        res.put("pendingPayments", pendingPay);
        res.put("conversionRate", convRate);
        res.put("currentPlan", sub != null && sub.getPlan() != null ? sub.getPlan().getPlanName() : "Vendors Basic");
        res.put("monthlyChart", monthlyChart);
        res.put("recentBookings", bookings.stream().limit(6).map(this::toBookingMap).toList());
        res.put("topServices", services.stream().limit(5).map(this::toServiceMap).toList());
        res.put("notifications", notificationRepository.findByRecipientOrderByCreatedAtDesc(vendor).stream().limit(8).map(n -> Map.<String, Object>of(
                "id", n.getId(), "title", n.getTitle(), "message", n.getMessage(), "read", n.isReadFlag(), "createdAt", String.valueOf(n.getCreatedAt())
        )).toList());
        return res;
    }

    // ==================== PROFILE & SETTINGS ====================

    @Transactional
    public Map<String, Object> getProfile(UserAccount vendor) {
        CategoryVendorProfile p = requireCategoryProfile(vendor);
        Map<String, Object> m = toProfileMap(p, vendor);
        m.put("profileCompletion", computeProfileCompletion(p));
        return m;
    }

    @Transactional
    public Map<String, Object> updateProfile(UserAccount vendor, Map<String, Object> body) {
        CategoryVendorProfile p = requireCategoryProfile(vendor);
        if (isNotBlank(str(body.get("businessName")))) p.setBusinessName(str(body.get("businessName")).trim());
        if (isNotBlank(str(body.get("contactPerson")))) p.setContactPerson(str(body.get("contactPerson")).trim());
        if (isNotBlank(str(body.get("phone")))) p.setPhone(str(body.get("phone")).trim());
        if (body.containsKey("alternatePhone")) p.setAlternatePhone(str(body.get("alternatePhone")));
        if (body.containsKey("yearsExperience")) p.setYearsExperience(toInt(body.get("yearsExperience"), 0));
        if (isNotBlank(str(body.get("country")))) p.setCountry(str(body.get("country")).trim());
        if (isNotBlank(str(body.get("state")))) p.setState(str(body.get("state")).trim());
        if (isNotBlank(str(body.get("city")))) p.setCity(str(body.get("city")).trim());
        if (isNotBlank(str(body.get("areaLocality")))) p.setAreaLocality(str(body.get("areaLocality")).trim());
        if (isNotBlank(str(body.get("address")))) p.setAddress(str(body.get("address")).trim());
        if (isNotBlank(str(body.get("pincode")))) p.setPincode(str(body.get("pincode")).trim());
        if (isNotBlank(str(body.get("mapLink")))) p.setMapLink(str(body.get("mapLink")).trim());
        if (isNotBlank(str(body.get("aboutBusiness")))) p.setAboutBusiness(str(body.get("aboutBusiness")).trim());
        if (body.containsKey("websiteUrl")) p.setWebsiteUrl(str(body.get("websiteUrl")));
        if (isNotBlank(str(body.get("vendorCategory"))) && ALLOWED_CATEGORIES.contains(str(body.get("vendorCategory")).trim())) {
            p.setVendorCategory(str(body.get("vendorCategory")).trim());
        }
        if (body.containsKey("socialLinks")) p.setSocialLinks(str(body.get("socialLinks")));
        if (body.containsKey("workingHours")) p.setWorkingHours(str(body.get("workingHours")));
        if (body.containsKey("serviceAreas")) p.setServiceAreas(str(body.get("serviceAreas")));
        if (body.containsKey("languagesSupported")) p.setLanguagesSupported(str(body.get("languagesSupported")));
        if (body.containsKey("categoryDetailsJson")) p.setCategoryDetailsJson(str(body.get("categoryDetailsJson")));
        if (body.containsKey("featuredListing")) p.setFeaturedListing(Boolean.parseBoolean(String.valueOf(body.get("featuredListing"))));
        if (body.containsKey("profileVisible")) p.setProfileVisible(Boolean.parseBoolean(String.valueOf(body.get("profileVisible"))));
        if (body.containsKey("notifyNewEnquiry")) p.setNotifyNewEnquiry(Boolean.parseBoolean(String.valueOf(body.get("notifyNewEnquiry"))));
        if (body.containsKey("notifyMessages")) p.setNotifyMessages(Boolean.parseBoolean(String.valueOf(body.get("notifyMessages"))));
        p.setUpdatedAt(LocalDateTime.now());
        Map<String, Object> m = toProfileMap(profileRepository.save(p), vendor);
        m.put("profileCompletion", computeProfileCompletion(p));
        return m;
    }

    public Map<String, Object> getOrEmptyCategorySelection(UserAccount vendor) {
        return profileRepository.findByUserAccount(vendor)
                .map(p -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("vendorCategory", p.getVendorCategory());
                    m.put("categoryDetailsJson", p.getCategoryDetailsJson() == null ? "{}" : p.getCategoryDetailsJson());
                    m.put("businessName", p.getBusinessName());
                    return m;
                })
                .orElseGet(() -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("vendorCategory", "");
                    m.put("categoryDetailsJson", "{}");
                    m.put("businessName", vendor.getOrganizationName() != null && !vendor.getOrganizationName().isBlank()
                            ? vendor.getOrganizationName() : vendor.getFullName());
                    return m;
                });
    }

    @Transactional
    public Map<String, Object> saveCategorySelection(UserAccount vendor, String vendorCategory, String categoryDetailsJson) {
        if (!isNotBlank(vendorCategory) || !ALLOWED_CATEGORIES.contains(vendorCategory.trim())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a valid vendor category.");
        }
        CategoryVendorProfile p = profileRepository.findByUserAccount(vendor).orElseGet(() -> {
            CategoryVendorProfile created = new CategoryVendorProfile();
            created.setUserAccount(vendor);
            created.setBusinessName(vendor.getOrganizationName() != null && !vendor.getOrganizationName().isBlank()
                    ? vendor.getOrganizationName() : vendor.getFullName());
            created.setContactPerson(vendor.getFullName());
            created.setEmail(vendor.getEmail());
            created.setPhone(vendor.getPhone());
            created.setCity(vendor.getCity());
            created.setProfileVisible(true);
            created.setCreatedAt(LocalDateTime.now());
            return created;
        });
        p.setVendorCategory(vendorCategory.trim());
        p.setCategoryDetailsJson(isNotBlank(categoryDetailsJson) ? categoryDetailsJson : "{}");
        p.setUpdatedAt(LocalDateTime.now());
        CategoryVendorProfile saved = profileRepository.save(p);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("saved", true);
        m.put("vendorCategory", saved.getVendorCategory());
        m.put("categoryDetailsJson", saved.getCategoryDetailsJson());
        m.put("message", "Vendor category and details saved successfully.");
        return m;
    }

    @Transactional
    public Map<String, Object> uploadProfileImage(UserAccount vendor, String kind, MultipartFile file) {
        if (file == null || file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select an image file.");
        CategoryVendorProfile p = requireCategoryProfile(vendor);
        try {
            String stored = storeFile(file, CAT_LOGO_DIR);
            if ("COVER".equalsIgnoreCase(kind)) p.setCoverImageFileName(stored);
            else p.setLogoFileName(stored);
            p.setUpdatedAt(LocalDateTime.now());
            return toProfileMap(profileRepository.save(p), vendor);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save image.");
        }
    }

    @Transactional
    public Map<String, Object> changePassword(UserAccount vendor, String currentPass, String newPass) {
        if (!vendor.getPassword().equals(currentPass)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (newPass == null || newPass.length() < 6) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must be at least 6 characters.");
        }
        vendor.setPassword(newPass);
        userAccountRepository.save(vendor);
        return Map.of("success", true, "message", "Password updated successfully.");
    }

    // ==================== SERVICES ====================

    public List<Map<String, Object>> listServices(UserAccount vendor) {
        requireCategoryProfile(vendor);
        return serviceRepository.findByVendorOrderByIdDesc(vendor).stream().map(this::toServiceMap).toList();
    }

    @Transactional
    public Map<String, Object> saveService(UserAccount vendor, Long id, Map<String, Object> body) {
        CategoryVendorProfile p = requireCategoryProfile(vendor);
        String name = str(body.get("serviceName"));
        if (!isNotBlank(name)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Service Name is required.");

        CategoryVendorServiceItem item = id != null
                ? serviceRepository.findByIdAndVendor(id, vendor).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found."))
                : new CategoryVendorServiceItem();
        item.setVendor(vendor);
        item.setVendorCategory(isNotBlank(str(body.get("vendorCategory"))) ? str(body.get("vendorCategory")).trim() : p.getVendorCategory());
        item.setServiceName(name.trim());
        item.setSubCategory(str(body.get("subCategory")));
        item.setDescription(str(body.get("description")));
        item.setPrice(toDecimal(body.get("price"), BigDecimal.ZERO));
        item.setPricingUnit(isNotBlank(str(body.get("pricingUnit"))) ? str(body.get("pricingUnit")).trim() : "PER_DAY");
        item.setQuantity(toInt(body.get("quantity"), 1));
        item.setLocation(isNotBlank(str(body.get("location"))) ? str(body.get("location")).trim() : p.getCity());
        item.setDetailsJson(str(body.get("detailsJson")));
        item.setPortfolioUrl(str(body.get("portfolioUrl")));
        Object rawInfo = body.get("customerUpdateInfo");
        if (rawInfo instanceof Map<?, ?> infoMap) {
            @SuppressWarnings("unchecked")
            Map<String, Object> castMap = (Map<String, Object>) infoMap;
            item.setCustomerUpdateInfoJson(VendorClientInfoHelper.serializeCustomerInfo(castMap));
        }
        if (item.getCreatedAt() == null) item.setCreatedAt(LocalDateTime.now());
        item.setUpdatedAt(LocalDateTime.now());
        return toServiceMap(serviceRepository.save(item));
    }

    @Transactional
    public Map<String, Object> saveServiceCustomerInfo(UserAccount vendor, Long serviceId, Map<String, Object> body) {
        CategoryVendorServiceItem item = serviceRepository.findByIdAndVendor(serviceId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found."));
        item.setCustomerUpdateInfoJson(VendorClientInfoHelper.serializeCustomerInfo(body));
        item.setUpdatedAt(LocalDateTime.now());
        return toServiceMap(serviceRepository.save(item));
    }

    @Transactional
    public Map<String, Object> uploadServicePhotos(UserAccount vendor, Long serviceId, List<MultipartFile> files) {
        CategoryVendorServiceItem item = serviceRepository.findByIdAndVendor(serviceId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found."));
        if (files == null || files.stream().allMatch(f -> f == null || f.isEmpty())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select at least one service photo.");
        }
        List<String> existing = new ArrayList<>(VendorClientInfoHelper.parseMediaEntries(item.getGalleryPhotosJson()));
        int added = 0;
        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) continue;
            if (existing.size() >= 12) break;
            String ct = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
            String orig = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
            if (!ct.startsWith("image/") && !orig.matches(".*\\.(png|jpe?g|gif|webp|avif|bmp)$")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only image files (JPG, PNG, WEBP, GIF) are allowed.");
            }
            try {
                existing.add(storeFile(file, CAT_SERVICE_MEDIA_DIR));
                added++;
            } catch (IOException ex) {
                throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save service photo.");
            }
        }
        if (added == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No valid photo files uploaded (max 12 per service).");
        }
        item.setGalleryPhotosJson(VendorClientInfoHelper.serializeMediaEntries(existing));
        item.setUpdatedAt(LocalDateTime.now());
        return toServiceMap(serviceRepository.save(item));
    }

    @Transactional
    public Map<String, Object> deleteServicePhoto(UserAccount vendor, Long serviceId, String fileName) {
        CategoryVendorServiceItem item = serviceRepository.findByIdAndVendor(serviceId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found."));
        String clean = Path.of(fileName).getFileName().toString();
        List<String> existing = new ArrayList<>(VendorClientInfoHelper.parseMediaEntries(item.getGalleryPhotosJson()));
        if (!existing.remove(clean)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Service photo not found.");
        }
        item.setGalleryPhotosJson(VendorClientInfoHelper.serializeMediaEntries(existing));
        item.setUpdatedAt(LocalDateTime.now());
        CategoryVendorServiceItem saved = serviceRepository.save(item);
        try {
            Path p = CAT_SERVICE_MEDIA_DIR.resolve(clean).normalize();
            if (p.startsWith(CAT_SERVICE_MEDIA_DIR)) Files.deleteIfExists(p);
        } catch (IOException ignored) {}
        return toServiceMap(saved);
    }

    @Transactional
    public Map<String, Object> uploadServiceVideos(UserAccount vendor, Long serviceId, List<MultipartFile> files, String videoUrlRaw) {
        CategoryVendorServiceItem item = serviceRepository.findByIdAndVendor(serviceId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found."));
        List<String> existing = new ArrayList<>(VendorClientInfoHelper.parseMediaEntries(item.getGalleryVideosJson()));
        int added = 0;
        if (files != null) {
            for (MultipartFile file : files) {
                if (file == null || file.isEmpty()) continue;
                if (existing.size() >= 8) break;
                String ct = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
                String orig = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
                if (!ct.startsWith("video/") && !orig.matches(".*\\.(mp4|webm|mov|ogg|m4v)$")) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only video files (MP4, WebM, MOV, OGG) are allowed.");
                }
                try {
                    existing.add(storeFile(file, CAT_SERVICE_MEDIA_DIR));
                    added++;
                } catch (IOException ex) {
                    throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save service video.");
                }
            }
        }
        if (isNotBlank(videoUrlRaw)) {
            String url = videoUrlRaw.trim();
            if (!url.matches("^(?i)https?://.+")) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Video URL must start with http:// or https://");
            }
            if (!existing.contains(url)) existing.add(url);
            added++;
        }
        if (added == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one video file or paste a video link.");
        }
        item.setGalleryVideosJson(VendorClientInfoHelper.serializeMediaEntries(existing));
        item.setUpdatedAt(LocalDateTime.now());
        return toServiceMap(serviceRepository.save(item));
    }

    @Transactional
    public Map<String, Object> deleteServiceVideo(UserAccount vendor, Long serviceId, String targetRaw) {
        CategoryVendorServiceItem item = serviceRepository.findByIdAndVendor(serviceId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found."));
        String trimmed = targetRaw == null ? "" : targetRaw.trim();
        String filePart = trimmed.startsWith("/api/category-vendors/media/") ? trimmed.substring("/api/category-vendors/media/".length()) : trimmed;
        List<String> existing = new ArrayList<>(VendorClientInfoHelper.parseMediaEntries(item.getGalleryVideosJson()));
        boolean removed = existing.removeIf(v -> v.equals(trimmed) || v.equals(filePart));
        if (!removed) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Service video not found.");
        }
        item.setGalleryVideosJson(VendorClientInfoHelper.serializeMediaEntries(existing));
        item.setUpdatedAt(LocalDateTime.now());
        CategoryVendorServiceItem saved = serviceRepository.save(item);
        if (!filePart.startsWith("http") && !filePart.startsWith("/")) {
            try {
                Path p = CAT_SERVICE_MEDIA_DIR.resolve(Path.of(filePart).getFileName().toString()).normalize();
                if (p.startsWith(CAT_SERVICE_MEDIA_DIR)) Files.deleteIfExists(p);
            } catch (IOException ignored) {}
        }
        return toServiceMap(saved);
    }

    @Transactional
    public Map<String, Object> toggleService(UserAccount vendor, Long id) {
        CategoryVendorServiceItem item = serviceRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found."));
        item.setActive(!item.isActive());
        item.setUpdatedAt(LocalDateTime.now());
        return toServiceMap(serviceRepository.save(item));
    }

    @Transactional
    public void deleteService(UserAccount vendor, Long id) {
        CategoryVendorServiceItem item = serviceRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service not found."));
        serviceRepository.delete(item);
    }

    // ==================== ENQUIRIES & BOOKINGS ====================

    public List<Map<String, Object>> listBookings(UserAccount vendor) {
        requireCategoryProfile(vendor);
        return bookingRepository.findByVendorOrderByIdDesc(vendor).stream().map(this::toBookingMap).toList();
    }

    @Transactional
    public Map<String, Object> createBookingOrEnquiry(UserAccount vendor, Map<String, Object> body) {
        CategoryVendorProfile p = requireCategoryProfile(vendor);
        CategoryVendorBooking b = new CategoryVendorBooking();
        b.setBookingCode("CVB-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        b.setVendor(vendor);
        b.setVendorCategory(p.getVendorCategory());
        Long sid = toLong(body.get("serviceItemId"));
        if (sid != null) serviceRepository.findByIdAndVendor(sid, vendor).ifPresent(b::setServiceItem);
        String custName = isNotBlank(str(body.get("customerName"))) ? str(body.get("customerName")).trim() : "Client";
        String custEmail = isNotBlank(str(body.get("customerEmail"))) ? str(body.get("customerEmail")).trim() : "";
        String custPhone = str(body.get("customerPhone"));
        b.setCustomerName(custName);
        b.setCustomerEmail(custEmail);
        b.setCustomerPhone(custPhone);
        b.setEventName(isNotBlank(str(body.get("eventName"))) ? str(body.get("eventName")).trim() : "Project");
        b.setProjectLocation(str(body.get("projectLocation")));
        LocalDate d = isNotBlank(str(body.get("eventDate"))) ? LocalDate.parse(str(body.get("eventDate")).trim()) : LocalDate.now().plusDays(7);
        b.setEventDate(d);
        if (isNotBlank(str(body.get("endDate")))) b.setEndDate(LocalDate.parse(str(body.get("endDate")).trim()));
        b.setRequirements(str(body.get("requirements")));
        b.setQuotedAmount(toDecimal(body.get("quotedAmount"), BigDecimal.ZERO));
        b.setAdvancePaid(toDecimal(body.get("advancePaid"), BigDecimal.ZERO));
        b.setStatus(isNotBlank(str(body.get("status"))) ? str(body.get("status")).trim().toUpperCase() : "ENQUIRY");
        b.setNotes(str(body.get("notes")));
        b.setCreatedAt(LocalDateTime.now());
        b.setUpdatedAt(LocalDateTime.now());
        CategoryVendorBooking saved = bookingRepository.save(b);

        // Auto-add client to CRM if not present
        boolean clientExists = clientRepository.findByVendorOrderByIdDesc(vendor).stream()
                .anyMatch(c -> custEmail.equalsIgnoreCase(c.getEmail()));
        if (!clientExists && isNotBlank(custName)) {
            CategoryVendorClient cl = new CategoryVendorClient();
            cl.setVendor(vendor);
            cl.setClientName(custName);
            cl.setEmail(custEmail);
            cl.setPhone(custPhone);
            cl.setTotalBusinessValue(saved.getQuotedAmount());
            cl.setCreatedAt(LocalDateTime.now());
            clientRepository.save(cl);
        }
        return toBookingMap(saved);
    }

    @Transactional
    public Map<String, Object> updateBookingStatus(UserAccount vendor, Long id, Map<String, Object> body) {
        CategoryVendorBooking b = bookingRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        String st = str(body.get("status"));
        if (isNotBlank(st)) {
            String upper = st.trim().toUpperCase();
            if (!Set.of("ENQUIRY", "VIEWED", "PENDING", "NEW_REQUEST", "UNDER_REVIEW", "QUOTATION_SENT",
                    "NEGOTIATION", "ON_HOLD", "ACCEPTED", "CONFIRMED", "IN_PROGRESS",
                    "COMPLETED", "CANCELLED", "REJECTED").contains(upper)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid booking status: " + st);
            }
            String current = b.getStatus() == null ? "ENQUIRY" : b.getStatus().toUpperCase();
            if (!upper.equals(current) && Set.of("COMPLETED", "CANCELLED", "REJECTED").contains(current)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Booking is already " + current + " and cannot transition to " + upper + ".");
            }
            if ("CONFIRMED".equals(upper) && !"CONFIRMED".equals(current)) {
                ensureVendorAvailableForBooking(vendor, b);
                for (DateRange dr : DateRangeHelper.parseJson(b.getDateRangesJson(), b.getEventDate(), b.getEndDate())) {
                    LocalDate cur = dr.startDate();
                    LocalDate end = dr.effectiveEnd();
                    while (!cur.isAfter(end)) {
                        markAvailabilityStatus(vendor, cur, "BOOKED", "Booking " + b.getBookingCode());
                        cur = cur.plusDays(1);
                    }
                }
                if (vendorEnhancementService != null) {
                    vendorEnhancementService.syncInventoryForConfirmedCategoryBooking(b);
                }
            } else if (("CANCELLED".equals(upper) || "REJECTED".equals(upper) || "COMPLETED".equals(upper))
                    && ("CONFIRMED".equals(current) || "IN_PROGRESS".equals(current))) {
                if ("CANCELLED".equals(upper) || "REJECTED".equals(upper)) {
                    for (DateRange dr : DateRangeHelper.parseJson(b.getDateRangesJson(), b.getEventDate(), b.getEndDate())) {
                        LocalDate cur = dr.startDate();
                        LocalDate end = dr.effectiveEnd();
                        while (!cur.isAfter(end)) {
                            releaseAvailabilityIfUnused(vendor, cur, b.getId());
                            cur = cur.plusDays(1);
                        }
                    }
                    if (b.getEventId() != null && b.getOrganizer() != null) {
                        eventRepository.findByIdAndOrganizer(b.getEventId(), b.getOrganizer()).ifPresent(ev -> {
                            expenseRepository.findByEventAndOrganizerOrderByIdDesc(ev, b.getOrganizer()).stream()
                                    .filter(ex -> ex.getTitle() != null && ex.getTitle().contains(b.getBookingCode()))
                                    .forEach(expenseRepository::delete);
                        });
                    }
                }
                if (vendorEnhancementService != null) {
                    vendorEnhancementService.releaseInventoryForCategoryBooking(b);
                }
            }
            b.setStatus(upper);
            if (b.getOrganizer() != null) {
                createNotification(b.getOrganizer(), "BOOKING_" + upper,
                        "Vendor Booking " + upper,
                        "Booking " + b.getBookingCode() + " (" + b.getVendorCategory() + ") is now " + upper + ".");
            }
        }
        if (body.containsKey("paymentStatus") && isNotBlank(str(body.get("paymentStatus")))) {
            b.setPaymentStatus(str(body.get("paymentStatus")).trim().toUpperCase());
        }
        if (body.containsKey("advancePaid") && body.get("advancePaid") != null) {
            b.setAdvancePaid(toDecimal(body.get("advancePaid"), b.getAdvancePaid()));
        }
        if (body.containsKey("quotedAmount") && body.get("quotedAmount") != null) {
            b.setQuotedAmount(toDecimal(body.get("quotedAmount"), b.getQuotedAmount()));
        }
        if (body.containsKey("vendorReply")) b.setVendorReply(str(body.get("vendorReply")));
        if (body.containsKey("eventDate") && isNotBlank(str(body.get("eventDate")))) {
            b.setEventDate(LocalDate.parse(str(body.get("eventDate")).trim()));
        }
        b.setUpdatedAt(LocalDateTime.now());
        return toBookingMap(bookingRepository.save(b));
    }

    // ==================== QUOTATIONS + PDF ====================

    @Transactional
    public List<Map<String, Object>> listQuotations(UserAccount vendor) {
        requireCategoryProfile(vendor);
        return quotationRepository.findByVendorOrderByIdDesc(vendor).stream().map(this::toQuotationMap).toList();
    }

    @Transactional
    public Map<String, Object> saveQuotation(UserAccount vendor, Long id, Map<String, Object> body) {
        requireCategoryProfile(vendor);
        CategoryVendorQuotation q = id != null
                ? quotationRepository.findByIdAndVendor(id, vendor).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quotation not found."))
                : new CategoryVendorQuotation();
        if (q.getQuotationCode() == null) {
            q.setQuotationCode("CVQ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            q.setCreatedAt(LocalDateTime.now());
        }
        q.setVendor(vendor);
        q.setBookingId(toLong(body.get("bookingId")));
        q.setCustomerName(isNotBlank(str(body.get("customerName"))) ? str(body.get("customerName")).trim() : "Customer");
        q.setCustomerEmail(str(body.get("customerEmail")));
        q.setServiceName(isNotBlank(str(body.get("serviceName"))) ? str(body.get("serviceName")).trim() : "Service Package");
        int qty = toInt(body.get("quantity"), 1);
        BigDecimal unit = toDecimal(body.get("unitPrice"), BigDecimal.ZERO);
        BigDecimal add = toDecimal(body.get("additionalCharges"), BigDecimal.ZERO);
        BigDecimal disc = toDecimal(body.get("discount"), BigDecimal.ZERO);
        BigDecimal tax = toDecimal(body.get("taxAmount"), BigDecimal.ZERO);
        BigDecimal grand = unit.multiply(BigDecimal.valueOf(qty)).add(add).subtract(disc).add(tax).max(BigDecimal.ZERO);

        q.setQuantity(qty);
        q.setUnitPrice(unit);
        q.setAdditionalCharges(add);
        q.setDiscount(disc);
        q.setTaxAmount(tax);
        q.setGrandTotal(grand);
        q.setAdvanceAmount(toDecimal(body.get("advanceAmount"), BigDecimal.ZERO));
        if (isNotBlank(str(body.get("serviceDate")))) q.setServiceDate(LocalDate.parse(str(body.get("serviceDate")).trim()));
        q.setDescription(str(body.get("description")));
        if (isNotBlank(str(body.get("validUntil")))) q.setValidUntil(LocalDate.parse(str(body.get("validUntil")).trim()));
        q.setDeliveryTimeline(str(body.get("deliveryTimeline")));
        q.setTermsAndConditions(str(body.get("termsAndConditions")));
        q.setNotes(str(body.get("notes")));
        String newStatus = isNotBlank(str(body.get("status"))) ? str(body.get("status")).trim().toUpperCase() : "DRAFT";
        if ("ACCEPTED".equals(newStatus) && q.getOrganizerId() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only the Event Organizer can accept a quotation.");
        }
        q.setStatus(newStatus);

        if (q.getBookingId() != null) {
            bookingRepository.findByIdAndVendor(q.getBookingId(), vendor).ifPresent(b -> {
                if (b.getOrganizer() != null) q.setOrganizerId(b.getOrganizer().getId());
                if (b.getEventId() != null) q.setEventId(b.getEventId());
                if (isNotBlank(b.getRequestingModule())) q.setRequestingModule(b.getRequestingModule());
                else if (b.getOrganizer() != null && b.getOrganizer().getRole() != null) q.setRequestingModule(b.getOrganizer().getRole().name());
                if (q.getServiceDate() == null) q.setServiceDate(b.getEventDate());
                if ("SENT".equals(newStatus)) {
                    b.setStatus("QUOTATION_SENT");
                    b.setQuotedAmount(grand);
                    b.setUpdatedAt(LocalDateTime.now());
                    bookingRepository.save(b);
                    if (b.getOrganizer() != null) {
                        createNotification(b.getOrganizer(), "QUOTATION_RECEIVED",
                                "New Quotation Received (" + q.getQuotationCode() + ")",
                                b.getVendorCategory() + " vendor sent a quotation of ₹" + grand + " for " + q.getServiceName() + ".");
                    }
                }
            });
        }
        q.setUpdatedAt(LocalDateTime.now());
        return toQuotationMap(quotationRepository.save(q));
    }

    public byte[] generateQuotationPdf(UserAccount vendor, Long id) {
        CategoryVendorQuotation q = quotationRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quotation not found."));
        String qMod = resolveQuotationModule(q);
        String clientType = "PRODUCTION_HOUSE".equalsIgnoreCase(qMod)
                ? "Production Company (Verified Production Company)"
                : ("CASTING".equalsIgnoreCase(qMod) ? "Casting Company (Verified Casting Company)" : "Client");
        return SimplePdfGenerator.buildSimplePdf("Entertainment World - Service Quotation", List.of(
                "Quotation Code: " + q.getQuotationCode(),
                "Status: " + q.getStatus(),
                "Client Type: " + clientType,
                "Customer: " + q.getCustomerName() + " (" + (q.getCustomerEmail() == null ? "" : q.getCustomerEmail()) + ")",
                "Service: " + q.getServiceName() + " x " + q.getQuantity(),
                "Unit Price: INR " + q.getUnitPrice(),
                "Additional Charges: INR " + q.getAdditionalCharges(),
                "Discount: INR " + q.getDiscount(),
                "Tax: INR " + q.getTaxAmount(),
                "Grand Total: INR " + q.getGrandTotal(),
                "Delivery Timeline: " + (q.getDeliveryTimeline() == null ? "Standard" : q.getDeliveryTimeline()),
                "Valid Until: " + (q.getValidUntil() == null ? "N/A" : q.getValidUntil().toString()),
                "Terms: " + (q.getTermsAndConditions() == null ? "Standard terms apply." : q.getTermsAndConditions())
        ));
    }

    // ==================== PROJECTS & TASKS ====================

    public List<Map<String, Object>> listProjects(UserAccount vendor) {
        requireCategoryProfile(vendor);
        return projectRepository.findByVendorOrderByIdDesc(vendor).stream().map(this::toProjectMap).toList();
    }

    @Transactional
    public Map<String, Object> saveProject(UserAccount vendor, Long id, Map<String, Object> body) {
        requireCategoryProfile(vendor);
        CategoryVendorProject pr = id != null
                ? projectRepository.findByIdAndVendor(id, vendor).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."))
                : new CategoryVendorProject();
        if (pr.getProjectCode() == null) {
            pr.setProjectCode("PRJ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            pr.setCreatedAt(LocalDateTime.now());
        }
        pr.setVendor(vendor);
        pr.setProjectName(isNotBlank(str(body.get("projectName"))) ? str(body.get("projectName")).trim() : "New Project");
        pr.setClientName(str(body.get("clientName")));
        if (isNotBlank(str(body.get("startDate")))) pr.setStartDate(LocalDate.parse(str(body.get("startDate")).trim()));
        if (isNotBlank(str(body.get("deadline")))) pr.setDeadline(LocalDate.parse(str(body.get("deadline")).trim()));
        pr.setStatus(isNotBlank(str(body.get("status"))) ? str(body.get("status")).trim().toUpperCase() : "TO_DO");
        pr.setProgressPercent(toInt(body.get("progressPercent"), 0));
        pr.setAssignedTeam(str(body.get("assignedTeam")));
        pr.setTasksJson(str(body.get("tasksJson")));
        pr.setDeliverables(str(body.get("deliverables")));
        pr.setNotes(str(body.get("notes")));
        pr.setUpdatedAt(LocalDateTime.now());
        return toProjectMap(projectRepository.save(pr));
    }

    // ==================== INVOICES & PAYMENTS ====================

    public List<Map<String, Object>> listInvoices(UserAccount vendor) {
        return listInvoices(vendor, null);
    }

    public List<Map<String, Object>> listInvoices(UserAccount vendor, String requesterRole) {
        requireCategoryProfile(vendor);
        String filter = isNotBlank(requesterRole) ? requesterRole.trim().toUpperCase(Locale.ROOT) : null;
        return invoiceRepository.findByVendorOrderByIdDesc(vendor).stream()
                .map(this::toInvoiceMap)
                .filter(m -> {
                    if (filter == null || "ALL".equals(filter)) return true;
                    String actual = String.valueOf(m.getOrDefault("requestingModule", ""));
                    if ("GENERAL".equals(filter) || "NON_PRODUCTION".equals(filter)) {
                        return !"PRODUCTION_HOUSE".equalsIgnoreCase(actual);
                    }
                    return filter.equalsIgnoreCase(actual);
                })
                .toList();
    }

    @Transactional
    public Map<String, Object> saveInvoice(UserAccount vendor, Long id, Map<String, Object> body) {
        requireCategoryProfile(vendor);
        CategoryVendorInvoice inv = id != null
                ? invoiceRepository.findByIdAndVendor(id, vendor).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found."))
                : new CategoryVendorInvoice();
        if (inv.getInvoiceNumber() == null) {
            inv.setInvoiceNumber("INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            inv.setInvoiceDate(LocalDate.now());
            inv.setCreatedAt(LocalDateTime.now());
        }
        inv.setVendor(vendor);
        if (body.get("bookingId") != null) {
            inv.setBookingId(toLong(body.get("bookingId")));
        }
        inv.setCustomerName(isNotBlank(str(body.get("customerName"))) ? str(body.get("customerName")).trim() : "Client");
        inv.setCustomerEmail(str(body.get("customerEmail")));
        inv.setServiceName(isNotBlank(str(body.get("serviceName"))) ? str(body.get("serviceName")).trim() : "Service");
        BigDecimal sub = toDecimal(body.get("subtotal"), BigDecimal.ZERO);
        BigDecimal tax = toDecimal(body.get("taxAmount"), BigDecimal.ZERO);
        BigDecimal disc = toDecimal(body.get("discount"), BigDecimal.ZERO);
        BigDecimal total = sub.add(tax).subtract(disc).max(BigDecimal.ZERO);
        BigDecimal paid = toDecimal(body.get("paidAmount"), BigDecimal.ZERO);
        inv.setSubtotal(sub);
        inv.setTaxAmount(tax);
        inv.setDiscount(disc);
        inv.setTotalAmount(total);
        inv.setPaidAmount(paid);
        String pSt = str(body.get("paymentStatus"));
        if (!isNotBlank(pSt)) {
            pSt = paid.compareTo(total) >= 0 && total.compareTo(BigDecimal.ZERO) > 0 ? "PAID"
                    : (paid.compareTo(BigDecimal.ZERO) > 0 ? "PARTIALLY_PAID" : "PENDING");
        }
        inv.setPaymentStatus(pSt.toUpperCase());
        inv.setNotes(str(body.get("notes")));
        return toInvoiceMap(invoiceRepository.save(inv));
    }

    public byte[] generateInvoicePdf(UserAccount vendor, Long id) {
        CategoryVendorInvoice inv = invoiceRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found."));
        String invMod = resolveInvoiceModule(inv);
        String clientType = "PRODUCTION_HOUSE".equalsIgnoreCase(invMod)
                ? "Production Company (Verified Production Company)"
                : ("CASTING".equalsIgnoreCase(invMod) ? "Casting Company (Verified Casting Company)" : "Client");
        return SimplePdfGenerator.buildSimplePdf("Entertainment World - Service Invoice", List.of(
                "Invoice Number: " + inv.getInvoiceNumber(),
                "Invoice Date: " + inv.getInvoiceDate(),
                "Client Type: " + clientType,
                "Customer: " + inv.getCustomerName(),
                "Service: " + inv.getServiceName(),
                "Subtotal: INR " + inv.getSubtotal(),
                "Tax: INR " + inv.getTaxAmount(),
                "Discount: INR " + inv.getDiscount(),
                "Total Amount: INR " + inv.getTotalAmount(),
                "Paid Amount: INR " + inv.getPaidAmount(),
                "Payment Status: " + inv.getPaymentStatus()
        ));
    }

    // ==================== DOCUMENTS, TEAM, CLIENTS, AVAILABILITY ====================

    @Transactional
    public List<Map<String, Object>> listDocuments(UserAccount vendor) {
        requireCategoryProfile(vendor);
        return documentRepository.findByVendorOrderByIdDesc(vendor).stream().map(d -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", d.getId());
            m.put("title", d.getTitle() == null ? "" : d.getTitle());
            m.put("docType", d.getDocType() == null ? "" : d.getDocType());
            m.put("status", d.getStatus() == null ? "ACTIVE" : d.getStatus());
            m.put("expiryDate", d.getExpiryDate() == null ? "" : d.getExpiryDate().toString());
            m.put("downloadUrl", "/api/category-vendors/documents/file/" + d.getFileName());
            return m;
        }).toList();
    }

    @Transactional
    public Map<String, Object> uploadDocument(UserAccount vendor, String title, String docType, String expiry, MultipartFile file) {
        if (file == null || file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a document file.");
        requireCategoryProfile(vendor);
        try {
            String stored = storeFile(file, CAT_DOC_DIR);
            CategoryVendorDocument doc = new CategoryVendorDocument();
            doc.setVendor(vendor);
            doc.setTitle(isNotBlank(title) ? title.trim() : file.getOriginalFilename());
            doc.setDocType(isNotBlank(docType) ? docType.trim() : "SERVICE_AGREEMENT");
            doc.setFileName(stored);
            if (isNotBlank(expiry)) doc.setExpiryDate(LocalDate.parse(expiry.trim()));
            doc.setCreatedAt(LocalDateTime.now());
            CategoryVendorDocument saved = documentRepository.save(doc);
            return Map.of("id", saved.getId(), "title", saved.getTitle(), "docType", saved.getDocType(),
                    "downloadUrl", "/api/category-vendors/documents/file/" + saved.getFileName());
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to upload document.");
        }
    }

    @Transactional
    public void deleteDocument(UserAccount vendor, Long id) {
        CategoryVendorDocument doc = documentRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found."));
        documentRepository.delete(doc);
    }

    @Transactional
    public List<Map<String, Object>> listTeam(UserAccount vendor) {
        requireCategoryProfile(vendor);
        return teamRepository.findByVendorOrderByIdDesc(vendor).stream().map(t -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("fullName", t.getFullName() == null ? "" : t.getFullName());
            m.put("role", t.getRole() == null ? "" : t.getRole());
            m.put("email", t.getEmail() == null ? "" : t.getEmail());
            m.put("phone", t.getPhone() == null ? "" : t.getPhone());
            m.put("skills", t.getSkills() == null ? "" : t.getSkills());
            m.put("availability", t.getAvailability() == null ? "AVAILABLE" : t.getAvailability());
            m.put("active", t.isActive());
            return m;
        }).toList();
    }

    @Transactional
    public Map<String, Object> saveTeamMember(UserAccount vendor, Map<String, Object> body) {
        requireCategoryProfile(vendor);
        CategoryVendorTeamMember m = new CategoryVendorTeamMember();
        m.setVendor(vendor);
        m.setFullName(isNotBlank(str(body.get("fullName"))) ? str(body.get("fullName")).trim() : "Member");
        m.setRole(str(body.get("role")));
        m.setEmail(str(body.get("email")));
        m.setPhone(str(body.get("phone")));
        m.setSkills(str(body.get("skills")));
        m.setAssignedProjects(str(body.get("assignedProjects")));
        m.setAvailability(isNotBlank(str(body.get("availability"))) ? str(body.get("availability")) : "AVAILABLE");
        m.setCreatedAt(LocalDateTime.now());
        CategoryVendorTeamMember saved = teamRepository.save(m);
        return Map.of("id", saved.getId(), "fullName", saved.getFullName(), "role", saved.getRole() == null ? "" : saved.getRole());
    }

    @Transactional
    public void deleteTeamMember(UserAccount vendor, Long id) {
        CategoryVendorTeamMember m = teamRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team member not found."));
        teamRepository.delete(m);
    }

    @Transactional
    public List<Map<String, Object>> listClients(UserAccount vendor) {
        requireCategoryProfile(vendor);
        return clientRepository.findByVendorOrderByIdDesc(vendor).stream().map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", c.getId());
            m.put("clientName", c.getClientName() == null ? "" : c.getClientName());
            m.put("companyName", c.getCompanyName() == null ? "" : c.getCompanyName());
            m.put("email", c.getEmail() == null ? "" : c.getEmail());
            m.put("phone", c.getPhone() == null ? "" : c.getPhone());
            m.put("totalBusinessValue", c.getTotalBusinessValue() == null ? BigDecimal.ZERO : c.getTotalBusinessValue());
            m.put("followUpDate", c.getFollowUpDate() == null ? "" : c.getFollowUpDate().toString());
            m.put("notes", c.getNotes() == null ? "" : c.getNotes());
            return m;
        }).toList();
    }

    @Transactional
    public Map<String, Object> saveClient(UserAccount vendor, Map<String, Object> body) {
        requireCategoryProfile(vendor);
        CategoryVendorClient c = new CategoryVendorClient();
        c.setVendor(vendor);
        c.setClientName(isNotBlank(str(body.get("clientName"))) ? str(body.get("clientName")).trim() : "Client");
        c.setCompanyName(str(body.get("companyName")));
        c.setEmail(str(body.get("email")));
        c.setPhone(str(body.get("phone")));
        c.setTotalBusinessValue(toDecimal(body.get("totalBusinessValue"), BigDecimal.ZERO));
        if (isNotBlank(str(body.get("followUpDate")))) c.setFollowUpDate(LocalDate.parse(str(body.get("followUpDate")).trim()));
        c.setNotes(str(body.get("notes")));
        c.setCreatedAt(LocalDateTime.now());
        CategoryVendorClient saved = clientRepository.save(c);
        return Map.of("id", saved.getId(), "clientName", saved.getClientName());
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listAvailability(UserAccount vendor) {
        requireCategoryProfile(vendor);
        return availabilityRepository.findByVendorOrderByAvailableDateAsc(vendor).stream().map(a -> Map.<String, Object>of(
                "id", a.getId(), "date", a.getAvailableDate().toString(), "status", a.getStatus(), "note", a.getNote() == null ? "" : a.getNote()
        )).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getVendorAvailabilityForPublic(Long vendorUserId, LocalDate start, LocalDate end) {
        UserAccount vendor = userAccountRepository.findById(vendorUserId)
                .filter(u -> u.getRole() == UserRole.VENDOR)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor not found."));
        LocalDate from = start != null ? start : LocalDate.now().withDayOfMonth(1);
        LocalDate to = end != null ? end : from.plusMonths(3);
        Map<LocalDate, Map<String, Object>> byDate = new LinkedHashMap<>();
        for (CategoryVendorAvailability a : availabilityRepository.findByVendorOrderByAvailableDateAsc(vendor)) {
            LocalDate d = a.getAvailableDate();
            if (d == null || d.isBefore(from) || d.isAfter(to)) continue;
            byDate.put(d, Map.of(
                    "date", d.toString(),
                    "status", a.getStatus() != null ? a.getStatus().toUpperCase(Locale.ROOT) : "AVAILABLE",
                    "note", a.getNote() == null ? "" : a.getNote()
            ));
        }
        for (CategoryVendorBooking b : bookingRepository.findByVendorOrderByIdDesc(vendor)) {
            String st = b.getStatus() == null ? "" : b.getStatus().toUpperCase(Locale.ROOT);
            if (!"CONFIRMED".equals(st) && !"IN_PROGRESS".equals(st)) continue;
            for (DateRange dr : DateRangeHelper.parseJson(b.getDateRangesJson(), b.getEventDate(), b.getEndDate())) {
                LocalDate cur = dr.startDate().isBefore(from) ? from : dr.startDate();
                LocalDate limit = dr.effectiveEnd().isAfter(to) ? to : dr.effectiveEnd();
                while (!cur.isAfter(limit)) {
                    byDate.put(cur, Map.of(
                            "date", cur.toString(),
                            "status", "BOOKED",
                            "note", "Booked (" + b.getBookingCode() + ")"
                    ));
                    cur = cur.plusDays(1);
                }
            }
        }
        return byDate.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .toList();
    }

    @Transactional
    public Map<String, Object> setAvailability(UserAccount vendor, LocalDate date, String statusRaw, String note) {
        requireCategoryProfile(vendor);
        if (date == null || date.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Availability can only be set from today's date onwards.");
        }
        String targetStatus = isNotBlank(statusRaw) ? statusRaw.trim().toUpperCase() : "BLOCKED";
        if ("AVAILABLE".equals(targetStatus)) {
            boolean hasConfirmed = bookingRepository.findByVendorOrderByIdDesc(vendor).stream()
                    .anyMatch(b -> date.equals(b.getEventDate())
                            && ("CONFIRMED".equals(b.getStatus()) || "IN_PROGRESS".equals(b.getStatus())));
            if (hasConfirmed) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Cannot mark " + date + " as AVAILABLE while a confirmed booking exists.");
            }
        }
        CategoryVendorAvailability av = availabilityRepository.findByVendorAndAvailableDate(vendor, date)
                .orElseGet(CategoryVendorAvailability::new);
        av.setVendor(vendor);
        av.setAvailableDate(date);
        av.setStatus(targetStatus);
        av.setNote(note);
        av.setUpdatedAt(LocalDateTime.now());
        CategoryVendorAvailability saved = availabilityRepository.save(av);
        return Map.of("id", saved.getId(), "date", saved.getAvailableDate().toString(), "status", saved.getStatus(), "note", saved.getNote() == null ? "" : saved.getNote());
    }

    // ==================== MAPPERS & HELPERS ====================

    private int computeProfileCompletion(CategoryVendorProfile p) {
        int score = 0;
        if (isNotBlank(p.getBusinessName())) score += 15;
        if (isNotBlank(p.getContactPerson())) score += 10;
        if (isNotBlank(p.getPhone())) score += 10;
        if (isNotBlank(p.getCity()) && isNotBlank(p.getAddress())) score += 15;
        if (isNotBlank(p.getAboutBusiness())) score += 15;
        if (isNotBlank(p.getLogoFileName())) score += 10;
        if (isNotBlank(p.getCoverImageFileName())) score += 10;
        if (isNotBlank(p.getWebsiteUrl())) score += 5;
        if (isNotBlank(p.getServiceAreas())) score += 10;
        return Math.min(100, score);
    }

    private Map<String, Object> toProfileMap(CategoryVendorProfile p, UserAccount v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("vendorCategory", p.getVendorCategory());
        m.put("businessName", p.getBusinessName());
        m.put("contactPerson", p.getContactPerson());
        m.put("email", p.getEmail());
        m.put("phone", p.getPhone());
        m.put("alternatePhone", p.getAlternatePhone());
        m.put("yearsExperience", p.getYearsExperience());
        m.put("country", p.getCountry());
        m.put("state", p.getState());
        m.put("city", p.getCity());
        m.put("areaLocality", p.getAreaLocality());
        m.put("address", p.getAddress());
        m.put("pincode", p.getPincode());
        m.put("mapLink", p.getMapLink());
        m.put("websiteUrl", p.getWebsiteUrl());
        m.put("socialLinks", p.getSocialLinks());
        m.put("workingHours", p.getWorkingHours());
        m.put("serviceAreas", p.getServiceAreas());
        m.put("languagesSupported", p.getLanguagesSupported());
        m.put("aboutBusiness", p.getAboutBusiness());
        m.put("categoryDetailsJson", p.getCategoryDetailsJson());
        m.put("featuredListing", p.isFeaturedListing());
        m.put("profileVisible", p.isProfileVisible());
        m.put("notifyNewEnquiry", p.isNotifyNewEnquiry());
        m.put("notifyMessages", p.isNotifyMessages());
        m.put("logoUrl", isNotBlank(p.getLogoFileName()) ? "/api/category-vendors/logo/" + p.getLogoFileName() : null);
        m.put("coverImageUrl", isNotBlank(p.getCoverImageFileName()) ? "/api/category-vendors/logo/" + p.getCoverImageFileName() : null);
        m.put("verificationStatus", v.getVerificationStatus() != null ? v.getVerificationStatus().name() : "APPROVED");
        PortalBridgeService.populateReferralFields(v, userAccountRepository, m);
        return m;
    }

    private Map<String, Object> toServiceMap(CategoryVendorServiceItem s) {
        CategoryVendorProfile cp = s.getVendor() != null ? profileRepository.findByUserAccount(s.getVendor()).orElse(null) : null;
        List<String> photos = VendorClientInfoHelper.toMediaUrls(s.getGalleryPhotosJson(), "/api/category-vendors/media/");
        List<String> videos = VendorClientInfoHelper.toMediaUrls(s.getGalleryVideosJson(), "/api/category-vendors/media/");
        String cover = !photos.isEmpty() ? photos.get(0) : null;
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("vendorCategory", s.getVendorCategory());
        m.put("category", s.getVendorCategory());
        m.put("serviceName", s.getServiceName());
        m.put("subCategory", s.getSubCategory());
        m.put("description", s.getDescription());
        m.put("price", s.getPrice());
        m.put("pricingUnit", s.getPricingUnit());
        m.put("quantity", s.getQuantity());
        m.put("location", s.getLocation());
        m.put("detailsJson", s.getDetailsJson());
        m.put("portfolioUrl", s.getPortfolioUrl());
        m.put("imageUrl", cover);
        m.put("photos", photos);
        m.put("videos", videos);
        m.put("customerUpdateInfo", VendorClientInfoHelper.extractServiceInfo(s, cp));
        m.put("active", s.isActive());
        return m;
    }

    private Map<String, Object> toBookingMap(CategoryVendorBooking b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.getId());
        m.put("bookingCode", b.getBookingCode());
        m.put("vendorId", b.getVendor() != null ? b.getVendor().getId() : null);
        m.put("vendorName", b.getVendor() != null ? (b.getVendor().getOrganizationName() != null ? b.getVendor().getOrganizationName() : b.getVendor().getFullName()) : "");
        String reqMod = isNotBlank(b.getRequestingModule())
                ? b.getRequestingModule().trim().toUpperCase(Locale.ROOT)
                : (b.getOrganizer() != null && b.getOrganizer().getRole() != null ? b.getOrganizer().getRole().name() : "EVENT_MANAGEMENT");
        m.put("requestingModule", reqMod);
        m.put("requesterRole", reqMod);
        m.put("requesterTypeLabel", "PRODUCTION_HOUSE".equals(reqMod) ? "Production Company" : ("CASTING".equals(reqMod) ? "Casting Company" : "Event Manager"));
        m.put("requesterVerifiedBadge", "PRODUCTION_HOUSE".equals(reqMod) ? "Verified Production Company" : ("CASTING".equals(reqMod) ? "Verified Casting Company" : "Verified Organizer"));
        m.put("requesterVerified", b.getOrganizer() != null && b.getOrganizer().getVerificationStatus() == VerificationStatus.APPROVED);
        m.put("organizerId", b.getOrganizer() != null ? b.getOrganizer().getId() : null);
        m.put("eventId", b.getEventId());
        m.put("vendorCategory", b.getVendorCategory());
        m.put("serviceItemId", b.getServiceItem() != null ? b.getServiceItem().getId() : null);
        m.put("serviceName", b.getServiceItem() != null ? b.getServiceItem().getServiceName() : "Custom Package");
        m.put("customerName", b.getCustomerName());
        m.put("customerEmail", b.getCustomerEmail());
        m.put("customerPhone", b.getCustomerPhone());
        m.put("eventName", b.getEventName());
        m.put("projectLocation", b.getProjectLocation());
        m.put("eventDate", b.getEventDate() != null ? b.getEventDate().toString() : null);
        m.put("endDate", b.getEndDate() != null ? b.getEndDate().toString() : null);
        List<DateRange> svRanges = DateRangeHelper.parseJson(b.getDateRangesJson(), b.getEventDate(), b.getEndDate());
        m.put("dateRanges", DateRangeHelper.toMapList(svRanges));
        m.put("dateRangesSummary", DateRangeHelper.formatSummary(svRanges));
        m.put("meetingScheduledAt", b.getMeetingScheduledAt() != null ? b.getMeetingScheduledAt().toString() : null);
        m.put("meetingLinkOrPlace", b.getMeetingLinkOrPlace());
        m.put("startTime", b.getStartTime());
        m.put("endTime", b.getEndTime());
        m.put("guestCount", b.getGuestCount());
        m.put("requiredQuantity", b.getRequiredQuantity());
        m.put("expectedBudget", b.getExpectedBudget());
        m.put("requirements", b.getRequirements());
        BigDecimal qAmt = b.getQuotedAmount() != null ? b.getQuotedAmount() : BigDecimal.ZERO;
        BigDecimal advPaid = b.getAdvancePaid() != null ? b.getAdvancePaid() : BigDecimal.ZERO;
        m.put("quotedAmount", b.getQuotedAmount());
        m.put("advancePaid", b.getAdvancePaid());
        m.put("remainingBalance", qAmt.subtract(advPaid).max(BigDecimal.ZERO));
        m.put("paymentStatus", b.getPaymentStatus());
        m.put("status", b.getStatus());
        m.put("reviewed", b.getOrganizer() != null && b.getId() != null
                && reviewRepository.existsByReviewerAndTargetTypeAndBookingId(b.getOrganizer(), "SERVICE_VENDOR", b.getId()));
        m.put("vendorReply", b.getVendorReply());
        m.put("notes", b.getNotes());
        return m;
    }

    private Map<String, Object> toQuotationMap(CategoryVendorQuotation q) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", q.getId());
        m.put("quotationCode", q.getQuotationCode());
        m.put("bookingId", q.getBookingId());
        m.put("organizerId", q.getOrganizerId());
        m.put("eventId", q.getEventId());
        m.put("vendorId", q.getVendor() != null ? q.getVendor().getId() : null);
        m.put("vendorName", q.getVendor() != null ? (q.getVendor().getOrganizationName() != null ? q.getVendor().getOrganizationName() : q.getVendor().getFullName()) : "");
        m.put("customerName", q.getCustomerName());
        m.put("customerEmail", q.getCustomerEmail());
        m.put("serviceName", q.getServiceName());
        m.put("description", q.getDescription());
        m.put("quantity", q.getQuantity());
        m.put("unitPrice", q.getUnitPrice());
        m.put("additionalCharges", q.getAdditionalCharges());
        m.put("discount", q.getDiscount());
        BigDecimal qty = BigDecimal.valueOf(q.getQuantity() != null ? q.getQuantity() : 1);
        BigDecimal unit = q.getUnitPrice() != null ? q.getUnitPrice() : BigDecimal.ZERO;
        BigDecimal add = q.getAdditionalCharges() != null ? q.getAdditionalCharges() : BigDecimal.ZERO;
        BigDecimal disc = q.getDiscount() != null ? q.getDiscount() : BigDecimal.ZERO;
        BigDecimal subtotal = unit.multiply(qty).add(add).subtract(disc).max(BigDecimal.ZERO);
        BigDecimal tax = q.getTaxAmount() != null ? q.getTaxAmount() : BigDecimal.ZERO;
        BigDecimal grand = q.getGrandTotal() != null ? q.getGrandTotal() : subtotal.add(tax);
        BigDecimal advReq = q.getAdvanceAmount() != null ? q.getAdvanceAmount() : BigDecimal.ZERO;
        m.put("subtotal", subtotal);
        m.put("taxAmount", tax);
        m.put("grandTotal", grand);
        m.put("advanceAmount", advReq);
        m.put("advanceRequired", advReq);

        BigDecimal paidAmt = BigDecimal.ZERO;
        String payStatus = "PENDING";
        Long paymentId = null;
        String bookingStatus = null;
        if (q.getBookingId() != null) {
            CategoryVendorBooking b = bookingRepository.findById(q.getBookingId()).orElse(null);
            if (b != null) {
                bookingStatus = b.getStatus();
                if (b.getAdvancePaid() != null) paidAmt = b.getAdvancePaid();
                if (isNotBlank(b.getPaymentStatus()) && !"NOT_PAID".equalsIgnoreCase(b.getPaymentStatus())) {
                    payStatus = b.getPaymentStatus();
                }
            }
            List<PlatformPaymentRecord> recs = platformPaymentRepository
                    .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CATEGORY_VENDOR_BOOKING", q.getBookingId());
            if (!recs.isEmpty()) {
                PlatformPaymentRecord pr = recs.get(0);
                paymentId = pr.getId();
                if (pr.getPaidAmount() != null) paidAmt = pr.getPaidAmount();
                if (isNotBlank(pr.getPaymentStatus())) payStatus = pr.getPaymentStatus();
            }
        }
        m.put("paidAmount", paidAmt);
        m.put("pendingAmount", grand.subtract(paidAmt).max(BigDecimal.ZERO));
        m.put("paymentStatus", payStatus);
        m.put("paymentId", paymentId);
        m.put("bookingStatus", bookingStatus);
        m.put("remainingAmount", grand.subtract(paidAmt.compareTo(BigDecimal.ZERO) > 0 ? paidAmt : advReq).max(BigDecimal.ZERO));
        m.put("serviceDate", q.getServiceDate() == null ? null : q.getServiceDate().toString());
        m.put("validUntil", q.getValidUntil() == null ? null : q.getValidUntil().toString());
        m.put("deliveryTimeline", q.getDeliveryTimeline());
        m.put("termsAndConditions", q.getTermsAndConditions());
        m.put("notes", q.getNotes());
        m.put("revisionNote", q.getRevisionNote());
        m.put("status", q.getStatus());
        String qReqMod = isNotBlank(q.getRequestingModule()) ? q.getRequestingModule().trim().toUpperCase(Locale.ROOT) : "";
        if (qReqMod.isBlank() && q.getBookingId() != null) {
            CategoryVendorBooking bMod = bookingRepository.findById(q.getBookingId()).orElse(null);
            if (bMod != null) {
                qReqMod = isNotBlank(bMod.getRequestingModule())
                        ? bMod.getRequestingModule().trim().toUpperCase(Locale.ROOT)
                        : (bMod.getOrganizer() != null && bMod.getOrganizer().getRole() != null ? bMod.getOrganizer().getRole().name() : "");
            }
        }
        if (qReqMod.isBlank() && q.getOrganizerId() != null) {
            qReqMod = userAccountRepository.findById(q.getOrganizerId())
                    .map(u -> u.getRole() != null ? u.getRole().name() : "EVENT_MANAGEMENT")
                    .orElse("EVENT_MANAGEMENT");
        }
        m.put("requestingModule", qReqMod);
        m.put("requesterRole", qReqMod);
        m.put("requesterTypeLabel", "PRODUCTION_HOUSE".equals(qReqMod) ? "Production Company" : ("CASTING".equals(qReqMod) ? "Casting Company" : "Event Manager"));
        m.put("requesterVerifiedBadge", "PRODUCTION_HOUSE".equals(qReqMod) ? "Verified Production Company" : ("CASTING".equals(qReqMod) ? "Verified Casting Company" : "Verified Organizer"));
        m.put("pdfUrl", "/api/category-vendors/quotations/" + q.getId() + "/pdf");
        return m;
    }

    private Map<String, Object> toProjectMap(CategoryVendorProject p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("projectCode", p.getProjectCode());
        m.put("projectName", p.getProjectName());
        m.put("clientName", p.getClientName());
        m.put("startDate", p.getStartDate() == null ? "" : p.getStartDate().toString());
        m.put("deadline", p.getDeadline() == null ? "" : p.getDeadline().toString());
        m.put("status", p.getStatus());
        m.put("progressPercent", p.getProgressPercent());
        m.put("assignedTeam", p.getAssignedTeam());
        m.put("deliverables", p.getDeliverables());
        return m;
    }

    private String resolveQuotationModule(CategoryVendorQuotation q) {
        if (q == null) return "";
        if (isNotBlank(q.getRequestingModule())) return q.getRequestingModule().trim().toUpperCase(Locale.ROOT);
        if (q.getBookingId() != null) {
            return bookingRepository.findById(q.getBookingId())
                    .map(b -> isNotBlank(b.getRequestingModule())
                            ? b.getRequestingModule().trim().toUpperCase(Locale.ROOT)
                            : (b.getOrganizer() != null && b.getOrganizer().getRole() != null ? b.getOrganizer().getRole().name() : ""))
                    .orElse("");
        }
        return "";
    }

    private String resolveInvoiceModule(CategoryVendorInvoice i) {
        if (i == null || i.getBookingId() == null) return "";
        return bookingRepository.findById(i.getBookingId())
                .map(b -> isNotBlank(b.getRequestingModule())
                        ? b.getRequestingModule().trim().toUpperCase(Locale.ROOT)
                        : (b.getOrganizer() != null && b.getOrganizer().getRole() != null ? b.getOrganizer().getRole().name() : ""))
                .orElse("");
    }

    private Map<String, Object> toInvoiceMap(CategoryVendorInvoice i) {
        String invMod = resolveInvoiceModule(i);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("invoiceNumber", i.getInvoiceNumber());
        m.put("bookingId", i.getBookingId());
        m.put("customerName", i.getCustomerName());
        m.put("customerEmail", i.getCustomerEmail());
        m.put("serviceName", i.getServiceName());
        m.put("requestingModule", invMod);
        m.put("requesterRole", invMod);
        m.put("requesterTypeLabel", "PRODUCTION_HOUSE".equals(invMod) ? "Production Company" : ("CASTING".equals(invMod) ? "Casting Company" : "Client"));
        m.put("requesterVerifiedBadge", "PRODUCTION_HOUSE".equals(invMod) ? "Verified Production Company" : ("CASTING".equals(invMod) ? "Verified Casting Company" : "Verified Partner"));
        m.put("totalAmount", i.getTotalAmount());
        m.put("paidAmount", i.getPaidAmount());
        m.put("paymentStatus", i.getPaymentStatus());
        m.put("invoiceDate", i.getInvoiceDate() == null ? "" : i.getInvoiceDate().toString());
        m.put("pdfUrl", "/api/category-vendors/invoices/" + i.getId() + "/pdf");
        return m;
    }

    // ==================== ORGANIZER <-> SERVICE VENDOR INTEGRATION ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> searchServiceVendorsForOrganizer(String category, String city, BigDecimal maxPrice, String q) {
        String catF = isNotBlank(category) ? category.trim().toLowerCase() : null;
        String cityF = isNotBlank(city) ? city.trim().toLowerCase() : null;
        String qF = isNotBlank(q) ? q.trim().toLowerCase() : null;

        return profileRepository.findAll().stream()
                .filter(p -> p.isProfileVisible() && p.getUserAccount() != null && !p.getUserAccount().isSuspended())
                .filter(p -> p.getUserAccount().getVerificationStatus() == null || p.getUserAccount().getVerificationStatus() == VerificationStatus.APPROVED)
                .filter(p -> cityF == null || (p.getCity() != null && p.getCity().toLowerCase().contains(cityF)) || (p.getServiceAreas() != null && p.getServiceAreas().toLowerCase().contains(cityF)))
                .map(p -> {
                    UserAccount v = p.getUserAccount();
                    List<CategoryVendorServiceItem> activeServices = serviceRepository.findByVendorOrderByIdDesc(v).stream()
                            .filter(CategoryVendorServiceItem::isActive)
                            .toList();
                    boolean categoryMatches = catF == null
                            || (p.getVendorCategory() != null && p.getVendorCategory().toLowerCase().contains(catF))
                            || activeServices.stream().anyMatch(s -> s.getVendorCategory() != null && s.getVendorCategory().toLowerCase().contains(catF));
                    if (!categoryMatches) {
                        return null;
                    }
                    BigDecimal minPrice = activeServices.stream()
                            .map(CategoryVendorServiceItem::getPrice)
                            .filter(Objects::nonNull)
                            .min(BigDecimal::compareTo)
                            .orElse(BigDecimal.ZERO);
                    if (maxPrice != null && minPrice.compareTo(maxPrice) > 0 && !activeServices.isEmpty()) {
                        return null;
                    }
                    if (qF != null) {
                        boolean match = (p.getBusinessName() != null && p.getBusinessName().toLowerCase().contains(qF))
                                || (p.getAboutBusiness() != null && p.getAboutBusiness().toLowerCase().contains(qF))
                                || activeServices.stream().anyMatch(s -> s.getServiceName() != null && s.getServiceName().toLowerCase().contains(qF));
                        if (!match) return null;
                    }
                    List<BookingReview> reviews = reviewRepository.findByTargetTypeAndTargetIdOrderByIdDesc("SERVICE_VENDOR", v.getId());
                    double avgRating = reviews.isEmpty() ? 0.0 : reviews.stream().mapToInt(BookingReview::getRating).average().orElse(0.0);

                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("vendorId", v.getId());
                    m.put("businessName", p.getBusinessName());
                    m.put("vendorCategory", p.getVendorCategory());
                    m.put("city", p.getCity());
                    m.put("areaLocality", p.getAreaLocality());
                    m.put("aboutBusiness", p.getAboutBusiness());
                    m.put("phone", p.getPhone());
                    m.put("email", p.getEmail());
                    m.put("websiteUrl", p.getWebsiteUrl());
                    m.put("serviceAreas", p.getServiceAreas());
                    m.put("workingHours", p.getWorkingHours());
                    m.put("experienceYears", p.getYearsExperience());
                    m.put("logoUrl", isNotBlank(p.getLogoFileName()) ? "/api/category-vendors/logo/" + p.getLogoFileName() : null);
                    m.put("startingPrice", minPrice);
                    m.put("avgRating", Math.round(avgRating * 10.0) / 10.0);
                    m.put("reviewCount", reviews.size());
                    m.put("services", activeServices.stream().map(this::toServiceMap).toList());
                    return m;
                })
                .filter(Objects::nonNull)
                .toList();
    }

    @Transactional
    public Map<String, Object> sendServiceVendorEnquiry(UserAccount organizer, Long vendorId, Map<String, Object> body) {
        UserAccount vendor = userAccountRepository.findById(vendorId)
                .filter(u -> u.getRole() == UserRole.VENDOR)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor not found."));
        if (vendor.isSuspended() || (vendor.getVerificationStatus() != null && vendor.getVerificationStatus() != VerificationStatus.APPROVED)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vendor is currently unavailable for enquiries.");
        }
        CategoryVendorProfile vp = requireCategoryProfile(vendor);
        if (!vp.isProfileVisible()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vendor profile is currently hidden.");
        }

        LocalDate rawStart = isNotBlank(str(body.get("eventDate"))) ? LocalDate.parse(str(body.get("eventDate")).trim()) : null;
        LocalDate rawEnd = isNotBlank(str(body.get("endDate"))) ? LocalDate.parse(str(body.get("endDate")).trim()) : null;
        List<DateRange> ranges;
        try {
            ranges = DateRangeHelper.parseFromBody(body.get("dateRanges"), rawStart, rawEnd);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
        LocalDate eventDate = DateRangeHelper.minStart(ranges, rawStart);
        if (eventDate == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event date is required.");
        }
        for (DateRange dr : ranges) {
            if (dr.startDate().isBefore(LocalDate.now())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event date (" + dr.startDate() + ") cannot be in the past.");
            }
            LocalDate cur = dr.startDate();
            LocalDate limit = dr.effectiveEnd();
            while (!cur.isAfter(limit)) {
                LocalDate checkDate = cur;
                availabilityRepository.findByVendorAndAvailableDate(vendor, checkDate).ifPresent(av -> {
                    String st = av.getStatus() == null ? "" : av.getStatus().toUpperCase(Locale.ROOT);
                    if ("BLOCKED".equals(st) || "BOOKED".equals(st)) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Vendor is unavailable / already booked on " + checkDate + ".");
                    }
                });
                cur = cur.plusDays(1);
            }
        }

        Event ev = null;
        Long eventId = toLong(body.get("eventId"));
        if (eventId != null) {
            ev = eventRepository.findByIdAndOrganizer(eventId, organizer)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Selected event not found."));
        }

        CategoryVendorBooking b = new CategoryVendorBooking();
        b.setBookingCode("SVE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        b.setVendor(vendor);
        b.setOrganizer(organizer);
        String resolvedReqModule = isNotBlank(str(body.get("requestingModule")))
                ? str(body.get("requestingModule")).trim().toUpperCase(Locale.ROOT)
                : (organizer.getRole() != null ? organizer.getRole().name() : "EVENT_MANAGEMENT");
        b.setRequestingModule(resolvedReqModule);
        b.setEventId(ev != null ? ev.getId() : null);
        b.setVendorCategory(vp.getVendorCategory());

        List<Long> requestedIds = new ArrayList<>();
        Object idsObj = body.get("serviceItemIds");
        if (idsObj instanceof Collection<?> col) {
            for (Object item : col) {
                Long parsed = toLong(item);
                if (parsed != null && !requestedIds.contains(parsed)) requestedIds.add(parsed);
            }
        }
        Long singleServiceId = toLong(body.get("serviceItemId"));
        if (singleServiceId != null && !requestedIds.contains(singleServiceId)) {
            requestedIds.add(0, singleServiceId);
        }

        List<CategoryVendorServiceItem> matchedServices = new ArrayList<>();
        for (Long sid : requestedIds) {
            CategoryVendorServiceItem svc = serviceRepository.findByIdAndVendor(sid, vendor)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Selected vendor service package not found."));
            matchedServices.add(svc);
        }

        if (!matchedServices.isEmpty()) {
            b.setServiceItem(matchedServices.get(0));
            if (matchedServices.size() > 1) {
                b.setVendorCategory("Package (" + matchedServices.size() + " Services)");
            }
        } else if (Boolean.TRUE.equals(body.get("requireServiceSelection"))) {
            boolean hasActiveServices = serviceRepository.findByVendorOrderByIdDesc(vendor).stream()
                    .anyMatch(CategoryVendorServiceItem::isActive);
            if (hasActiveServices) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a specific Service Package from this vendor.");
            }
        }

        BigDecimal combinedPackagePrice = matchedServices.stream()
                .map(CategoryVendorServiceItem::getPrice)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        String packageSummary = matchedServices.size() > 1
                ? "[Package Services: " + matchedServices.stream()
                        .map(s -> s.getServiceName() + " (₹" + (s.getPrice() != null ? s.getPrice().toPlainString() : "0") + ")")
                        .collect(java.util.stream.Collectors.joining(", ")) + "]"
                : "";
        b.setCustomerName(organizer.getOrganizationName() != null ? organizer.getOrganizationName() : organizer.getFullName());
        b.setCustomerEmail(organizer.getEmail());
        b.setCustomerPhone(organizer.getPhone());
        b.setEventName(isNotBlank(str(body.get("eventName"))) ? str(body.get("eventName")).trim() : (ev != null ? ev.getEventName() : "Event"));
        b.setEventDate(eventDate);
        LocalDate maxEnd = !ranges.isEmpty() ? DateRangeHelper.maxEnd(ranges, rawEnd) : rawEnd;
        if (maxEnd != null && !maxEnd.equals(eventDate)) {
            b.setEndDate(maxEnd);
        } else if (rawEnd != null) {
            b.setEndDate(rawEnd);
        }
        b.setDateRangesJson(DateRangeHelper.toJson(ranges));
        if (isNotBlank(str(body.get("meetingScheduledAt")))) {
            String ms = str(body.get("meetingScheduledAt")).trim();
            if (ms.length() == 16) ms += ":00";
            b.setMeetingScheduledAt(LocalDateTime.parse(ms));
        }
        b.setMeetingLinkOrPlace(str(body.get("meetingLinkOrPlace")));
        b.setStartTime(str(body.get("startTime")));
        b.setEndTime(str(body.get("endTime")));
        b.setProjectLocation(isNotBlank(str(body.get("eventLocation"))) ? str(body.get("eventLocation")).trim() : (ev != null ? ev.getCity() : vp.getCity()));
        b.setGuestCount(toInt(body.get("guestCount"), ev != null ? ev.getExpectedGuests() : 0));
        b.setRequiredQuantity(toInt(body.get("requiredQuantity"), 1));
        BigDecimal requestedBudget = toDecimal(body.get("expectedBudget"), BigDecimal.ZERO);
        if ((requestedBudget == null || requestedBudget.compareTo(BigDecimal.ZERO) <= 0) && combinedPackagePrice.compareTo(BigDecimal.ZERO) > 0) {
            requestedBudget = combinedPackagePrice;
        }
        b.setExpectedBudget(requestedBudget);
        String rawReq = str(body.get("requirements"));
        b.setRequirements(!packageSummary.isEmpty()
                ? (isNotBlank(rawReq) ? packageSummary + "\n" + rawReq.trim() : packageSummary)
                : rawReq);
        b.setNotes(str(body.get("notes")));
        b.setStatus("ENQUIRY");
        b.setPaymentStatus("NOT_PAID");
        b.setCreatedAt(LocalDateTime.now());
        b.setUpdatedAt(LocalDateTime.now());
        CategoryVendorBooking saved = bookingRepository.save(b);

        String enqTitle = "PRODUCTION_HOUSE".equals(resolvedReqModule)
                ? "New Production Request (" + saved.getBookingCode() + ")"
                : ("CASTING".equals(resolvedReqModule)
                        ? "New Casting Request (" + saved.getBookingCode() + ")"
                        : "New Event Enquiry (" + saved.getBookingCode() + ")");
        String senderSuffix = "PRODUCTION_HOUSE".equals(resolvedReqModule) ? " (Production Company)"
                : ("CASTING".equals(resolvedReqModule) ? " (Casting Company)" : "");
        createNotification(vendor, "NEW_SERVICE_ENQUIRY",
                enqTitle,
                b.getCustomerName() + senderSuffix + " sent an enquiry for " + saved.getEventName() + " on " + eventDate + ".");
        auditLogService.record(organizer, "ENQUIRY_CREATED", "CATEGORY_VENDOR", saved.getId(), null, "ENQUIRY",
                "Organizer sent enquiry " + saved.getBookingCode() + " to vendor #" + vendor.getId());
        return toBookingMap(saved);
    }

    @Transactional(readOnly = true)
    public long countVendorRequestsByModule(UserAccount vendor, String module) {
        if (vendor == null || !isNotBlank(module)) return 0L;
        String target = module.trim().toUpperCase(Locale.ROOT);
        return bookingRepository.findByVendorOrderByIdDesc(vendor).stream()
                .filter(b -> {
                    String mod = isNotBlank(b.getRequestingModule())
                            ? b.getRequestingModule().trim().toUpperCase(Locale.ROOT)
                            : (b.getOrganizer() != null && b.getOrganizer().getRole() != null ? b.getOrganizer().getRole().name() : "");
                    return target.equals(mod);
                })
                .count();
    }

    public List<Map<String, Object>> listOrganizerServiceBookings(UserAccount organizer) {
        return bookingRepository.findByOrganizerOrderByIdDesc(organizer).stream().map(this::toBookingMap).toList();
    }

    public List<Map<String, Object>> listServiceBookingsByEvent(Long eventId) {
        return bookingRepository.findByEventIdOrderByIdDesc(eventId).stream().map(this::toBookingMap).toList();
    }

    public Map<String, Object> getEventVendorSummary(UserAccount organizer, Long eventId) {
        eventRepository.findByIdAndOrganizer(eventId, organizer)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
        List<CategoryVendorBooking> bks = bookingRepository.findByEventIdOrderByIdDesc(eventId);
        List<CategoryVendorQuotation> qtns = quotationRepository.findByOrganizerIdOrderByIdDesc(organizer.getId()).stream()
                .filter(q -> eventId.equals(q.getEventId()))
                .toList();
        BigDecimal pendingPay = BigDecimal.ZERO;
        for (CategoryVendorBooking b : bks) {
            for (PlatformPaymentRecord pr : platformPaymentRepository.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CATEGORY_VENDOR_BOOKING", b.getId())) {
                if (pr.getPendingAmount() != null) pendingPay = pendingPay.add(pr.getPendingAmount());
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("eventId", eventId);
        m.put("totalVendorEnquiries", bks.size());
        m.put("pendingQuotations", qtns.stream().filter(q -> "SENT".equals(q.getStatus()) || "VIEWED".equals(q.getStatus())).count());
        m.put("acceptedQuotations", qtns.stream().filter(q -> "ACCEPTED".equals(q.getStatus())).count());
        m.put("confirmedVendorBookings", bks.stream().filter(b -> "CONFIRMED".equals(b.getStatus()) || "IN_PROGRESS".equals(b.getStatus())).count());
        m.put("completedVendorServices", bks.stream().filter(b -> "COMPLETED".equals(b.getStatus())).count());
        m.put("pendingPayments", pendingPay);
        return m;
    }

    public List<Map<String, Object>> listOrganizerServiceQuotations(UserAccount organizer) {
        return quotationRepository.findByOrganizerIdOrderByIdDesc(organizer.getId()).stream()
                .filter(q -> !"DRAFT".equals(q.getStatus()))
                .map(this::toQuotationMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> respondToServiceQuotation(UserAccount organizer, Long quotationId, String actionRaw, String note) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", actionRaw);
        body.put("note", note);
        return respondToServiceQuotation(organizer, quotationId, body);
    }

    @Transactional
    public Map<String, Object> respondToServiceQuotation(UserAccount organizer, Long quotationId, Map<String, Object> body) {
        CategoryVendorQuotation q = quotationRepository.findByIdAndOrganizerId(quotationId, organizer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quotation not found."));
        String actionRaw = body.get("action") == null ? "" : String.valueOf(body.get("action"));
        String note = body.get("note") == null ? null : String.valueOf(body.get("note"));
        String action = actionRaw.trim().toUpperCase();

        if ("REJECTED".equals(q.getStatus()) || "DECLINED".equals(q.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Quotation is already " + q.getStatus() + ".");
        }

        if ("HOLD".equals(action) || "ON_HOLD".equals(action)) {
            CategoryVendorBooking b = q.getBookingId() != null ? bookingRepository.findById(q.getBookingId()).orElse(null) : null;
            if (b != null) {
                List<PlatformPaymentRecord> recs = platformPaymentRepository
                        .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CATEGORY_VENDOR_BOOKING", b.getId());
                if (!recs.isEmpty() && "PAID".equalsIgnoreCase(recs.get(0).getPaymentStatus())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Fully paid booking cannot be placed on Hold.");
                }
                b.setStatus("ON_HOLD");
                b.setQuotedAmount(q.getGrandTotal());
                if (isNotBlank(note)) b.setVendorReply(note.trim());
                b.setUpdatedAt(LocalDateTime.now());
                bookingRepository.save(b);
            }
            String prev = q.getStatus();
            q.setStatus("ON_HOLD");
            q.setRevisionNote(isNotBlank(note) ? note.trim() : "Placed on Hold by Client");
            q.setUpdatedAt(LocalDateTime.now());
            quotationRepository.save(q);
            createNotification(q.getVendor(), "QUOTATION_ON_HOLD",
                    "Quotation Placed on Hold (" + q.getQuotationCode() + ")",
                    organizer.getFullName() + " placed " + q.getServiceName() + " quotation (" + q.getQuotationCode() + ") on HOLD."
                            + (isNotBlank(note) ? " Note: " + note.trim() : ""));
            auditLogService.record(organizer, "QUOTATION_ON_HOLD", "CATEGORY_VENDOR", q.getId(), prev, "ON_HOLD",
                    "Placed quotation " + q.getQuotationCode() + " on Hold");
            return toQuotationMap(q);
        }

        if ("ACCEPT".equals(action) || "CONFIRM".equals(action) || "CONFIRM_AND_PAY".equals(action) || "PAY_ADVANCE".equals(action)) {
            BigDecimal payNow = toDecimal(body.get("advancePaidAmount"),
                    body.get("paidAmount") != null ? toDecimal(body.get("paidAmount"), BigDecimal.ZERO) : BigDecimal.ZERO).max(BigDecimal.ZERO);
            String paymentMethod = isNotBlank(str(body.get("paymentMethod")))
                    ? str(body.get("paymentMethod")).trim().toUpperCase()
                    : (payNow.compareTo(BigDecimal.ZERO) > 0 ? "UPI" : "MANUAL_RECORD");

            CategoryVendorBooking b = q.getBookingId() != null ? bookingRepository.findById(q.getBookingId()).orElse(null) : null;
            BigDecimal cumulativePaid = payNow;
            String payStatus = "PENDING";
            if (b != null) {
                if (!"CONFIRMED".equalsIgnoreCase(b.getStatus())) {
                    ensureVendorAvailableForBooking(q.getVendor(), b);
                }
                List<PlatformPaymentRecord> recs = platformPaymentRepository
                        .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CATEGORY_VENDOR_BOOKING", b.getId());
                if (!recs.isEmpty()) {
                    PlatformPaymentRecord existing = recs.get(0);
                    BigDecimal alreadyPaid = existing.getPaidAmount() != null ? existing.getPaidAmount() : BigDecimal.ZERO;
                    cumulativePaid = alreadyPaid.add(payNow);
                    if (cumulativePaid.compareTo(q.getGrandTotal()) > 0) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Total paid amount cannot exceed Grand Total (₹" + q.getGrandTotal() + ").");
                    }
                    payStatus = cumulativePaid.compareTo(q.getGrandTotal()) >= 0 && q.getGrandTotal().compareTo(BigDecimal.ZERO) > 0
                            ? "PAID"
                            : (cumulativePaid.compareTo(BigDecimal.ZERO) > 0 ? "PARTIALLY_PAID" : "PENDING");
                    if (payNow.compareTo(BigDecimal.ZERO) > 0) {
                        String rzpRef = str(body.get("razorpayPaymentId"));
                        if (isNotBlank(rzpRef)) {
                            String baseDesc = isNotBlank(existing.getDescription()) ? existing.getDescription().trim() : ("Service booking " + b.getBookingCode());
                            if (!baseDesc.contains(rzpRef.trim())) {
                                existing.setDescription(truncate(baseDesc + " [Razorpay: " + rzpRef.trim() + "]", 500));
                            }
                        }
                        existing.setPaidAmount(cumulativePaid);
                        existing.setPendingAmount(q.getGrandTotal().subtract(cumulativePaid).max(BigDecimal.ZERO));
                        existing.setPaymentStatus(payStatus);
                        existing.setPaymentMethod(paymentMethod);
                        existing.setPaymentDate(LocalDate.now());
                        existing.setUpdatedAt(LocalDateTime.now());
                        platformPaymentRepository.save(existing);
                    }
                } else {
                    if (payNow.compareTo(q.getGrandTotal()) > 0) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Advance payment cannot exceed Grand Total (₹" + q.getGrandTotal() + ").");
                    }
                    payStatus = payNow.compareTo(q.getGrandTotal()) >= 0 && q.getGrandTotal().compareTo(BigDecimal.ZERO) > 0
                            ? "PAID"
                            : (payNow.compareTo(BigDecimal.ZERO) > 0 ? "PARTIALLY_PAID" : "PENDING");
                    String rzpRef = str(body.get("razorpayPaymentId"));
                    String desc = "Service booking " + b.getBookingCode() + " (" + q.getQuotationCode() + ")"
                            + (isNotBlank(rzpRef) ? " [Razorpay: " + rzpRef.trim() + "]" : "");
                    Map<String, Object> payBody = new LinkedHashMap<>();
                    payBody.put("relatedModule", "CATEGORY_VENDOR_BOOKING");
                    payBody.put("relatedRecordId", b.getId());
                    payBody.put("payerId", organizer.getId());
                    payBody.put("receiverId", q.getVendor().getId());
                    payBody.put("totalAmount", q.getGrandTotal());
                    payBody.put("advanceAmount", q.getAdvanceAmount() != null && q.getAdvanceAmount().compareTo(BigDecimal.ZERO) > 0 ? q.getAdvanceAmount() : payNow);
                    payBody.put("paidAmount", payNow);
                    payBody.put("paymentMethod", paymentMethod);
                    payBody.put("paymentStatus", payStatus);
                    payBody.put("description", truncate(desc, 500));
                    platformPaymentService.createRecord(organizer, payBody);
                }

                BigDecimal advRequired = q.getAdvanceAmount() != null ? q.getAdvanceAmount() : BigDecimal.ZERO;
                boolean advanceSatisfied = cumulativePaid.compareTo(BigDecimal.ZERO) > 0
                        || "CONFIRM_AND_PAY".equals(action)
                        || "PAY_ADVANCE".equals(action)
                        || "CONFIRMED".equalsIgnoreCase(b.getStatus())
                        || advRequired.compareTo(BigDecimal.ZERO) <= 0;
                String nextBookingStatus = advanceSatisfied ? "CONFIRMED" : "ACCEPTED";
                String prevStatusBeforeConfirm = b.getStatus();

                b.setStatus(nextBookingStatus);
                b.setQuotedAmount(q.getGrandTotal());
                b.setAdvancePaid(cumulativePaid);
                b.setPaymentStatus(payStatus);
                if (isNotBlank(note)) b.setVendorReply(note.trim());
                b.setUpdatedAt(LocalDateTime.now());
                bookingRepository.save(b);
                if ("CONFIRMED".equals(nextBookingStatus)) {
                    for (DateRange dr : DateRangeHelper.parseJson(b.getDateRangesJson(), b.getEventDate(), b.getEndDate())) {
                        LocalDate cur = dr.startDate();
                        LocalDate end = dr.effectiveEnd();
                        while (!cur.isAfter(end)) {
                            markAvailabilityStatus(q.getVendor(), cur, "BOOKED", "Confirmed " + b.getBookingCode());
                            cur = cur.plusDays(1);
                        }
                    }
                    if (vendorEnhancementService != null && !"CONFIRMED".equalsIgnoreCase(prevStatusBeforeConfirm)) {
                        vendorEnhancementService.syncInventoryForConfirmedCategoryBooking(b);
                    }
                }

                if (b.getEventId() != null) {
                    BigDecimal finalPaid = cumulativePaid;
                    eventRepository.findByIdAndOrganizer(b.getEventId(), organizer).ifPresent(ev -> {
                        boolean alreadyInBudget = expenseRepository.findByEventAndOrganizerOrderByIdDesc(ev, organizer).stream()
                                .anyMatch(ex -> ex.getTitle() != null && ex.getTitle().contains(b.getBookingCode()));
                        if (!alreadyInBudget) {
                            EventExpense ex = new EventExpense();
                            ex.setOrganizer(organizer);
                            ex.setEvent(ev);
                            ex.setCategory(b.getVendorCategory());
                            ex.setTitle(q.getServiceName() + " (" + b.getBookingCode() + ")");
                            ex.setEstimatedAmount(q.getGrandTotal());
                            ex.setActualAmount(finalPaid.compareTo(BigDecimal.ZERO) > 0 ? finalPaid : (q.getAdvanceAmount() != null ? q.getAdvanceAmount() : BigDecimal.ZERO));
                            ex.setNotes("Confirmed vendor quotation " + q.getQuotationCode());
                            ex.setCreatedAt(LocalDateTime.now());
                            expenseRepository.save(ex);
                        }
                    });
                }
            }
            String prev = q.getStatus();
            q.setStatus("ACCEPTED");
            if (isNotBlank(note)) q.setRevisionNote(note.trim());
            q.setUpdatedAt(LocalDateTime.now());
            quotationRepository.save(q);

            // Keep CategoryVendorInvoice synced with quotation acceptance/payment
            if (q.getGrandTotal() != null && q.getGrandTotal().compareTo(BigDecimal.ZERO) > 0) {
                String invNum = "INV-" + q.getQuotationCode();
                CategoryVendorInvoice inv = invoiceRepository.findByVendorOrderByIdDesc(q.getVendor()).stream()
                        .filter(i -> invNum.equalsIgnoreCase(i.getInvoiceNumber()))
                        .findFirst()
                        .orElseGet(() -> {
                            CategoryVendorInvoice ni = new CategoryVendorInvoice();
                            ni.setVendor(q.getVendor());
                            ni.setInvoiceNumber(invNum);
                            ni.setInvoiceDate(LocalDate.now());
                            ni.setCreatedAt(LocalDateTime.now());
                            return ni;
                        });
                inv.setBookingId(q.getBookingId());
                inv.setCustomerName(q.getCustomerName());
                inv.setCustomerEmail(q.getCustomerEmail());
                inv.setServiceName(q.getServiceName());
                inv.setSubtotal(q.getGrandTotal());
                inv.setTaxAmount(q.getTaxAmount() != null ? q.getTaxAmount() : BigDecimal.ZERO);
                inv.setDiscount(q.getDiscount() != null ? q.getDiscount() : BigDecimal.ZERO);
                inv.setTotalAmount(q.getGrandTotal());
                inv.setPaidAmount(cumulativePaid);
                inv.setPaymentStatus(payStatus);
                invoiceRepository.save(inv);
            }
            String notifyTitle = payNow.compareTo(BigDecimal.ZERO) > 0
                    ? "Booking Confirmed & Payment Received (" + q.getQuotationCode() + ")"
                    : "Quotation Accepted (" + q.getQuotationCode() + ")";
            String notifyMsg = payNow.compareTo(BigDecimal.ZERO) > 0
                    ? organizer.getFullName() + " confirmed booking & paid ₹" + payNow + " via " + paymentMethod
                        + " (Total Paid: ₹" + cumulativePaid + " / ₹" + q.getGrandTotal() + ")."
                    : organizer.getFullName() + " accepted your quotation of ₹" + q.getGrandTotal() + ". Booking is CONFIRMED.";
            createNotification(q.getVendor(), "QUOTATION_ACCEPTED", notifyTitle, notifyMsg);
            auditLogService.record(organizer, "QUOTATION_ACCEPTED", "CATEGORY_VENDOR", q.getId(), prev, "ACCEPTED",
                    "Accepted quotation " + q.getQuotationCode() + " (₹" + q.getGrandTotal() + ", Paid: ₹" + payNow + ")");
        } else if ("REJECT".equals(action) || "DECLINE".equals(action)) {
            q.setStatus("REJECTED");
            if (isNotBlank(note)) q.setRevisionNote(note.trim());
            q.setUpdatedAt(LocalDateTime.now());
            quotationRepository.save(q);
            if (q.getBookingId() != null) {
                bookingRepository.findById(q.getBookingId()).ifPresent(b -> {
                    b.setStatus("REJECTED");
                    b.setUpdatedAt(LocalDateTime.now());
                    bookingRepository.save(b);
                });
            }
            createNotification(q.getVendor(), "QUOTATION_REJECTED",
                    "Quotation Declined (" + q.getQuotationCode() + ")",
                    organizer.getFullName() + " declined quotation " + q.getQuotationCode() + ".");
        } else if ("REVISION".equals(action)) {
            q.setStatus("REVISION_REQUESTED");
            q.setRevisionNote(note);
            q.setUpdatedAt(LocalDateTime.now());
            quotationRepository.save(q);
            createNotification(q.getVendor(), "QUOTATION_REVISION",
                    "Revision Requested (" + q.getQuotationCode() + ")",
                    "Client requested revision: " + (isNotBlank(note) ? note : "Please review pricing/terms."));
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be ACCEPT, CONFIRM_AND_PAY, HOLD, REJECT, or REVISION.");
        }
        return toQuotationMap(q);
    }

    @Transactional
    public void syncBookingPaymentFromRecord(Long paymentRecordId) {
        if (paymentRecordId == null) return;
        platformPaymentRepository.findById(paymentRecordId).ifPresent(pr -> {
            if ("CATEGORY_VENDOR_BOOKING".equalsIgnoreCase(pr.getRelatedModule()) && pr.getRelatedRecordId() != null) {
                bookingRepository.findById(pr.getRelatedRecordId()).ifPresent(b -> {
                    b.setAdvancePaid(pr.getPaidAmount() != null ? pr.getPaidAmount() : BigDecimal.ZERO);
                    b.setPaymentStatus(pr.getPaymentStatus());
                    if ("PAID".equalsIgnoreCase(pr.getPaymentStatus()) || "PARTIALLY_PAID".equalsIgnoreCase(pr.getPaymentStatus())) {
                        if (!"COMPLETED".equalsIgnoreCase(b.getStatus())) {
                            b.setStatus("CONFIRMED");
                        }
                    }
                    b.setUpdatedAt(LocalDateTime.now());
                    bookingRepository.save(b);
                });
            }
        });
    }

    public List<Map<String, Object>> listBookingMessages(UserAccount actor, Long bookingId) {
        CategoryVendorBooking b = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        boolean isVendor = b.getVendor() != null && b.getVendor().getId().equals(actor.getId());
        boolean isOrg = b.getOrganizer() != null && b.getOrganizer().getId().equals(actor.getId());
        if (!isVendor && !isOrg) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        return chatMessageRepository.findByContextTypeAndContextIdOrderBySentAtAsc("CATEGORY_VENDOR_BOOKING", bookingId).stream()
                .map(m -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", m.getId());
                    row.put("senderId", m.getSender().getId());
                    row.put("senderName", m.getSender().getFullName());
                    row.put("messageText", m.getMessageText());
                    row.put("sentAt", m.getSentAt() == null ? "" : m.getSentAt().toString());
                    return row;
                }).toList();
    }

    @Transactional
    public Map<String, Object> sendBookingMessage(UserAccount actor, Long bookingId, String text) {
        if (!isNotBlank(text)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message cannot be empty.");
        CategoryVendorBooking b = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        boolean isVendor = b.getVendor() != null && b.getVendor().getId().equals(actor.getId());
        boolean isOrg = b.getOrganizer() != null && b.getOrganizer().getId().equals(actor.getId());
        if (!isVendor && !isOrg) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        UserAccount recipient = isVendor ? b.getOrganizer() : b.getVendor();
        if (recipient == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No linked recipient for this booking.");

        ChatMessage cm = new ChatMessage();
        cm.setSender(actor);
        cm.setRecipient(recipient);
        cm.setContextType("CATEGORY_VENDOR_BOOKING");
        cm.setContextId(bookingId);
        cm.setMessageText(text.trim());
        cm.setSentAt(LocalDateTime.now());
        ChatMessage saved = chatMessageRepository.save(cm);
        createNotification(recipient, "NEW_MESSAGE",
                "New Message on " + b.getBookingCode(),
                actor.getFullName() + ": " + text.trim());
        return Map.of("id", saved.getId(), "senderName", actor.getFullName(), "messageText", saved.getMessageText(), "sentAt", saved.getSentAt().toString());
    }

    @Transactional
    public Map<String, Object> submitServiceVendorReview(UserAccount organizer, Long bookingId, Map<String, Object> body) {
        CategoryVendorBooking b = bookingRepository.findByIdAndOrganizer(bookingId, organizer)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        if (!"COMPLETED".equals(b.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reviews can only be submitted for COMPLETED bookings.");
        }
        if (reviewRepository.existsByReviewerAndTargetTypeAndBookingId(organizer, "SERVICE_VENDOR", bookingId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reviewed this booking.");
        }
        int rating = toInt(body.get("rating"), 5);
        if (rating < 1 || rating > 5) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be 1 to 5.");
        BookingReview r = new BookingReview();
        r.setReviewer(organizer);
        r.setTargetType("SERVICE_VENDOR");
        r.setTargetId(b.getVendor().getId());
        r.setBookingId(bookingId);
        r.setRating(rating);
        r.setTitle(isNotBlank(str(body.get("title"))) ? str(body.get("title")).trim() : "Service Review");
        r.setDescription(str(body.get("description")));
        r.setCreatedAt(LocalDateTime.now());
        BookingReview saved = reviewRepository.save(r);
        createNotification(b.getVendor(), "NEW_REVIEW",
                "New " + rating + "★ Review Received",
                organizer.getFullName() + " reviewed booking " + b.getBookingCode() + ".");
        return Map.of("id", saved.getId(), "rating", saved.getRating(), "title", saved.getTitle());
    }

    @Transactional
    public Map<String, Object> payServiceBookingAdvance(UserAccount organizer, Long bookingId, Map<String, Object> body) {
        CategoryVendorBooking b = bookingRepository.findByIdAndOrganizer(bookingId, organizer)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        CategoryVendorQuotation linkedQ = quotationRepository.findByVendorOrderByIdDesc(b.getVendor()).stream()
                .filter(q -> Objects.equals(q.getBookingId(), b.getId()))
                .findFirst().orElse(null);

        BigDecimal total = b.getQuotedAmount() != null && b.getQuotedAmount().compareTo(BigDecimal.ZERO) > 0
                ? b.getQuotedAmount()
                : (linkedQ != null && linkedQ.getGrandTotal() != null ? linkedQ.getGrandTotal() : BigDecimal.ZERO);
        BigDecimal alreadyPaid = b.getAdvancePaid() != null ? b.getAdvancePaid() : BigDecimal.ZERO;
        BigDecimal defaultAdv = linkedQ != null && linkedQ.getAdvanceAmount() != null && linkedQ.getAdvanceAmount().compareTo(BigDecimal.ZERO) > 0
                ? linkedQ.getAdvanceAmount()
                : total;
        BigDecimal payNow = toDecimal(body != null ? body.get("advancePaidAmount") : null, defaultAdv).max(BigDecimal.ZERO);
        if (payNow.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Advance payment amount must be greater than 0.");
        }
        BigDecimal newPaid = alreadyPaid.add(payNow);
        if (total.compareTo(BigDecimal.ZERO) > 0 && newPaid.compareTo(total) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Advance payment cannot exceed total amount (₹" + total + ").");
        }
        ensureVendorAvailableForBooking(b.getVendor(), b);

        String method = body != null && isNotBlank(str(body.get("paymentMethod")))
                ? str(body.get("paymentMethod")).trim().toUpperCase() : "UPI";
        String rzpRef = body != null ? str(body.get("razorpayPaymentId")) : null;
        String payStatus = total.compareTo(BigDecimal.ZERO) > 0 && newPaid.compareTo(total) >= 0 ? "PAID" : "PARTIALLY_PAID";

        List<PlatformPaymentRecord> recs = platformPaymentRepository
                .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CATEGORY_VENDOR_BOOKING", b.getId());
        if (!recs.isEmpty()) {
            PlatformPaymentRecord pr = recs.get(0);
            pr.setPaidAmount(newPaid);
            pr.setPendingAmount(total.subtract(newPaid).max(BigDecimal.ZERO));
            pr.setPaymentStatus(payStatus);
            pr.setPaymentMethod(method);
            pr.setPaymentDate(LocalDate.now());
            pr.setUpdatedAt(LocalDateTime.now());
            platformPaymentRepository.save(pr);
        } else {
            Map<String, Object> payBody = new LinkedHashMap<>();
            payBody.put("relatedModule", "CATEGORY_VENDOR_BOOKING");
            payBody.put("relatedRecordId", b.getId());
            payBody.put("payerId", organizer.getId());
            payBody.put("receiverId", b.getVendor().getId());
            payBody.put("totalAmount", total);
            payBody.put("advanceAmount", payNow);
            payBody.put("paidAmount", newPaid);
            payBody.put("paymentMethod", method);
            payBody.put("paymentStatus", payStatus);
            payBody.put("description", truncate("Advance payment for " + b.getBookingCode() + (isNotBlank(rzpRef) ? " [Razorpay: " + rzpRef.trim() + "]" : ""), 500));
            platformPaymentService.createRecord(organizer, payBody);
        }

        b.setStatus("CONFIRMED");
        b.setQuotedAmount(total);
        b.setAdvancePaid(newPaid);
        b.setPaymentStatus(payStatus);
        b.setUpdatedAt(LocalDateTime.now());
        CategoryVendorBooking saved = bookingRepository.save(b);

        for (DateRange dr : DateRangeHelper.parseJson(saved.getDateRangesJson(), saved.getEventDate(), saved.getEndDate())) {
            LocalDate cur = dr.startDate();
            LocalDate end = dr.effectiveEnd();
            while (!cur.isAfter(end)) {
                markAvailabilityStatus(saved.getVendor(), cur, "BOOKED", "Confirmed " + saved.getBookingCode());
                cur = cur.plusDays(1);
            }
        }
        if (vendorEnhancementService != null) {
            vendorEnhancementService.syncInventoryForConfirmedCategoryBooking(saved);
        }
        if (linkedQ != null && !"ACCEPTED".equalsIgnoreCase(linkedQ.getStatus())) {
            linkedQ.setStatus("ACCEPTED");
            linkedQ.setUpdatedAt(LocalDateTime.now());
            quotationRepository.save(linkedQ);
        }

        createNotification(saved.getVendor(), "BOOKING_CONFIRMED",
                "Advance Paid & Booking Confirmed (" + saved.getBookingCode() + ")",
                organizer.getFullName() + " paid ₹" + payNow + " advance via " + method + ". Date is now CONFIRMED.");
        createNotification(organizer, "BOOKING_CONFIRMED",
                "Booking Confirmed (" + saved.getBookingCode() + ")",
                "Your advance payment of ₹" + payNow + " is received and your booking is CONFIRMED.");
        return toBookingMap(saved);
    }

    @Transactional
    public Map<String, Object> raiseServiceBookingBalance(UserAccount vendor, Long bookingId, Map<String, Object> body) {
        CategoryVendorBooking b = bookingRepository.findByIdAndVendor(bookingId, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        String st = b.getStatus() == null ? "" : b.getStatus().toUpperCase();
        if (!Set.of("CONFIRMED", "IN_PROGRESS").contains(st)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Balance can only be raised for CONFIRMED or IN_PROGRESS bookings.");
        }
        BigDecimal total = b.getQuotedAmount() != null ? b.getQuotedAmount() : BigDecimal.ZERO;
        BigDecimal paid = b.getAdvancePaid() != null ? b.getAdvancePaid() : BigDecimal.ZERO;
        BigDecimal remaining = total.subtract(paid).max(BigDecimal.ZERO);
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No balance remaining on this booking.");
        }
        b.setPaymentStatus("BALANCE_REQUESTED");
        String note = body != null ? str(body.get("note")) : null;
        b.setVendorReply(isNotBlank(note) ? note.trim() : ("Balance payment of ₹" + remaining + " requested after event completion."));
        b.setUpdatedAt(LocalDateTime.now());
        CategoryVendorBooking saved = bookingRepository.save(b);

        List<PlatformPaymentRecord> recs = platformPaymentRepository
                .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CATEGORY_VENDOR_BOOKING", b.getId());
        if (!recs.isEmpty()) {
            PlatformPaymentRecord pr = recs.get(0);
            pr.setPaymentStatus("BALANCE_REQUESTED");
            pr.setUpdatedAt(LocalDateTime.now());
            platformPaymentRepository.save(pr);
        }

        if (saved.getOrganizer() != null) {
            String svcLabel = saved.getServiceItem() != null ? saved.getServiceItem().getServiceName() : saved.getVendorCategory();
            createNotification(saved.getOrganizer(), "BALANCE_REQUESTED",
                    "Balance Payment Requested (" + saved.getBookingCode() + ")",
                    vendor.getFullName() + " raised a balance request of ₹" + remaining + " for " + svcLabel + ". Please pay balance to mark booking COMPLETED.");
        }
        return toBookingMap(saved);
    }

    @Transactional
    public Map<String, Object> payServiceBookingBalance(UserAccount organizer, Long bookingId, Map<String, Object> body) {
        CategoryVendorBooking b = bookingRepository.findByIdAndOrganizer(bookingId, organizer)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        BigDecimal total = b.getQuotedAmount() != null ? b.getQuotedAmount() : BigDecimal.ZERO;
        BigDecimal paid = b.getAdvancePaid() != null ? b.getAdvancePaid() : BigDecimal.ZERO;
        BigDecimal remaining = total.subtract(paid).max(BigDecimal.ZERO);
        if (remaining.compareTo(BigDecimal.ZERO) <= 0) {
            b.setPaymentStatus("PAID");
            b.setStatus("COMPLETED");
            b.setUpdatedAt(LocalDateTime.now());
            return toBookingMap(bookingRepository.save(b));
        }
        BigDecimal payNow = toDecimal(body != null ? body.get("amount") : null, remaining).max(BigDecimal.ZERO);
        if (payNow.compareTo(BigDecimal.ZERO) <= 0 || payNow.compareTo(remaining) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Balance payment must be between ₹1 and ₹" + remaining + ".");
        }
        BigDecimal newPaid = paid.add(payNow);
        boolean fullyPaid = newPaid.compareTo(total) >= 0;
        String payStatus = fullyPaid ? "PAID" : "PARTIALLY_PAID";
        String method = body != null && isNotBlank(str(body.get("paymentMethod")))
                ? str(body.get("paymentMethod")).trim().toUpperCase() : "UPI";
        String rzpRef = body != null ? str(body.get("razorpayPaymentId")) : null;

        List<PlatformPaymentRecord> recs = platformPaymentRepository
                .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CATEGORY_VENDOR_BOOKING", b.getId());
        if (!recs.isEmpty()) {
            PlatformPaymentRecord pr = recs.get(0);
            pr.setPaidAmount(newPaid);
            pr.setPendingAmount(total.subtract(newPaid).max(BigDecimal.ZERO));
            pr.setPaymentStatus(payStatus);
            pr.setPaymentMethod(method);
            pr.setPaymentDate(LocalDate.now());
            pr.setUpdatedAt(LocalDateTime.now());
            platformPaymentRepository.save(pr);
        } else {
            Map<String, Object> payBody = new LinkedHashMap<>();
            payBody.put("relatedModule", "CATEGORY_VENDOR_BOOKING");
            payBody.put("relatedRecordId", b.getId());
            payBody.put("payerId", organizer.getId());
            payBody.put("receiverId", b.getVendor().getId());
            payBody.put("totalAmount", total);
            payBody.put("advanceAmount", paid);
            payBody.put("paidAmount", newPaid);
            payBody.put("paymentMethod", method);
            payBody.put("paymentStatus", payStatus);
            payBody.put("description", truncate("Balance payment for " + b.getBookingCode() + (isNotBlank(rzpRef) ? " [Razorpay: " + rzpRef.trim() + "]" : ""), 500));
            platformPaymentService.createRecord(organizer, payBody);
        }

        b.setAdvancePaid(newPaid);
        b.setPaymentStatus(payStatus);
        if (fullyPaid) {
            b.setStatus("COMPLETED");
            if (vendorEnhancementService != null) {
                vendorEnhancementService.releaseInventoryForCategoryBooking(b);
            }
        }
        b.setUpdatedAt(LocalDateTime.now());
        CategoryVendorBooking saved = bookingRepository.save(b);

        if (fullyPaid && saved.getEventId() != null) {
            eventRepository.findByIdAndOrganizer(saved.getEventId(), organizer).ifPresent(ev -> {
                expenseRepository.findByEventAndOrganizerOrderByIdDesc(ev, organizer).stream()
                        .filter(ex -> ex.getTitle() != null && ex.getTitle().contains(saved.getBookingCode()))
                        .findFirst()
                        .ifPresent(ex -> {
                            ex.setActualAmount(newPaid);
                            expenseRepository.save(ex);
                        });
            });
        }

        createNotification(saved.getVendor(), fullyPaid ? "BOOKING_COMPLETED" : "BALANCE_PAID",
                (fullyPaid ? "Balance Paid & Booking Completed (" : "Balance Payment Received (") + saved.getBookingCode() + ")",
                organizer.getFullName() + " paid ₹" + payNow + " via " + method + (fullyPaid ? ". Booking is now COMPLETED!" : "."));
        createNotification(organizer, fullyPaid ? "BOOKING_COMPLETED" : "BALANCE_PAID",
                (fullyPaid ? "Booking Completed (" : "Balance Payment Recorded (") + saved.getBookingCode() + ")",
                "₹" + payNow + " balance payment recorded." + (fullyPaid ? " You can now submit your Review & Rating!" : ""));
        return toBookingMap(saved);
    }

    public List<Map<String, Object>> listVendorReviews(UserAccount vendor) {
        return reviewRepository.findByTargetTypeAndTargetIdOrderByIdDesc("SERVICE_VENDOR", vendor.getId()).stream()
                .map(r -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", r.getId());
                    m.put("rating", r.getRating());
                    m.put("title", r.getTitle());
                    m.put("description", r.getDescription());
                    m.put("reviewerName", r.getReviewer().getFullName());
                    m.put("createdAt", r.getCreatedAt() == null ? "" : r.getCreatedAt().toString());
                    return m;
                }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listVendorNotifications(UserAccount vendor) {
        return notificationRepository.findByRecipientOrderByCreatedAtDesc(vendor).stream()
                .map(n -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", n.getId());
                    m.put("type", n.getType());
                    m.put("title", n.getTitle());
                    m.put("message", n.getMessage());
                    m.put("read", n.isReadFlag());
                    m.put("createdAt", n.getCreatedAt() == null ? "" : n.getCreatedAt().toString());
                    return m;
                }).toList();
    }

    @Transactional
    public void markVendorNotificationRead(UserAccount vendor, Long id) {
        notificationRepository.findById(id).ifPresent(n -> {
            if (n.getRecipient() != null && n.getRecipient().getId().equals(vendor.getId())) {
                n.setReadFlag(true);
                notificationRepository.save(n);
            }
        });
    }

    private void ensureVendorAvailableForBooking(UserAccount vendor, CategoryVendorBooking b) {
        List<DateRange> targetRanges = DateRangeHelper.parseJson(b.getDateRangesJson(), b.getEventDate(), b.getEndDate());
        if (targetRanges.isEmpty() && b.getEventDate() != null) {
            targetRanges = List.of(new DateRange(b.getEventDate(), b.getEventDate()));
        }
        List<CategoryVendorBooking> allVendorBookings = bookingRepository.findByVendorOrderByIdDesc(vendor);
        for (DateRange dr : targetRanges) {
            LocalDate cur = dr.startDate();
            LocalDate end = dr.effectiveEnd();
            while (!cur.isAfter(end)) {
                final LocalDate checkDate = cur;
                availabilityRepository.findByVendorAndAvailableDate(vendor, checkDate).ifPresent(av -> {
                    if ("BLOCKED".equals(av.getStatus())) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Date " + checkDate + " is blocked in your calendar.");
                    }
                });
                if (b.getServiceItem() != null) {
                    long sameDateCount = allVendorBookings.stream()
                            .filter(x -> !x.getId().equals(b.getId()) && x.getServiceItem() != null
                                    && x.getServiceItem().getId().equals(b.getServiceItem().getId())
                                    && ("CONFIRMED".equals(x.getStatus()) || "IN_PROGRESS".equals(x.getStatus()))
                                    && bookingCoversDate(x, checkDate))
                            .count();
                    int qty = b.getServiceItem().getQuantity() == null ? 1 : b.getServiceItem().getQuantity();
                    if (sameDateCount >= qty) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                                "Inventory/slot limit reached for " + b.getServiceItem().getServiceName() + " on " + checkDate);
                    }
                } else {
                    boolean alreadyBooked = allVendorBookings.stream()
                            .anyMatch(x -> !x.getId().equals(b.getId())
                                    && ("CONFIRMED".equals(x.getStatus()) || "IN_PROGRESS".equals(x.getStatus()))
                                    && bookingCoversDate(x, checkDate));
                    if (alreadyBooked) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                                "Double booking prevented: you already have a confirmed booking on " + checkDate + ".");
                    }
                }
                cur = cur.plusDays(1);
            }
        }
    }

    private boolean bookingCoversDate(CategoryVendorBooking x, LocalDate date) {
        List<DateRange> ranges = DateRangeHelper.parseJson(x.getDateRangesJson(), x.getEventDate(), x.getEndDate());
        if (ranges.isEmpty()) {
            return date.equals(x.getEventDate());
        }
        return ranges.stream().anyMatch(dr -> !date.isBefore(dr.startDate()) && !date.isAfter(dr.effectiveEnd()));
    }

    private void markAvailabilityStatus(UserAccount vendor, LocalDate date, String status, String note) {
        CategoryVendorAvailability av = availabilityRepository.findByVendorAndAvailableDate(vendor, date)
                .orElseGet(CategoryVendorAvailability::new);
        av.setVendor(vendor);
        av.setAvailableDate(date);
        av.setStatus(status);
        av.setNote(note);
        av.setUpdatedAt(LocalDateTime.now());
        availabilityRepository.save(av);
    }

    private void releaseAvailabilityIfUnused(UserAccount vendor, LocalDate date, Long excludeId) {
        boolean anyOther = bookingRepository.findByVendorOrderByIdDesc(vendor).stream()
                .anyMatch(x -> !x.getId().equals(excludeId) && date.equals(x.getEventDate())
                        && ("CONFIRMED".equals(x.getStatus()) || "IN_PROGRESS".equals(x.getStatus())));
        if (!anyOther) {
            availabilityRepository.findByVendorAndAvailableDate(vendor, date).ifPresent(av -> {
                if ("BOOKED".equals(av.getStatus())) {
                    av.setStatus("AVAILABLE");
                    av.setNote("Released after cancellation");
                    av.setUpdatedAt(LocalDateTime.now());
                    availabilityRepository.save(av);
                }
            });
        }
    }

    private void createNotification(UserAccount recipient, String type, String title, String message) {
        if (recipient == null) return;
        VendorNotification n = new VendorNotification(recipient, title, message, type, null);
        notificationRepository.save(n);
    }

    private static String storeFile(MultipartFile file, Path targetDir) throws IOException {
        Files.createDirectories(targetDir);
        String original = file.getOriginalFilename() == null ? "file" : Path.of(file.getOriginalFilename()).getFileName().toString();
        String safeName = UUID.randomUUID() + "_" + original.replaceAll("[^a-zA-Z0-9._-]", "_");
        Files.copy(file.getInputStream(), targetDir.resolve(safeName), StandardCopyOption.REPLACE_EXISTING);
        return safeName;
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static boolean isNotBlank(String s) { return s != null && !s.trim().isEmpty(); }
    private static String truncate(String s, int maxLen) { return (s == null || s.length() <= maxLen) ? s : s.substring(0, maxLen); }
    private static Integer toInt(Object o, Integer def) { return (o == null || String.valueOf(o).isBlank()) ? def : Integer.parseInt(String.valueOf(o).trim()); }
    private static Long toLong(Object o) { return (o == null || String.valueOf(o).isBlank()) ? null : Long.parseLong(String.valueOf(o).trim()); }
    private static BigDecimal toDecimal(Object o, BigDecimal def) { return (o == null || String.valueOf(o).isBlank()) ? def : new BigDecimal(String.valueOf(o).trim()); }
}
