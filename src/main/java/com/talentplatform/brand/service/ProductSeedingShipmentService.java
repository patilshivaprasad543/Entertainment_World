package com.talentplatform.brand.service;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.talentplatform.brand.enums.HireRequestStatus;
import com.talentplatform.brand.model.*;
import com.talentplatform.brand.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class ProductSeedingShipmentService {

    public static final String STATUS_PENDING_DISPATCH = "PENDING_DISPATCH";
    public static final String STATUS_SHIPPED = "SHIPPED";
    public static final String STATUS_OUT_FOR_DELIVERY = "OUT_FOR_DELIVERY";
    public static final String STATUS_DELIVERED = "DELIVERED";

    private static final Set<String> VALID_STATUSES = Set.of(
            STATUS_PENDING_DISPATCH, STATUS_SHIPPED, STATUS_OUT_FOR_DELIVERY, STATUS_DELIVERED
    );
    private static final TypeReference<List<Map<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {};

    private final ProductSeedingShipmentRepository shipmentRepo;
    private final BrandProfessionalContractRepository contractRepo;
    private final CampaignRepository campaignRepo;
    private final HireRequestRepository hireRequestRepo;
    private final ContractDeliverableRepository contractDeliverableRepo;
    private final BrandProfileRepository brandRepo;
    private final TalentProfileRepository talentRepo;
    private final TeamMemberRepository teamMemberRepo;
    private final UserAccountRepository userRepo;
    private final NotificationRepository brandNotifRepo;
    private final VendorNotificationRepository userNotifRepo;
    private final ObjectMapper objectMapper;

    public ProductSeedingShipmentService(
            ProductSeedingShipmentRepository shipmentRepo,
            BrandProfessionalContractRepository contractRepo,
            CampaignRepository campaignRepo,
            HireRequestRepository hireRequestRepo,
            ContractDeliverableRepository contractDeliverableRepo,
            BrandProfileRepository brandRepo,
            TalentProfileRepository talentRepo,
            TeamMemberRepository teamMemberRepo,
            UserAccountRepository userRepo,
            NotificationRepository brandNotifRepo,
            VendorNotificationRepository userNotifRepo,
            ObjectMapper objectMapper
    ) {
        this.shipmentRepo = shipmentRepo;
        this.contractRepo = contractRepo;
        this.campaignRepo = campaignRepo;
        this.hireRequestRepo = hireRequestRepo;
        this.contractDeliverableRepo = contractDeliverableRepo;
        this.brandRepo = brandRepo;
        this.talentRepo = talentRepo;
        this.teamMemberRepo = teamMemberRepo;
        this.userRepo = userRepo;
        this.brandNotifRepo = brandNotifRepo;
        this.userNotifRepo = userNotifRepo;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ProductSeedingShipment ensureForContract(BrandProfessionalContract c) {
        if (c == null || !c.isRequiresPhysicalShipment()) return null;
        ProductSeedingShipment s = shipmentRepo.findByContractId(c.getId()).orElseGet(ProductSeedingShipment::new);
        s.setBrandId(c.getBrandId());
        s.setBrandName(c.getBrandName());
        s.setContractId(c.getId());
        s.setTalentId(c.getTalentId());
        s.setProfessionalName(c.getProfessionalName());
        s.setProfessionalEmail(c.getProfessionalEmail());
        s.setProfessionalUserId(c.getProfessionalUserId());
        if (c.getStartDate() != null && c.getEndDate() != null) {
            long days = Math.max(1, ChronoUnit.DAYS.between(c.getStartDate(), c.getEndDate()));
            s.setCreationWindowDays((int) Math.min(days, 90));
        }
        if (s.getStatus() == null || s.getStatus().isBlank()) {
            s.setStatus(STATUS_PENDING_DISPATCH);
            s.setDeliverableDeadlinePaused(true);
        }
        if (c.getProfessionalSignedAt() != null && !s.isAddressUnlocked()) {
            applyUnlockedAddress(s);
        }
        return shipmentRepo.save(s);
    }

    @Transactional
    public void unlockForSignedContract(BrandProfessionalContract c) {
        if (c == null || !c.isRequiresPhysicalShipment()) return;
        ProductSeedingShipment s = ensureForContract(c);
        if (s == null) return;
        boolean wasUnlocked = s.isAddressUnlocked();
        applyUnlockedAddress(s);
        s.setDeliverableDeadlinePaused(true);
        shipmentRepo.save(s);
        if (!wasUnlocked) {
            BrandProfile brand = brandRepo.findById(c.getBrandId()).orElse(null);
            notifyBrand(brand, "SHIPMENT_ADDRESS_UNLOCKED",
                    "Shipping Address Unlocked",
                    c.getProfessionalName() + " signed contract \"" + c.getTitle() + "\". Saved shipping details are now available in Logistics & Seeding.",
                    s.getId());
        }
    }

    @Transactional
    public ProductSeedingShipment ensureForInvitation(HireRequest req, BrandProfile brand, TalentProfile talent) {
        if (req == null) return null;
        boolean needed = req.isRequiresPhysicalShipment();
        if (!needed && req.getCampaignId() != null) {
            needed = campaignRepo.findById(req.getCampaignId()).map(Campaign::isProductShippingRequired).orElse(false);
        }
        if (!needed) return null;

        ProductSeedingShipment s = shipmentRepo.findByInvitationId(req.getId()).orElseGet(ProductSeedingShipment::new);
        s.setBrandId(req.getBrandId());
        s.setBrandName(brand != null ? brand.getBrandName() : "Brand Partner");
        s.setInvitationId(req.getId());
        s.setCampaignId(req.getCampaignId());
        s.setTalentId(req.getTalentId());
        if (talent != null) {
            s.setProfessionalName(talent.getFullName());
            s.setProfessionalEmail(talent.getAccountEmail());
            resolveProfessionalUser(null, talent.getAccountEmail()).ifPresent(u -> s.setProfessionalUserId(u.getId()));
        }
        if (s.getStatus() == null || s.getStatus().isBlank()) {
            s.setStatus(STATUS_PENDING_DISPATCH);
            s.setDeliverableDeadlinePaused(true);
        }
        boolean accepted = req.getStatus() == HireRequestStatus.ACCEPTED
                || req.getStatus() == HireRequestStatus.HIRED_IN_ESCROW
                || req.getStatus() == HireRequestStatus.COMPLETED;
        if (accepted && !s.isAddressUnlocked()) {
            applyUnlockedAddress(s);
        }
        return shipmentRepo.save(s);
    }

    @Transactional
    public void unlockForAcceptedInvitation(HireRequest req) {
        if (req == null) return;
        BrandProfile brand = req.getBrandId() != null ? brandRepo.findById(req.getBrandId()).orElse(null) : null;
        TalentProfile talent = req.getTalentId() != null ? talentRepo.findById(req.getTalentId()).orElse(null) : null;
        ProductSeedingShipment s = ensureForInvitation(req, brand, talent);
        if (s == null) return;
        boolean wasUnlocked = s.isAddressUnlocked();
        applyUnlockedAddress(s);
        shipmentRepo.save(s);
        if (!wasUnlocked) {
            notifyBrand(brand, "SHIPMENT_ADDRESS_UNLOCKED",
                    "Shipping Address Unlocked",
                    (s.getProfessionalName() != null ? s.getProfessionalName() : "Creator")
                            + " accepted your collaboration invitation. Shipping details are now unlocked in Logistics & Seeding.",
                    s.getId());
        }
    }

    public List<Map<String, Object>> listForBrand(Long brandId) {
        // Ensure any physical-shipment contracts/invitations are synced
        contractRepo.findByBrandIdOrderByUpdatedAtDesc(brandId).stream()
                .filter(BrandProfessionalContract::isRequiresPhysicalShipment)
                .forEach(this::ensureForContract);
        BrandProfile brand = brandRepo.findById(brandId).orElse(null);
        hireRequestRepo.findByBrandId(brandId).forEach(r -> {
            if (r.isRequiresPhysicalShipment() || (r.getCampaignId() != null
                    && campaignRepo.findById(r.getCampaignId()).map(Campaign::isProductShippingRequired).orElse(false))) {
                TalentProfile t = r.getTalentId() != null ? talentRepo.findById(r.getTalentId()).orElse(null) : null;
                ensureForInvitation(r, brand, t);
            }
        });
        return shipmentRepo.findByBrandIdOrderByUpdatedAtDesc(brandId).stream()
                .map(s -> toDto(s, true))
                .toList();
    }

    public List<Map<String, Object>> listForProfessional(UserAccount user) {
        if (user == null) return List.of();
        Map<Long, ProductSeedingShipment> merged = new LinkedHashMap<>();
        if (user.getId() != null) {
            shipmentRepo.findByProfessionalUserIdOrderByUpdatedAtDesc(user.getId()).forEach(s -> merged.put(s.getId(), s));
        }
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            shipmentRepo.findByProfessionalEmailIgnoreCaseOrderByUpdatedAtDesc(user.getEmail().trim())
                    .forEach(s -> merged.put(s.getId(), s));
        }
        return merged.values().stream().map(s -> toDto(s, false)).toList();
    }

    public Map<String, Object> getCreatorShippingStatus(Long brandId, Long talentId) {
        if (brandId == null || talentId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Brand ID and Creator ID are required.");
        }
        TalentProfile t = talentRepo.findById(talentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Creator not found."));
        boolean hasAccepted = hireRequestRepo.findByBrandId(brandId).stream()
                .anyMatch(hr -> Objects.equals(hr.getTalentId(), talentId)
                        && (hr.getStatus() == HireRequestStatus.ACCEPTED
                        || hr.getStatus() == HireRequestStatus.HIRED_IN_ESCROW
                        || hr.getStatus() == HireRequestStatus.COMPLETED))
                || contractRepo.findByBrandIdOrderByUpdatedAtDesc(brandId).stream()
                .anyMatch(c -> Objects.equals(c.getTalentId(), talentId) && c.getProfessionalSignedAt() != null);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("talentId", talentId);
        out.put("professionalName", t.getFullName());
        out.put("addressUnlocked", hasAccepted);
        if (!hasAccepted) {
            out.put("shippingAddress", null);
            out.put("city", null);
            out.put("pinCode", null);
            out.put("contactNumber", null);
            return out;
        }
        UserAccount creator = resolveProfessionalUser(null, t.getAccountEmail()).orElse(null);
        String address = creator != null && creator.getShippingAddress() != null && !creator.getShippingAddress().isBlank()
                ? creator.getShippingAddress().trim()
                : null;
        String city = creator != null && creator.getCity() != null && !creator.getCity().isBlank()
                ? creator.getCity().trim()
                : (t.getCity() != null && !t.getCity().isBlank() ? t.getCity().trim() : null);
        String pinCode = creator != null && creator.getShippingPinCode() != null && !creator.getShippingPinCode().isBlank()
                ? creator.getShippingPinCode().trim()
                : null;
        String phone = creator != null && creator.getPhone() != null && !creator.getPhone().isBlank()
                ? creator.getPhone().trim()
                : null;
        out.put("shippingAddress", address != null ? address : city);
        out.put("city", city);
        out.put("pinCode", pinCode);
        out.put("contactNumber", phone);
        return out;
    }

    @Transactional
    public Map<String, Object> createShipmentForBrand(Long brandId, Map<String, Object> body) {
        BrandProfile brand = brandRepo.findById(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand workspace not found."));
        Long contractId = parseLong(body.get("contractId"));
        Long invitationId = parseLong(body.get("invitationId"));
        Long campaignId = parseLong(body.get("campaignId"));
        Long talentId = parseLong(body.get("talentId"));

        ProductSeedingShipment s = null;
        if (contractId != null) {
            BrandProfessionalContract c = contractRepo.findByIdAndBrandId(contractId, brandId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found."));
            c.setRequiresPhysicalShipment(true);
            contractRepo.save(c);
            s = ensureForContract(c);
        } else if (invitationId != null) {
            HireRequest r = hireRequestRepo.findById(invitationId)
                    .filter(hr -> Objects.equals(hr.getBrandId(), brandId))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found."));
            r.setRequiresPhysicalShipment(true);
            hireRequestRepo.save(r);
            TalentProfile t = r.getTalentId() != null ? talentRepo.findById(r.getTalentId()).orElse(null) : null;
            s = ensureForInvitation(r, brand, t);
        } else {
            if (talentId == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select a Creator, Contract, or Invitation.");
            }
            TalentProfile t = talentRepo.findById(talentId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Creator not found."));
            s = new ProductSeedingShipment();
            s.setBrandId(brandId);
            s.setBrandName(brand.getBrandName());
            s.setCampaignId(campaignId);
            s.setTalentId(t.getId());
            s.setProfessionalName(t.getFullName());
            s.setProfessionalEmail(t.getAccountEmail());
            UserAccount creator = resolveProfessionalUser(null, t.getAccountEmail()).orElse(null);
            if (creator != null) {
                s.setProfessionalUserId(creator.getId());
            }
            s.setStatus(STATUS_PENDING_DISPATCH);
            s.setDeliverableDeadlinePaused(true);
            // Privacy check: only unlock if an accepted hire request or signed contract exists
            boolean hasAccepted = hireRequestRepo.findByBrandId(brandId).stream()
                    .anyMatch(hr -> Objects.equals(hr.getTalentId(), talentId)
                            && (hr.getStatus() == HireRequestStatus.ACCEPTED || hr.getStatus() == HireRequestStatus.HIRED_IN_ESCROW || hr.getStatus() == HireRequestStatus.COMPLETED))
                    || contractRepo.findByBrandIdOrderByUpdatedAtDesc(brandId).stream()
                    .anyMatch(c -> Objects.equals(c.getTalentId(), talentId) && c.getProfessionalSignedAt() != null);
            if (hasAccepted) {
                applyUnlockedAddress(s);
            }
            s = shipmentRepo.save(s);
        }

        return applyTrackingUpdate(brand, s, body);
    }

    @Transactional
    public Map<String, Object> updateTracking(Long brandId, Long shipmentId, Map<String, Object> body) {
        BrandProfile brand = brandRepo.findById(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand workspace not found."));
        ProductSeedingShipment s = shipmentRepo.findByIdAndBrandId(shipmentId, brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shipment record not found."));
        return applyTrackingUpdate(brand, s, body);
    }

    private Map<String, Object> applyTrackingUpdate(BrandProfile brand, ProductSeedingShipment s, Map<String, Object> body) {
        if (body.containsKey("productNameSku")) s.setProductNameSku(str(body.get("productNameSku")).trim());
        if (body.containsKey("courierPartner")) s.setCourierPartner(str(body.get("courierPartner")).trim());
        if (body.containsKey("trackingId")) s.setTrackingId(str(body.get("trackingId")).trim());
        if (body.containsKey("trackingUrl")) s.setTrackingUrl(str(body.get("trackingUrl")).trim());

        String nextStatus = body.containsKey("status") && !str(body.get("status")).isBlank()
                ? str(body.get("status")).trim().toUpperCase(Locale.ROOT)
                : s.getStatus();
        if ("DISPATCHED".equals(nextStatus)) {
            nextStatus = STATUS_SHIPPED;
        }
        if (!VALID_STATUSES.contains(nextStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid shipment status: " + nextStatus);
        }

        String prevStatus = s.getStatus();
        s.setStatus(nextStatus);
        LocalDateTime now = LocalDateTime.now();

        if ((STATUS_SHIPPED.equals(nextStatus) || STATUS_OUT_FOR_DELIVERY.equals(nextStatus)) && s.getShippedAt() == null) {
            s.setShippedAt(now);
        }
        if (STATUS_DELIVERED.equals(nextStatus)) {
            if (s.getShippedAt() == null) s.setShippedAt(now);
            if (s.getDeliveredAt() == null) s.setDeliveredAt(now);
            if (s.getConfirmedReceivedAt() == null) {
                s.setDeliverableDeadlinePaused(true);
            }
        } else {
            s.setDeliverableDeadlinePaused(true);
        }

        if (body.containsKey("complaintStatus")) {
            String cs = str(body.get("complaintStatus")).trim().toUpperCase(Locale.ROOT);
            s.setComplaintStatus(cs.isEmpty() ? null : cs);
        }
        ProductSeedingShipment saved = shipmentRepo.save(s);

        if (!Objects.equals(prevStatus, nextStatus)) {
            String itemLabel = safe(saved.getProductNameSku()).isEmpty() ? "Campaign Product" : saved.getProductNameSku();
            if (STATUS_SHIPPED.equals(nextStatus)) {
                notifyCreator(saved, "Product Shipped: " + itemLabel,
                        safe(brand != null ? brand.getBrandName() : saved.getBrandName()) + " dispatched \"" + itemLabel + "\" via "
                                + safe(saved.getCourierPartner()) + " (Tracking: " + safe(saved.getTrackingId())
                                + "). Your deliverable deadline remains paused until delivery.",
                        "SHIPMENT_SHIPPED");
            } else if (STATUS_OUT_FOR_DELIVERY.equals(nextStatus)) {
                notifyCreator(saved, "Product Out for Delivery",
                        "\"" + itemLabel + "\" is out for delivery via " + safe(saved.getCourierPartner()) + ".",
                        "SHIPMENT_OUT_FOR_DELIVERY");
            } else if (STATUS_DELIVERED.equals(nextStatus)) {
                notifyCreator(saved, "Product Delivered — Confirm Receipt",
                        "\"" + itemLabel + "\" has been marked Delivered! Click 'Confirm Product Received' in your dashboard to start your content creation countdown.",
                        "SHIPMENT_DELIVERED");
            }
        }

        return toDto(saved, true);
    }

    @Transactional
    public Map<String, Object> confirmProductReceived(UserAccount user, Long shipmentId) {
        ProductSeedingShipment s = shipmentRepo.findById(shipmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shipment not found."));
        boolean matchesId = user.getId() != null && user.getId().equals(s.getProfessionalUserId());
        boolean matchesEmail = user.getEmail() != null && s.getProfessionalEmail() != null
                && user.getEmail().trim().equalsIgnoreCase(s.getProfessionalEmail().trim());
        if (!matchesId && !matchesEmail) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this shipment.");
        }
        if (s.getConfirmedReceivedAt() != null) {
            return toDto(s, false);
        }

        LocalDateTime now = LocalDateTime.now();
        if (s.getShippedAt() == null) s.setShippedAt(now);
        if (!STATUS_DELIVERED.equalsIgnoreCase(s.getStatus())) {
            s.setStatus(STATUS_DELIVERED);
            if (s.getDeliveredAt() == null) s.setDeliveredAt(now);
        }
        s.setConfirmedReceivedAt(now);
        s.setCountdownStartedAt(now);
        s.setDeliverableDeadlinePaused(false);
        int windowDays = s.getCreationWindowDays() != null && s.getCreationWindowDays() > 0 ? s.getCreationWindowDays() : 7;
        s.setCountdownTargetAt(now.plusDays(windowDays));

        ProductSeedingShipment saved = shipmentRepo.save(s);

        // Sync contract / deliverable due date to respect paused transit days
        if (saved.getContractId() != null) {
            contractRepo.findById(saved.getContractId()).ifPresent(c -> {
                LocalDate newDue = saved.getCountdownTargetAt().toLocalDate();
                if (c.getEndDate() == null || c.getEndDate().isBefore(newDue)) {
                    c.setEndDate(newDue);
                }
                c.setNotified7Days(false);
                c.setNotified1Day(false);
                c.setNotifiedExpired(false);
                appendContractActivity(c, "PRODUCT_RECEIVED_COUNTDOWN_STARTED",
                        user.getFullName() != null ? user.getFullName() : saved.getProfessionalName(),
                        "Confirmed product received (" + safe(saved.getProductNameSku()) + "). Content countdown started until " + newDue + ".");
                contractRepo.save(c);
                contractDeliverableRepo.findByContractIdOrderByIdAsc(c.getId()).forEach(d -> {
                    if (!ContractDeliverableService.STATUS_APPROVED.equals(d.getStatus())
                            && (d.getDueDate() == null || d.getDueDate().isBefore(newDue))) {
                        d.setDueDate(newDue);
                        contractDeliverableRepo.save(d);
                    }
                });
            });
        }

        BrandProfile brand = brandRepo.findById(saved.getBrandId()).orElse(null);
        String creatorName = user.getFullName() != null ? user.getFullName() : safe(saved.getProfessionalName());
        notifyBrand(brand, "PRODUCT_RECEIVED",
                "Product Receipt Confirmed",
                creatorName + " confirmed receiving \"" + (safe(saved.getProductNameSku()).isEmpty() ? "Product" : saved.getProductNameSku())
                        + "\". Content creation countdown timer has started (target: " + saved.getCountdownTargetAt().toLocalDate() + ").",
                saved.getId());

        return toDto(saved, false);
    }

    @Transactional
    public Map<String, Object> reportComplaint(UserAccount user, Long shipmentId, Map<String, Object> body) {
        ProductSeedingShipment s = shipmentRepo.findById(shipmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shipment not found."));
        boolean matchesId = user.getId() != null && user.getId().equals(s.getProfessionalUserId());
        boolean matchesEmail = user.getEmail() != null && s.getProfessionalEmail() != null
                && user.getEmail().trim().equalsIgnoreCase(s.getProfessionalEmail().trim());
        if (!matchesId && !matchesEmail) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this shipment.");
        }
        String reason = body != null ? str(body.get("reason")).trim() : "";
        if (reason.isEmpty()) reason = "Product issue / not received as expected";
        s.setComplaintStatus("OPEN");
        s.setComplaintReason(reason);
        s.setComplaintReportedAt(LocalDateTime.now());
        s.setDeliverableDeadlinePaused(true);
        ProductSeedingShipment saved = shipmentRepo.save(s);

        BrandProfile brand = brandRepo.findById(saved.getBrandId()).orElse(null);
        String creatorName = user.getFullName() != null ? user.getFullName() : safe(saved.getProfessionalName());
        notifyBrand(brand, "SHIPMENT_COMPLAINT",
                "Product Seeding Complaint: " + safe(saved.getProductNameSku()),
                creatorName + " reported an issue with \"" + safe(saved.getProductNameSku()) + "\": " + reason,
                saved.getId());
        return toDto(saved, false);
    }

    public boolean isContractDeadlinePaused(Long contractId) {
        if (contractId == null) return false;
        return shipmentRepo.findByContractId(contractId)
                .map(ProductSeedingShipment::isDeliverableDeadlinePaused)
                .orElse(false);
    }

    public Map<String, Object> getContractShipmentDto(Long contractId) {
        if (contractId == null) return null;
        return shipmentRepo.findByContractId(contractId)
                .map(s -> toDto(s, false))
                .orElse(null);
    }

    private void applyUnlockedAddress(ProductSeedingShipment s) {
        UserAccount creator = resolveProfessionalUser(s.getProfessionalUserId(), s.getProfessionalEmail()).orElse(null);
        TalentProfile talent = s.getTalentId() != null ? talentRepo.findById(s.getTalentId()).orElse(null) : null;

        s.setAddressUnlocked(true);
        if (creator != null) {
            s.setProfessionalUserId(creator.getId());
            if (creator.getShippingAddress() != null && !creator.getShippingAddress().isBlank()) {
                s.setShippingAddress(creator.getShippingAddress().trim());
            } else if (creator.getCity() != null && !creator.getCity().isBlank()) {
                s.setShippingAddress(creator.getCity().trim());
            }
            if (creator.getShippingPinCode() != null && !creator.getShippingPinCode().isBlank()) {
                s.setPinCode(creator.getShippingPinCode().trim());
            }
            if (creator.getPhone() != null && !creator.getPhone().isBlank()) {
                s.setContactNumber(creator.getPhone().trim());
            }
        }
        if ((s.getShippingAddress() == null || s.getShippingAddress().isBlank()) && talent != null && talent.getCity() != null) {
            s.setShippingAddress(talent.getCity());
        }
    }

    private Optional<UserAccount> resolveProfessionalUser(Long userId, String email) {
        if (userId != null) {
            Optional<UserAccount> byId = userRepo.findById(userId);
            if (byId.isPresent()) return byId;
        }
        if (email == null || email.isBlank()) return Optional.empty();
        String norm = email.trim().toLowerCase(Locale.ROOT);
        return userRepo.findByEmailAndRole(norm, UserRole.ACTOR)
                .or(() -> userRepo.findByEmailAndRole(norm, UserRole.INFLUENCER));
    }

    private void notifyBrand(BrandProfile brand, String type, String title, String message, Long refId) {
        if (brand == null) return;
        Notification n = new Notification();
        n.setBrandId(brand.getId());
        n.setType(type);
        n.setMessage(message);
        n.setRead(false);
        brandNotifRepo.save(n);

        Set<Long> seen = new HashSet<>();
        if (brand.getAccountEmail() != null) {
            userRepo.findByEmailAndRole(brand.getAccountEmail().trim().toLowerCase(Locale.ROOT), UserRole.BRAND)
                    .ifPresent(u -> {
                        if (seen.add(u.getId())) {
                            userNotifRepo.save(new VendorNotification(u, title, message, type, refId));
                        }
                    });
        }
        for (TeamMember tm : teamMemberRepo.findByBrandId(brand.getId())) {
            if ("ACTIVE".equalsIgnoreCase(tm.getStatus()) && tm.getUserId() != null && seen.add(tm.getUserId())) {
                userRepo.findById(tm.getUserId()).ifPresent(u ->
                        userNotifRepo.save(new VendorNotification(u, title, message, type, refId)));
            }
        }
    }

    private void notifyCreator(ProductSeedingShipment s, String title, String message, String type) {
        resolveProfessionalUser(s.getProfessionalUserId(), s.getProfessionalEmail()).ifPresent(u ->
                userNotifRepo.save(new VendorNotification(u, title, message, type, s.getId())));
    }

    private void appendContractActivity(BrandProfessionalContract c, String action, String actor, String note) {
        List<Map<String, Object>> list;
        try {
            list = (c.getActivityHistoryJson() == null || c.getActivityHistoryJson().isBlank())
                    ? new ArrayList<>()
                    : objectMapper.readValue(c.getActivityHistoryJson(), LIST_MAP_TYPE);
        } catch (Exception e) {
            list = new ArrayList<>();
        }
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("action", action);
        item.put("actor", actor);
        item.put("note", note);
        item.put("timestamp", LocalDateTime.now().toString());
        list.add(item);
        try {
            c.setActivityHistoryJson(objectMapper.writeValueAsString(list));
        } catch (Exception ignored) {}
    }

    public Map<String, Object> toDto(ProductSeedingShipment s, boolean brandView) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("brandId", s.getBrandId());
        m.put("brandName", s.getBrandName());
        m.put("contractId", s.getContractId());
        m.put("campaignId", s.getCampaignId());
        m.put("invitationId", s.getInvitationId());
        m.put("talentId", s.getTalentId());
        m.put("professionalName", s.getProfessionalName());
        m.put("professionalEmail", s.getProfessionalEmail());
        m.put("productNameSku", s.getProductNameSku());
        m.put("courierPartner", s.getCourierPartner());
        m.put("trackingId", s.getTrackingId());
        m.put("trackingUrl", s.getTrackingUrl());
        m.put("status", s.getStatus());
        m.put("addressUnlocked", s.isAddressUnlocked());
        if (!brandView || s.isAddressUnlocked()) {
            m.put("shippingAddress", s.getShippingAddress());
            m.put("pinCode", s.getPinCode());
            m.put("contactNumber", s.getContactNumber());
        } else {
            m.put("shippingAddress", null);
            m.put("pinCode", null);
            m.put("contactNumber", null);
        }
        m.put("deliverableDeadlinePaused", s.isDeliverableDeadlinePaused());
        m.put("shippedAt", s.getShippedAt());
        m.put("deliveredAt", s.getDeliveredAt());
        m.put("confirmedReceivedAt", s.getConfirmedReceivedAt());
        m.put("countdownStartedAt", s.getCountdownStartedAt());
        m.put("countdownTargetAt", s.getCountdownTargetAt());
        m.put("creationWindowDays", s.getCreationWindowDays());
        m.put("complaintStatus", s.getComplaintStatus());
        m.put("complaintReason", s.getComplaintReason());
        m.put("complaintReportedAt", s.getComplaintReportedAt());
        m.put("createdAt", s.getCreatedAt());
        m.put("updatedAt", s.getUpdatedAt());
        return m;
    }

    private static String safe(String s) { return s == null ? "" : s; }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
    private static Long parseLong(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        return Long.valueOf(String.valueOf(o).trim());
    }
}
