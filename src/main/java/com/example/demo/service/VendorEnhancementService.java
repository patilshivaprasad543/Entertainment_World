package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.util.SimplePdfGenerator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class VendorEnhancementService {

    private final VendorComboPackageRepository comboRepository;
    private final VendorBookingAgreementRepository agreementRepository;
    private final VendorBookingExecutionRepository executionRepository;
    private final VendorPromotionRuleRepository promotionRepository;
    private final VendorTeamMemberRepository teamRepository;
    private final VendorInventoryItemRepository inventoryRepository;
    private final VenueBookingRepository venueBookingRepository;
    private final CategoryVendorBookingRepository categoryBookingRepository;
    private final BookingReviewRepository reviewRepository;
    private final VenueRepository venueRepository;
    private final UserAccountRepository userAccountRepository;
    private final VendorNotificationRepository notificationRepository;
    private final ObjectMapper objectMapper;

    public VendorEnhancementService(
            VendorComboPackageRepository comboRepository,
            VendorBookingAgreementRepository agreementRepository,
            VendorBookingExecutionRepository executionRepository,
            VendorPromotionRuleRepository promotionRepository,
            VendorTeamMemberRepository teamRepository,
            VendorInventoryItemRepository inventoryRepository,
            VenueBookingRepository venueBookingRepository,
            CategoryVendorBookingRepository categoryBookingRepository,
            BookingReviewRepository reviewRepository,
            VenueRepository venueRepository,
            UserAccountRepository userAccountRepository,
            VendorNotificationRepository notificationRepository,
            ObjectMapper objectMapper
    ) {
        this.comboRepository = comboRepository;
        this.agreementRepository = agreementRepository;
        this.executionRepository = executionRepository;
        this.promotionRepository = promotionRepository;
        this.teamRepository = teamRepository;
        this.inventoryRepository = inventoryRepository;
        this.venueBookingRepository = venueBookingRepository;
        this.categoryBookingRepository = categoryBookingRepository;
        this.reviewRepository = reviewRepository;
        this.venueRepository = venueRepository;
        this.userAccountRepository = userAccountRepository;
        this.notificationRepository = notificationRepository;
        this.objectMapper = objectMapper;
    }

    // ==================== 1. COMBO PACKAGE BUILDER ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCombos(UserAccount vendor) {
        return comboRepository.findByVendorOrderByIdDesc(vendor).stream().map(this::toComboMap).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPublicCombosForVendor(Long vendorId) {
        UserAccount vendor = userAccountRepository.findById(vendorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor not found."));
        LocalDate today = LocalDate.now();
        return comboRepository.findByVendorAndActiveTrueOrderByIdDesc(vendor).stream()
                .filter(c -> c.getValidUntil() == null || !c.getValidUntil().isBefore(today))
                .map(this::toComboMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> saveCombo(UserAccount vendor, Map<String, Object> body) {
        Long id = body.get("id") != null && !String.valueOf(body.get("id")).isBlank()
                ? Long.valueOf(String.valueOf(body.get("id"))) : null;
        VendorComboPackage c = id != null
                ? comboRepository.findByIdAndVendor(id, vendor)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Combo package not found."))
                : new VendorComboPackage();

        String name = str(body.get("packageName"));
        if (name.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Combo package name is required.");

        BigDecimal reg = toDecimal(body.get("regularTotalPrice"), BigDecimal.ZERO).max(BigDecimal.ZERO);
        BigDecimal combo = toDecimal(body.get("comboPrice"), reg).max(BigDecimal.ZERO);
        if (combo.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Combo price must be greater than 0.");
        }
        int discPct = 0;
        if (reg.compareTo(BigDecimal.ZERO) > 0 && combo.compareTo(reg) < 0) {
            discPct = reg.subtract(combo).multiply(BigDecimal.valueOf(100))
                    .divide(reg, 0, RoundingMode.HALF_UP).intValue();
        }

        c.setVendor(vendor);
        c.setPackageName(name);
        c.setDescription(str(body.get("description")));
        c.setIncludedCategoriesJson(writeJson(asStringList(body.get("includedCategories"))));
        c.setIncludedListingTitlesJson(writeJson(asStringList(body.get("includedListingTitles"))));
        c.setRegularTotalPrice(reg.compareTo(BigDecimal.ZERO) > 0 ? reg : combo);
        c.setComboPrice(combo);
        c.setDiscountPercent(discPct);
        String validRaw = str(body.get("validUntil"));
        c.setValidUntil(validRaw.isBlank() ? null : LocalDate.parse(validRaw));
        c.setActive(body.get("active") == null || Boolean.parseBoolean(String.valueOf(body.get("active"))));
        if (c.getCreatedAt() == null) c.setCreatedAt(LocalDateTime.now());
        c.setUpdatedAt(LocalDateTime.now());
        return toComboMap(comboRepository.save(c));
    }

    @Transactional
    public Map<String, Object> toggleCombo(UserAccount vendor, Long id) {
        VendorComboPackage c = comboRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Combo package not found."));
        c.setActive(!c.isActive());
        c.setUpdatedAt(LocalDateTime.now());
        return toComboMap(comboRepository.save(c));
    }

    @Transactional
    public void deleteCombo(UserAccount vendor, Long id) {
        VendorComboPackage c = comboRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Combo package not found."));
        comboRepository.delete(c);
    }

    // ==================== 2. DIGITAL AGREEMENTS & E-SIGN ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listVendorAgreements(UserAccount vendor) {
        return agreementRepository.findByVendorOrderByIdDesc(vendor).stream().map(this::toAgreementMap).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listClientAgreements(UserAccount client) {
        return agreementRepository.findByClientOrderByIdDesc(client).stream().map(this::toAgreementMap).toList();
    }

    @Transactional
    public Map<String, Object> generateAgreement(UserAccount vendor, Map<String, Object> body) {
        String src = str(body.get("bookingSource")).toUpperCase();
        if (src.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "bookingSource is required.");
        if (body.get("bookingId") == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "bookingId is required.");
        Long bookingId = Long.valueOf(String.valueOf(body.get("bookingId")));

        VendorBookingAgreement existing = agreementRepository.findByBookingSourceAndBookingId(src, bookingId).orElse(null);
        if (existing != null) {
            if (!existing.getVendor().getId().equals(vendor.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
            }
            if (!str(body.get("termsText")).isBlank()) existing.setTermsText(str(body.get("termsText")));
            if (!str(body.get("cancellationPolicy")).isBlank()) existing.setCancellationPolicy(str(body.get("cancellationPolicy")));
            existing.setUpdatedAt(LocalDateTime.now());
            return toAgreementMap(agreementRepository.save(existing));
        }

        UserAccount client = null;
        String bookingCode;
        String title;
        String defaultTerms;
        if ("VENUE_BOOKING".equals(src)) {
            VenueBooking vb = venueBookingRepository.findByIdAndVendor(bookingId, vendor)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue booking not found."));
            client = vb.getRequester();
            bookingCode = vb.getBookingCode();
            title = "Venue Service Agreement — " + (vb.getVenue() != null ? vb.getVenue().getVenueName() : bookingCode);
            defaultTerms = "Vendor agrees to deliver venue & agreed facilities for " + bookingCode
                    + " on " + vb.getEventDate() + " for ₹" + vb.getTotalAmount() + ". Balance payable upon completion.";
        } else if ("CATEGORY_BOOKING".equals(src)) {
            CategoryVendorBooking cb = categoryBookingRepository.findByIdAndVendor(bookingId, vendor)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Service booking not found."));
            client = cb.getOrganizer();
            bookingCode = cb.getBookingCode();
            String svcName = cb.getServiceItem() != null ? cb.getServiceItem().getServiceName() : cb.getVendorCategory();
            title = "Service Agreement — " + svcName + " (" + bookingCode + ")";
            defaultTerms = "Vendor agrees to deliver " + svcName + " on " + cb.getEventDate()
                    + " for ₹" + (cb.getQuotedAmount() != null ? cb.getQuotedAmount() : BigDecimal.ZERO)
                    + ". Advance secures booking date; balance due upon completion.";
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid bookingSource.");
        }

        VendorBookingAgreement ag = new VendorBookingAgreement();
        ag.setAgreementCode("AGR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        ag.setVendor(vendor);
        ag.setClient(client);
        ag.setBookingSource(src);
        ag.setBookingId(bookingId);
        ag.setBookingCode(bookingCode);
        ag.setTitle(!str(body.get("title")).isBlank() ? str(body.get("title")) : title);
        ag.setTermsText(!str(body.get("termsText")).isBlank() ? str(body.get("termsText")) : defaultTerms);
        ag.setCancellationPolicy(!str(body.get("cancellationPolicy")).isBlank()
                ? str(body.get("cancellationPolicy"))
                : "Free reschedule 15+ days prior. Advance non-refundable within 7 days of event.");
        ag.setStatus("DRAFT");
        ag.setCreatedAt(LocalDateTime.now());
        ag.setUpdatedAt(LocalDateTime.now());
        return toAgreementMap(agreementRepository.save(ag));
    }

    @Transactional
    public Map<String, Object> signAgreementAsVendor(UserAccount vendor, Long id) {
        VendorBookingAgreement ag = agreementRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Agreement not found."));
        ag.setVendorSigned(true);
        ag.setVendorSignedAt(LocalDateTime.now());
        ag.setStatus(ag.isClientSigned() ? "FULLY_EXECUTED" : "VENDOR_SIGNED");
        ag.setUpdatedAt(LocalDateTime.now());
        VendorBookingAgreement saved = agreementRepository.save(ag);
        if (saved.getClient() != null) {
            notificationRepository.save(new VendorNotification(
                    saved.getClient(),
                    "Vendor Signed Agreement (" + saved.getAgreementCode() + ")",
                    vendor.getFullName() + " signed agreement for " + saved.getBookingCode() + ". Please review and e-sign.",
                    "AGREEMENT_SIGNED",
                    saved.getId()
            ));
        }
        return toAgreementMap(saved);
    }

    @Transactional
    public Map<String, Object> signAgreementAsClient(UserAccount client, Long id) {
        VendorBookingAgreement ag = agreementRepository.findByIdAndClient(id, client)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Agreement not found."));
        ag.setClientSigned(true);
        ag.setClientSignedAt(LocalDateTime.now());
        ag.setStatus(ag.isVendorSigned() ? "FULLY_EXECUTED" : "CLIENT_SIGNED");
        ag.setUpdatedAt(LocalDateTime.now());
        VendorBookingAgreement saved = agreementRepository.save(ag);
        notificationRepository.save(new VendorNotification(
                saved.getVendor(),
                "Client Signed Agreement (" + saved.getAgreementCode() + ")",
                client.getFullName() + " signed agreement " + saved.getAgreementCode() + " (" + saved.getStatus() + ").",
                "AGREEMENT_SIGNED",
                saved.getId()
        ));
        return toAgreementMap(saved);
    }

    @Transactional(readOnly = true)
    public byte[] generateAgreementPdf(UserAccount actor, Long id) {
        VendorBookingAgreement ag = agreementRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Agreement not found."));
        boolean authorized = ag.getVendor().getId().equals(actor.getId())
                || (ag.getClient() != null && ag.getClient().getId().equals(actor.getId()));
        if (!authorized) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        return SimplePdfGenerator.buildSimplePdf("Entertainment World - Service Agreement", List.of(
                "Agreement Code   : " + ag.getAgreementCode(),
                "Booking Ref      : " + ag.getBookingCode() + " (" + ag.getBookingSource() + ")",
                "Title            : " + ag.getTitle(),
                "Vendor           : " + ag.getVendor().getFullName() + (ag.isVendorSigned() ? " [SIGNED]" : " [PENDING]"),
                "Client           : " + (ag.getClient() != null ? ag.getClient().getFullName() : "Client") + (ag.isClientSigned() ? " [SIGNED]" : " [PENDING]"),
                "Status           : " + ag.getStatus(),
                "------------------------------------------------------------",
                "Terms            : " + str(ag.getTermsText()),
                "Cancellation     : " + str(ag.getCancellationPolicy())
        ));
    }

    // ==================== 3. STAFF ASSIGNMENT & EVENT-DAY CHECKLIST ====================

    @Transactional(readOnly = true)
    public Map<String, Object> getExecution(UserAccount vendor, String source, Long id) {
        String src = source.trim().toUpperCase();
        String code = resolveVendorBookingCode(vendor, src, id);
        VendorBookingExecution ex = executionRepository.findByVendorAndBookingSourceAndBookingId(vendor, src, id).orElse(null);
        List<Map<String, Object>> team = teamRepository.findByVendorOrderByIdDesc(vendor).stream()
                .filter(VendorTeamMember::isActive)
                .map(m -> Map.<String, Object>of(
                        "id", m.getId(),
                        "fullName", m.getFullName(),
                        "role", m.getRole(),
                        "phone", m.getPhone() != null ? m.getPhone() : ""
                )).toList();

        List<Long> assignedIds = parseLongList(ex != null ? ex.getAssignedStaffJson() : null);
        List<Map<String, Object>> checklist = parseChecklist(ex != null ? ex.getChecklistJson() : null);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("bookingSource", src);
        res.put("bookingId", id);
        res.put("bookingCode", code);
        res.put("availableTeam", team);
        res.put("assignedStaffIds", assignedIds);
        res.put("checklist", checklist);
        res.put("notes", ex != null ? str(ex.getNotes()) : "");
        return res;
    }

    @Transactional
    public Map<String, Object> saveExecution(UserAccount vendor, String source, Long id, Map<String, Object> body) {
        String src = source.trim().toUpperCase();
        String code = resolveVendorBookingCode(vendor, src, id);
        List<Long> requestedIds = new ArrayList<>();
        if (body.get("assignedStaffIds") instanceof List<?> rawIds) {
            for (Object o : rawIds) {
                if (o != null && !String.valueOf(o).isBlank()) requestedIds.add(Long.valueOf(String.valueOf(o)));
            }
        }
        Set<Long> validTeamIds = teamRepository.findByVendorOrderByIdDesc(vendor).stream()
                .map(VendorTeamMember::getId)
                .collect(java.util.stream.Collectors.toSet());
        List<Long> filteredIds = requestedIds.stream().filter(validTeamIds::contains).distinct().toList();

        VendorBookingExecution ex = executionRepository.findByVendorAndBookingSourceAndBookingId(vendor, src, id)
                .orElseGet(VendorBookingExecution::new);
        ex.setVendor(vendor);
        ex.setBookingSource(src);
        ex.setBookingId(id);
        ex.setBookingCode(code);
        ex.setAssignedStaffJson(writeJson(filteredIds));
        if (body.get("checklist") instanceof List<?>) {
            ex.setChecklistJson(writeJson(body.get("checklist")));
        } else if (ex.getChecklistJson() == null) {
            ex.setChecklistJson(writeJson(defaultChecklist()));
        }
        if (body.containsKey("notes")) ex.setNotes(str(body.get("notes")));
        ex.setUpdatedAt(LocalDateTime.now());
        executionRepository.save(ex);
        return getExecution(vendor, src, id);
    }

    @Transactional(readOnly = true)
    public Map<String, Map<String, Object>> executionSummaryMap(UserAccount vendor) {
        Map<String, Map<String, Object>> map = new LinkedHashMap<>();
        for (VendorBookingExecution ex : executionRepository.findByVendor(vendor)) {
            List<Long> staff = parseLongList(ex.getAssignedStaffJson());
            List<Map<String, Object>> checks = parseChecklist(ex.getChecklistJson());
            long doneCount = checks.stream().filter(c -> Boolean.TRUE.equals(c.get("done"))).count();
            map.put(ex.getBookingSource() + ":" + ex.getBookingId(), Map.of(
                    "staffCount", staff.size(),
                    "checklistDone", doneCount,
                    "checklistTotal", checks.size()
            ));
        }
        return map;
    }

    // ==================== 4. INVENTORY AUTO-RESERVE & ALERTS ====================

    @Transactional
    public void syncInventoryForConfirmedCategoryBooking(CategoryVendorBooking b) {
        if (b == null || b.getVendor() == null) return;
        String rawCat = (b.getServiceItem() != null && b.getServiceItem().getVendorCategory() != null && !b.getServiceItem().getVendorCategory().isBlank())
                ? b.getServiceItem().getVendorCategory()
                : b.getVendorCategory();
        String catKey = mapCategoryToKey(rawCat);
        List<VendorInventoryItem> items = inventoryRepository.findByUserAccountAndCategoryKeyAndActiveTrueOrderByIdDesc(b.getVendor(), catKey);
        if (items.isEmpty()) return;

        int qtyNeeded = Math.max(1, b.getRequiredQuantity() != null ? b.getRequiredQuantity() : 1);
        for (VendorInventoryItem item : items) {
            int total = item.getTotalQuantity() != null ? item.getTotalQuantity() : 0;
            int currentReserved = item.getReservedQuantity() != null ? item.getReservedQuantity() : 0;
            int newReserved = currentReserved + qtyNeeded;
            int newAvail = total - newReserved;
            item.setReservedQuantity(newReserved);
            item.setAvailableQuantity(Math.max(0, newAvail));
            item.setUpdatedAt(LocalDateTime.now());
            inventoryRepository.save(item);
            if (newAvail <= 0) {
                notificationRepository.save(new VendorNotification(
                        b.getVendor(),
                        "Stock Alert: " + item.getItemName(),
                        "Booking " + b.getBookingCode() + " reserved " + qtyNeeded + " unit(s). Remaining available: " + Math.max(0, newAvail)
                                + (newAvail < 0 ? " (OVERBOOKED by " + Math.abs(newAvail) + "!)" : ""),
                        "STOCK_SHORTAGE_ALERT",
                        item.getId()
                ));
            }
        }
    }

    @Transactional
    public void releaseInventoryForCategoryBooking(CategoryVendorBooking b) {
        if (b == null || b.getVendor() == null) return;
        String rawCat = (b.getServiceItem() != null && b.getServiceItem().getVendorCategory() != null && !b.getServiceItem().getVendorCategory().isBlank())
                ? b.getServiceItem().getVendorCategory()
                : b.getVendorCategory();
        String catKey = mapCategoryToKey(rawCat);
        List<VendorInventoryItem> items = inventoryRepository.findByUserAccountAndCategoryKeyAndActiveTrueOrderByIdDesc(b.getVendor(), catKey);
        int qty = Math.max(1, b.getRequiredQuantity() != null ? b.getRequiredQuantity() : 1);
        for (VendorInventoryItem item : items) {
            int total = item.getTotalQuantity() != null ? item.getTotalQuantity() : 0;
            int newReserved = Math.max(0, (item.getReservedQuantity() != null ? item.getReservedQuantity() : 0) - qty);
            item.setReservedQuantity(newReserved);
            item.setAvailableQuantity(Math.max(0, total - newReserved));
            item.setUpdatedAt(LocalDateTime.now());
            inventoryRepository.save(item);
        }
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getInventoryAlerts(UserAccount vendor) {
        List<Map<String, Object>> alerts = new ArrayList<>();
        for (VendorInventoryItem it : inventoryRepository.findByUserAccountAndActiveTrueOrderByIdDesc(vendor)) {
            int total = it.getTotalQuantity() != null ? it.getTotalQuantity() : 0;
            int reserved = it.getReservedQuantity() != null ? it.getReservedQuantity() : 0;
            int avail = Math.max(0, total - reserved);
            if (reserved > total) {
                alerts.add(Map.of(
                        "itemId", it.getId(),
                        "itemName", it.getItemName(),
                        "categoryKey", it.getCategoryKey(),
                        "severity", "HIGH",
                        "message", it.getItemName() + " is OVERBOOKED (" + reserved + " reserved / " + total + " total)!"
                ));
            } else if (avail <= 1) {
                alerts.add(Map.of(
                        "itemId", it.getId(),
                        "itemName", it.getItemName(),
                        "categoryKey", it.getCategoryKey(),
                        "severity", "MEDIUM",
                        "message", "Low stock on " + it.getItemName() + " (" + avail + " unit remaining)."
                ));
            }
        }
        return alerts;
    }

    // ==================== 5. COUPONS & SEASONAL PRICING ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listOffers(UserAccount vendor) {
        return promotionRepository.findByVendorOrderByIdDesc(vendor).stream().map(this::toOfferMap).toList();
    }

    @Transactional
    public Map<String, Object> saveOffer(UserAccount vendor, Map<String, Object> body) {
        String type = str(body.get("ruleType")).toUpperCase();
        if (!Set.of("COUPON", "SEASONAL").contains(type)) type = "COUPON";

        String title = str(body.get("title"));
        if (title.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer / rule title is required.");

        String code = str(body.get("code")).toUpperCase().replaceAll("\\s+", "");
        if ("COUPON".equals(type)) {
            if (code.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coupon code is required.");
            if (promotionRepository.findByVendorAndCodeIgnoreCase(vendor, code).isPresent()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Coupon code " + code + " already exists.");
            }
        }

        VendorPromotionRule r = new VendorPromotionRule();
        r.setVendor(vendor);
        r.setRuleType(type);
        r.setCode(code.isBlank() ? null : code);
        r.setTitle(title);
        r.setCategoryKey(str(body.get("categoryKey")).isBlank() ? "ALL" : str(body.get("categoryKey")).toUpperCase());
        r.setDiscountPercent(toInt(body.get("discountPercent"), 0));
        r.setFlatDiscountAmount(toDecimal(body.get("flatDiscountAmount"), BigDecimal.ZERO).max(BigDecimal.ZERO));
        r.setPriceAdjustmentPercent(toInt(body.get("priceAdjustmentPercent"), 0));
        String sd = str(body.get("startDate"));
        String ed = str(body.get("endDate"));
        r.setStartDate(sd.isBlank() ? null : LocalDate.parse(sd));
        r.setEndDate(ed.isBlank() ? null : LocalDate.parse(ed));
        r.setActive(true);
        r.setCreatedAt(LocalDateTime.now());
        return toOfferMap(promotionRepository.save(r));
    }

    @Transactional
    public Map<String, Object> toggleOffer(UserAccount vendor, Long id) {
        VendorPromotionRule r = promotionRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer rule not found."));
        r.setActive(!r.isActive());
        return toOfferMap(promotionRepository.save(r));
    }

    @Transactional
    public void deleteOffer(UserAccount vendor, Long id) {
        VendorPromotionRule r = promotionRepository.findByIdAndVendor(id, vendor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer rule not found."));
        promotionRepository.delete(r);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> previewOffersAndPrice(Long vendorId, String couponCode, LocalDate eventDate, BigDecimal baseAmount) {
        UserAccount vendor = userAccountRepository.findById(vendorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor not found."));
        List<VendorPromotionRule> activeRules = promotionRepository.findByVendorAndActiveTrueOrderByIdDesc(vendor);
        LocalDate checkDate = eventDate != null ? eventDate : LocalDate.now();
        BigDecimal price = baseAmount != null ? baseAmount.max(BigDecimal.ZERO) : BigDecimal.ZERO;

        int seasonalPct = 0;
        String seasonalLabel = null;
        for (VendorPromotionRule r : activeRules) {
            if ("SEASONAL".equalsIgnoreCase(r.getRuleType())) {
                boolean afterStart = r.getStartDate() == null || !checkDate.isBefore(r.getStartDate());
                boolean beforeEnd = r.getEndDate() == null || !checkDate.isAfter(r.getEndDate());
                if (afterStart && beforeEnd) {
                    seasonalPct = r.getPriceAdjustmentPercent() != null ? r.getPriceAdjustmentPercent() : 0;
                    seasonalLabel = r.getTitle();
                    break;
                }
            }
        }
        BigDecimal adjusted = price;
        if (seasonalPct != 0 && price.compareTo(BigDecimal.ZERO) > 0) {
            adjusted = price.multiply(BigDecimal.valueOf(100 + seasonalPct)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        }

        BigDecimal couponDiscount = BigDecimal.ZERO;
        String appliedCoupon = null;
        if (couponCode != null && !couponCode.isBlank()) {
            VendorPromotionRule coupon = activeRules.stream()
                    .filter(r -> "COUPON".equalsIgnoreCase(r.getRuleType()) && couponCode.trim().equalsIgnoreCase(r.getCode()))
                    .findFirst().orElse(null);
            if (coupon == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or inactive coupon code: " + couponCode);
            }
            boolean withinDates = (coupon.getStartDate() == null || !checkDate.isBefore(coupon.getStartDate()))
                    && (coupon.getEndDate() == null || !checkDate.isAfter(coupon.getEndDate()));
            if (!withinDates) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coupon " + coupon.getCode() + " is not valid for " + checkDate + ".");
            }
            if (coupon.getDiscountPercent() != null && coupon.getDiscountPercent() > 0) {
                couponDiscount = adjusted.multiply(BigDecimal.valueOf(coupon.getDiscountPercent())).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            } else if (coupon.getFlatDiscountAmount() != null) {
                couponDiscount = coupon.getFlatDiscountAmount();
            }
            appliedCoupon = coupon.getCode();
        }
        BigDecimal finalAmount = adjusted.subtract(couponDiscount).max(BigDecimal.ZERO);

        List<Map<String, Object>> publicCoupons = activeRules.stream()
                .filter(r -> "COUPON".equalsIgnoreCase(r.getRuleType()))
                .map(this::toOfferMap).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("baseAmount", price);
        out.put("seasonalAdjustmentPercent", seasonalPct);
        out.put("seasonalRuleTitle", seasonalLabel);
        out.put("adjustedBeforeCoupon", adjusted);
        out.put("appliedCoupon", appliedCoupon);
        out.put("couponDiscount", couponDiscount);
        out.put("finalAmount", finalAmount);
        out.put("availableCoupons", publicCoupons);
        return out;
    }

    // ==================== 6. REVIEW REPLY ====================

    @Transactional
    public Map<String, Object> replyToReview(UserAccount vendor, Long reviewId, String replyText) {
        if (replyText == null || replyText.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reply message cannot be empty.");
        }
        BookingReview r = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found."));
        String tt = r.getTargetType() != null ? r.getTargetType().toUpperCase() : "";
        boolean ownsReview = ("VENDOR".equals(tt) || "SERVICE_VENDOR".equals(tt)) && vendor.getId().equals(r.getTargetId());
        if (!ownsReview && "VENUE".equals(tt)) {
            ownsReview = venueRepository.findByVendorOrderByIdDesc(vendor).stream()
                    .anyMatch(v -> v.getId().equals(r.getTargetId()));
        }
        if (!ownsReview) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only reply to your own reviews.");
        }
        r.setVendorReply(replyText.trim());
        r.setVendorRepliedAt(LocalDateTime.now());
        BookingReview saved = reviewRepository.save(r);

        if (saved.getReviewer() != null) {
            notificationRepository.save(new VendorNotification(
                    saved.getReviewer(),
                    "Vendor Replied to Your Review",
                    vendor.getFullName() + " replied: \"" + saved.getVendorReply() + "\"",
                    "REVIEW_REPLY",
                    saved.getId()
            ));
        }
        return Map.of(
                "id", saved.getId(),
                "vendorReply", saved.getVendorReply(),
                "vendorRepliedAt", saved.getVendorRepliedAt().toString()
        );
    }

    // ==================== HELPERS ====================

    private String resolveVendorBookingCode(UserAccount vendor, String src, Long id) {
        if ("VENUE_BOOKING".equals(src)) {
            return venueBookingRepository.findByIdAndVendor(id, vendor)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Venue booking not found.")).getBookingCode();
        }
        if ("CATEGORY_BOOKING".equals(src)) {
            return categoryBookingRepository.findByIdAndVendor(id, vendor)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Category booking not found.")).getBookingCode();
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported booking source: " + src);
    }

    private List<Map<String, Object>> defaultChecklist() {
        return List.of(
                Map.of("step", "Equipment & Resources Packed", "done", false),
                Map.of("step", "Team Dispatched to Location", "done", false),
                Map.of("step", "On-Site Setup Complete", "done", false),
                Map.of("step", "Event Delivered & Handover Done", "done", false)
        );
    }

    private Map<String, Object> toComboMap(VendorComboPackage c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("packageName", c.getPackageName());
        m.put("description", c.getDescription());
        m.put("includedCategories", parseStringList(c.getIncludedCategoriesJson()));
        m.put("includedListingTitles", parseStringList(c.getIncludedListingTitlesJson()));
        m.put("regularTotalPrice", c.getRegularTotalPrice());
        m.put("comboPrice", c.getComboPrice());
        m.put("discountPercent", c.getDiscountPercent());
        m.put("validUntil", c.getValidUntil() != null ? c.getValidUntil().toString() : null);
        m.put("active", c.isActive());
        return m;
    }

    private Map<String, Object> toAgreementMap(VendorBookingAgreement ag) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", ag.getId());
        m.put("agreementCode", ag.getAgreementCode());
        m.put("bookingSource", ag.getBookingSource());
        m.put("bookingId", ag.getBookingId());
        m.put("bookingCode", ag.getBookingCode());
        m.put("title", ag.getTitle());
        m.put("termsText", ag.getTermsText());
        m.put("cancellationPolicy", ag.getCancellationPolicy());
        m.put("vendorName", ag.getVendor() != null ? ag.getVendor().getFullName() : "");
        m.put("clientName", ag.getClient() != null ? ag.getClient().getFullName() : "");
        m.put("vendorSigned", ag.isVendorSigned());
        m.put("vendorSignedAt", ag.getVendorSignedAt() != null ? ag.getVendorSignedAt().toString() : null);
        m.put("clientSigned", ag.isClientSigned());
        m.put("clientSignedAt", ag.getClientSignedAt() != null ? ag.getClientSignedAt().toString() : null);
        m.put("status", ag.getStatus());
        m.put("pdfUrl", "/api/vendor/multi/agreements/" + ag.getId() + "/pdf");
        return m;
    }

    private Map<String, Object> toOfferMap(VendorPromotionRule r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("ruleType", r.getRuleType());
        m.put("code", r.getCode());
        m.put("title", r.getTitle());
        m.put("categoryKey", r.getCategoryKey());
        m.put("discountPercent", r.getDiscountPercent());
        m.put("flatDiscountAmount", r.getFlatDiscountAmount());
        m.put("priceAdjustmentPercent", r.getPriceAdjustmentPercent());
        m.put("startDate", r.getStartDate() != null ? r.getStartDate().toString() : null);
        m.put("endDate", r.getEndDate() != null ? r.getEndDate().toString() : null);
        m.put("active", r.isActive());
        m.put("usageCount", r.getUsageCount());
        return m;
    }

    private String mapCategoryToKey(String name) {
        if (name == null) return "VENUE";
        String l = name.toLowerCase(Locale.ROOT);
        if (l.contains("photo") || l.contains("video")) return "PHOTOGRAPHY";
        if (l.contains("makeup") || l.contains("hair") || l.contains("beauty")) return "MAKEUP";
        if (l.contains("cater") || l.contains("food")) return "CATERING";
        if (l.contains("decor") || l.contains("stage")) return "DECORATION";
        if (l.contains("sound") || l.contains("light") || l.contains("dj")) return "SOUND_LIGHTING";
        if (l.contains("furniture") || l.contains("tent")) return "FURNITURE_RENTAL";
        if (l.contains("transport") || l.contains("car")) return "TRANSPORTATION";
        if (l.contains("print") || l.contains("invit")) return "PRINTING_INVITATIONS";
        if (l.contains("studio")) return "STUDIO";
        if (l.contains("production")) return "EVENT_PRODUCTION";
        return "VENUE";
    }

    private List<String> asStringList(Object val) {
        if (val instanceof List<?> l) {
            return l.stream().filter(Objects::nonNull).map(String::valueOf).filter(s -> !s.isBlank()).toList();
        }
        return List.of();
    }

    private List<String> parseStringList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try { return objectMapper.readValue(json, new TypeReference<>() {}); }
        catch (Exception e) { return List.of(); }
    }

    private List<Long> parseLongList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try { return objectMapper.readValue(json, new TypeReference<>() {}); }
        catch (Exception e) { return List.of(); }
    }

    private List<Map<String, Object>> parseChecklist(String json) {
        if (json == null || json.isBlank()) return defaultChecklist();
        try { return objectMapper.readValue(json, new TypeReference<>() {}); }
        catch (Exception e) { return defaultChecklist(); }
    }

    private String writeJson(Object o) {
        try { return objectMapper.writeValueAsString(o); }
        catch (Exception e) { return "[]"; }
    }

    private String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private BigDecimal toDecimal(Object o, BigDecimal fallback) {
        if (o == null || String.valueOf(o).isBlank()) return fallback;
        try { return new BigDecimal(String.valueOf(o)); } catch (Exception e) { return fallback; }
    }

    private int toInt(Object o, int fallback) {
        if (o == null || String.valueOf(o).isBlank()) return fallback;
        try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return fallback; }
    }
}
