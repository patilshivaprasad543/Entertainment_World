package com.talentplatform.brand.service;

import com.example.demo.model.PlatformPaymentRecord;
import com.example.demo.model.UserAccount;
import com.example.demo.model.VendorNotification;
import com.example.demo.model.UserRole;
import com.example.demo.repository.PlatformPaymentRecordRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.talentplatform.brand.dto.DirectHireDtos.*;
import com.talentplatform.brand.enums.*;
import com.talentplatform.brand.model.*;
import com.talentplatform.brand.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class BrandDirectHireService {

    private final CampaignRepository campaignRepository;
    private final RoleSlotRepository roleSlotRepository;
    private final SlotApplicationRepository applicationRepository;
    private final DirectContractRepository contractRepository;
    private final EscrowPaymentRepository escrowPaymentRepository;
    private final DeliverableRepository deliverableRepository;
    private final PaymentInvoiceRepository invoiceRepository;

    @Autowired(required = false)
    private BrandProfileRepository brandProfileRepository;

    @Autowired(required = false)
    private NotificationRepository brandNotificationRepository;

    @Autowired(required = false)
    private UserAccountRepository userAccountRepository;

    @Autowired(required = false)
    private VendorNotificationRepository vendorNotificationRepository;

    @Autowired(required = false)
    private PlatformPaymentRecordRepository platformPaymentRecordRepository;

    @Autowired(required = false)
    private com.example.demo.service.ProfessionalAvailabilitySyncService availabilitySyncService;

    public BrandDirectHireService(
            CampaignRepository campaignRepository,
            RoleSlotRepository roleSlotRepository,
            SlotApplicationRepository applicationRepository,
            DirectContractRepository contractRepository,
            EscrowPaymentRepository escrowPaymentRepository,
            DeliverableRepository deliverableRepository,
            PaymentInvoiceRepository invoiceRepository) {
        this.campaignRepository = campaignRepository;
        this.roleSlotRepository = roleSlotRepository;
        this.applicationRepository = applicationRepository;
        this.contractRepository = contractRepository;
        this.escrowPaymentRepository = escrowPaymentRepository;
        this.deliverableRepository = deliverableRepository;
        this.invoiceRepository = invoiceRepository;
    }

    // 1. Multi-Slot Campaign Creation
    public Campaign createMultiSlotCampaign(Long brandId, CreateMultiSlotCampaignRequest request) {
        Campaign campaign = new Campaign();
        campaign.setBrandId(brandId);
        campaign.setTitle(request.getTitle());
        campaign.setBrief(request.getDescription());
        campaign.setShootType(request.getShootType() != null ? request.getShootType() : "Commercial Campaign");
        campaign.setLocation(request.getLocation() != null ? request.getLocation() : "Mumbai, India");
        campaign.setShootCity(campaign.getLocation());
        campaign.setStartDate(request.getStartDate());
        campaign.setEndDate(request.getEndDate());
        campaign.setMoodBoardUrl(request.getMoodBoardUrl());
        campaign.setProfessionalTypes(request.getProfessionalTypes());
        campaign.setContractDuration(request.getContractDuration());
        campaign.setDeliverables(request.getDeliverables());
        campaign.setApplicationInstructions(request.getApplicationInstructions());
        campaign.setStatus("ACCEPTING_APPLICATIONS");
        campaign.setCreatedAt(LocalDateTime.now());
        Campaign saved = campaignRepository.save(campaign);

        if (request.getSlots() != null && !request.getSlots().isEmpty()) {
            for (RoleSlotItemDto slotDto : request.getSlots()) {
                RoleSlot slot = new RoleSlot(
                        saved.getId(),
                        slotDto.getRoleTitle(),
                        slotDto.getSkillCategory(),
                        slotDto.getHeadcountNeeded() > 0 ? slotDto.getHeadcountNeeded() : 1,
                        slotDto.getRateInr() != null ? slotDto.getRateInr() : BigDecimal.ZERO,
                        slotDto.getRateType() != null ? slotDto.getRateType() : "FIXED",
                        slotDto.getUsageRights() != null ? slotDto.getUsageRights() : "Digital + Social Media Ads (1 Year)",
                        slotDto.getAuditionPrompt()
                );
                roleSlotRepository.save(slot);
            }
        }
        return saved;
    }

    public RoleSlot addRoleSlotToCampaign(Long campaignId, RoleSlotItemDto slotDto) {
        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found: " + campaignId));

        RoleSlot slot = new RoleSlot(
                campaign.getId(),
                slotDto.getRoleTitle(),
                slotDto.getSkillCategory(),
                slotDto.getHeadcountNeeded() > 0 ? slotDto.getHeadcountNeeded() : 1,
                slotDto.getRateInr() != null ? slotDto.getRateInr() : BigDecimal.ZERO,
                slotDto.getRateType() != null ? slotDto.getRateType() : "FIXED",
                slotDto.getUsageRights() != null ? slotDto.getUsageRights() : "Digital Media Rights",
                slotDto.getAuditionPrompt()
        );
        return roleSlotRepository.save(slot);
    }

    // 2. Application & Shortlisting Engine
    public SlotApplication applyToRoleSlot(Long roleSlotId, ApplicationSubmissionDto appDto) {
        RoleSlot slot = roleSlotRepository.findById(roleSlotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "RoleSlot not found: " + roleSlotId));

        if (slot.getStatus() == RoleSlotStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "RoleSlot is closed for new applications.");
        }

        SlotApplication application = new SlotApplication();
        application.setRoleSlotId(slot.getId());
        application.setCampaignId(slot.getCampaignId());
        application.setProfessionalId(appDto.getProfessionalId() != null ? appDto.getProfessionalId() : 101L);
        application.setProfessionalName(appDto.getProfessionalName() != null ? appDto.getProfessionalName() : "Applicant Professional");
        application.setProfessionalCategory(appDto.getProfessionalCategory() != null ? appDto.getProfessionalCategory() : slot.getSkillCategory());
        application.setPortfolioUrl(appDto.getPortfolioUrl());
        application.setProposedQuoteInr(appDto.getProposedQuoteInr() != null && appDto.getProposedQuoteInr().compareTo(BigDecimal.ZERO) > 0
                ? appDto.getProposedQuoteInr() : slot.getRateInr());
        application.setAuditionSubmission(appDto.getAuditionSubmission());
        application.setAuditionMediaUrl(appDto.getAuditionMediaUrl());
        application.setStatus(SlotApplicationStatus.APPLIED);
        application.setAppliedAt(LocalDateTime.now());
        application.setUpdatedAt(LocalDateTime.now());

        SlotApplication saved = applicationRepository.save(application);
        campaignRepository.findById(slot.getCampaignId()).ifPresent(c -> notifyBrand(
                c.getBrandId(),
                "DIRECT_HIRE_APPLICATION",
                saved.getProfessionalName() + " applied for role \"" + slot.getRoleTitle() + "\" in \"" + c.getTitle() + "\"."
        ));
        return saved;
    }

    public SlotApplication updateApplicationStatus(Long applicationId, SlotApplicationStatus newStatus) {
        SlotApplication app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found: " + applicationId));
        app.setStatus(newStatus);
        app.setUpdatedAt(LocalDateTime.now());
        SlotApplication saved = applicationRepository.save(app);
        if (newStatus == SlotApplicationStatus.SHORTLISTED) {
            roleSlotRepository.findById(saved.getRoleSlotId()).ifPresent(slot ->
                    notifyProfessional(saved.getProfessionalId(),
                            "Shortlisted for Brand Role: " + slot.getRoleTitle(),
                            "You have been shortlisted for \"" + slot.getRoleTitle() + "\".",
                            "BRAND_DIRECT_HIRE_SHORTLISTED",
                            saved.getId()));
        }
        return saved;
    }

    // STATE TRANSITION 1: sendOfferToProfessional(applicationId)
    public DirectContract sendOfferToProfessional(Long applicationId) {
        SlotApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found: " + applicationId));

        if (application.getStatus() == SlotApplicationStatus.REJECTED || application.getStatus() == SlotApplicationStatus.DECLINED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot send offer to an application with status: " + application.getStatus());
        }

        RoleSlot slot = roleSlotRepository.findById(application.getRoleSlotId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Associated RoleSlot not found"));

        Campaign campaign = campaignRepository.findById(slot.getCampaignId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Associated Campaign not found"));

        // Check if an existing contract already exists for this application
        Optional<DirectContract> existing = contractRepository.findBySlotApplicationId(application.getId());
        if (existing.isPresent()) {
            DirectContract contract = existing.get();
            application.setStatus(SlotApplicationStatus.OFFER_SENT);
            application.setUpdatedAt(LocalDateTime.now());
            applicationRepository.save(application);
            return contract;
        }

        // Generate individual contract
        DirectContract contract = new DirectContract();
        contract.setSlotApplicationId(application.getId());
        contract.setCampaignId(campaign.getId());
        contract.setRoleSlotId(slot.getId());
        contract.setBrandId(campaign.getBrandId());
        contract.setProfessionalId(application.getProfessionalId());
        contract.setProfessionalName(application.getProfessionalName());
        contract.setContractNumber("DHC-" + campaign.getId() + "-" + slot.getId() + "-" + System.currentTimeMillis() % 100000);
        
        BigDecimal agreedRate = (application.getProposedQuoteInr() != null && application.getProposedQuoteInr().compareTo(BigDecimal.ZERO) > 0)
                ? application.getProposedQuoteInr()
                : slot.getRateInr();
        contract.setAgreedRateInr(agreedRate);
        contract.setUsageRights(slot.getUsageRights());
        contract.setContractTerms("Standard Entertainment World Direct Hire Contract: Professional agrees to deliver required role commitments for campaign '"
                + campaign.getTitle() + "' covering " + slot.getRoleTitle() + ". Payment held in escrow and released upon deliverable approval.");
        contract.setContractStatus(ContractStatus.OFFER_GENERATED);
        contract.setGeneratedAt(LocalDateTime.now());

        DirectContract savedContract = contractRepository.save(contract);

        // Update application status to OFFER_SENT
        application.setStatus(SlotApplicationStatus.OFFER_SENT);
        application.setUpdatedAt(LocalDateTime.now());
        applicationRepository.save(application);

        notifyProfessional(
                savedContract.getProfessionalId(),
                "Brand Direct Hire Offer: " + slot.getRoleTitle(),
                "Contract " + savedContract.getContractNumber() + " received for \"" + campaign.getTitle()
                        + "\" (Fee: ₹" + agreedRate.toPlainString() + ").",
                "BRAND_DIRECT_HIRE_OFFER",
                savedContract.getId()
        );

        return savedContract;
    }

    // Helper: Professional accepts the sent offer
    public DirectContract acceptOffer(Long applicationId) {
        SlotApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found: " + applicationId));

        if (application.getStatus() != SlotApplicationStatus.OFFER_SENT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer must be in OFFER_SENT status to accept. Current: " + application.getStatus());
        }

        DirectContract contract = contractRepository.findBySlotApplicationId(application.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found for application: " + applicationId));

        contract.setContractStatus(ContractStatus.SIGNED_BY_PROFESSIONAL);
        contract.setAcceptedAt(LocalDateTime.now());
        contractRepository.save(contract);

        application.setStatus(SlotApplicationStatus.OFFER_ACCEPTED);
        application.setUpdatedAt(LocalDateTime.now());
        applicationRepository.save(application);

        // Increment RoleSlot accepted count
        RoleSlot slot = roleSlotRepository.findById(application.getRoleSlotId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "RoleSlot not found"));
        slot.setAcceptedCount(slot.getAcceptedCount() + 1);
        if (slot.getAcceptedCount() >= slot.getHeadcountNeeded()) {
            slot.setStatus(RoleSlotStatus.FILLED);
        } else {
            slot.setStatus(RoleSlotStatus.PARTIALLY_FILLED);
        }
        roleSlotRepository.save(slot);

        // Check if all slots in the campaign have reached headcount
        checkAndUpdateCampaignReadiness(slot.getCampaignId());

        campaignRepository.findById(slot.getCampaignId()).ifPresent(c -> notifyBrand(
                c.getBrandId(),
                "DIRECT_HIRE_OFFER_ACCEPTED",
                application.getProfessionalName() + " accepted offer " + contract.getContractNumber()
                        + " for role \"" + slot.getRoleTitle() + "\"."
        ));
        if (availabilitySyncService != null) {
            availabilitySyncService.syncForUserId(contract.getProfessionalId());
        }

        return contract;
    }

    public DirectContract declineOffer(Long applicationId) {
        SlotApplication application = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found: " + applicationId));
        if (application.getStatus() != SlotApplicationStatus.OFFER_SENT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer must be in OFFER_SENT status to decline. Current: " + application.getStatus());
        }
        application.setStatus(SlotApplicationStatus.DECLINED);
        application.setUpdatedAt(LocalDateTime.now());
        applicationRepository.save(application);

        DirectContract contract = contractRepository.findBySlotApplicationId(application.getId()).orElse(null);
        if (contract != null) {
            contract.setContractStatus(ContractStatus.CANCELLED);
            contract = contractRepository.save(contract);
            if (availabilitySyncService != null) {
                availabilitySyncService.syncForUserId(contract.getProfessionalId());
            }
        }
        campaignRepository.findById(application.getCampaignId()).ifPresent(c -> notifyBrand(
                c.getBrandId(),
                "DIRECT_HIRE_OFFER_DECLINED",
                application.getProfessionalName() + " declined the offer for \"" + c.getTitle() + "\"."
        ));
        return contract;
    }

    private void checkAndUpdateCampaignReadiness(Long campaignId) {
        Campaign campaign = campaignRepository.findById(campaignId).orElse(null);
        if (campaign == null) return;

        List<RoleSlot> allSlots = roleSlotRepository.findByCampaignId(campaignId);
        boolean allFilled = !allSlots.isEmpty() && allSlots.stream().allMatch(s -> s.getAcceptedCount() >= s.getHeadcountNeeded());

        if (allFilled && "ACCEPTING_APPLICATIONS".equalsIgnoreCase(campaign.getStatus())) {
            campaign.setStatus("READY_FOR_ESCROW");
            campaignRepository.save(campaign);
        }
    }

    // STATE TRANSITION 2: fundCampaignEscrow(campaignId, paymentDetails)
    public EscrowPayment fundCampaignEscrow(Long campaignId, PaymentDetailsDto paymentDetails) {
        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found: " + campaignId));

        List<RoleSlot> slots = roleSlotRepository.findByCampaignId(campaignId);
        if (slots.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot fund escrow: Campaign has no configured RoleSlots.");
        }

        // VALIDATION: Validate that slot headcounts are met before locking funds!
        List<String> unmetSlots = new ArrayList<>();
        for (RoleSlot slot : slots) {
            if (slot.getAcceptedCount() < slot.getHeadcountNeeded()) {
                unmetSlots.add(String.format("Slot '%s' requires %d professional(s), but only has %d accepted.",
                        slot.getRoleTitle(), slot.getHeadcountNeeded(), slot.getAcceptedCount()));
            }
        }

        if (!unmetSlots.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot fund escrow. Slot headcount requirements not met: " + String.join(" | ", unmetSlots));
        }

        // Calculate consolidated checkout amount: Total Talent Fees + Platform Fee (10%) + 18% GST on Platform Fee
        List<DirectContract> acceptedContracts = contractRepository.findByCampaignId(campaignId).stream()
                .filter(c -> c.getContractStatus() == ContractStatus.SIGNED_BY_PROFESSIONAL || c.getContractStatus() == ContractStatus.OFFER_GENERATED)
                .toList();

        BigDecimal totalTalentFees = acceptedContracts.stream()
                .map(DirectContract::getAgreedRateInr)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal platformFeePercentage = new BigDecimal("10.00");
        BigDecimal platformFee = totalTalentFees.multiply(new BigDecimal("0.10")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal gstPercentage = new BigDecimal("18.00");
        BigDecimal gstAmount = platformFee.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalCheckoutAmount = totalTalentFees.add(platformFee).add(gstAmount).setScale(2, RoundingMode.HALF_UP);

        // Record EscrowPayment
        EscrowPayment escrow = new EscrowPayment();
        escrow.setCampaignId(campaignId);
        escrow.setBrandId(campaign.getBrandId());
        escrow.setEscrowTransactionRef("ESC-TXN-" + campaignId + "-" + System.currentTimeMillis() % 1000000);
        escrow.setTotalTalentFees(totalTalentFees);
        escrow.setPlatformFeePercentage(platformFeePercentage);
        escrow.setPlatformFee(platformFee);
        escrow.setGstPercentage(gstPercentage);
        escrow.setGstAmount(gstAmount);
        escrow.setTotalCheckoutAmount(totalCheckoutAmount);
        escrow.setPaymentMethod(paymentDetails != null && paymentDetails.getPaymentMethod() != null ? paymentDetails.getPaymentMethod() : "DEMO_ESCROW");
        escrow.setEscrowStatus(EscrowStatus.FUNDED_HELD);
        escrow.setFundedAt(LocalDateTime.now());
        EscrowPayment savedEscrow = escrowPaymentRepository.save(escrow);

        // Lock all accepted contracts into escrow
        for (DirectContract contract : acceptedContracts) {
            contract.setContractStatus(ContractStatus.LOCKED_IN_ESCROW);
            contract.setLockedAt(LocalDateTime.now());
            contractRepository.save(contract);
            if (availabilitySyncService != null) {
                availabilitySyncService.syncForUserId(contract.getProfessionalId());
            }
        }

        // Update Campaign status to IN_PROGRESS and mark escrow funded
        campaign.setStatus("IN_PROGRESS");
        campaign.setEscrowFunded(true);
        campaign.setTotalTalentFees(totalTalentFees);
        campaign.setPlatformFee(platformFee);
        campaign.setGstAmount(gstAmount);
        campaign.setTotalEscrowAmount(totalCheckoutAmount);
        campaignRepository.save(campaign);

        return savedEscrow;
    }

    // 4. Execution Workspace Call Sheet & Deliverables
    public Campaign updateWorkspaceCallSheet(Long campaignId, WorkspaceCallSheetDto dto) {
        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found: " + campaignId));
        if (dto.getCallSheetNotes() != null) campaign.setCallSheetNotes(dto.getCallSheetNotes());
        if (dto.getLocationPinUrl() != null) campaign.setLocationPinUrl(dto.getLocationPinUrl());
        return campaignRepository.save(campaign);
    }

    public Deliverable submitDeliverable(DeliverableSubmissionDto dto) {
        DirectContract contract = contractRepository.findById(dto.getDirectContractId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found: " + dto.getDirectContractId()));

        Deliverable deliverable = new Deliverable();
        deliverable.setDirectContractId(contract.getId());
        deliverable.setCampaignId(contract.getCampaignId());
        deliverable.setProfessionalId(contract.getProfessionalId());
        deliverable.setProfessionalName(contract.getProfessionalName());
        deliverable.setMilestoneTitle(dto.getMilestoneTitle() != null ? dto.getMilestoneTitle() : "Campaign Deliverable Submission");
        deliverable.setFileUrl(dto.getFileUrl());
        deliverable.setSubmissionNotes(dto.getSubmissionNotes());
        deliverable.setStatus(DeliverableStatus.PENDING_REVIEW);
        deliverable.setSubmittedAt(LocalDateTime.now());
        deliverable.setGrossTalentFee(contract.getAgreedRateInr());

        Deliverable saved = deliverableRepository.save(deliverable);
        campaignRepository.findById(contract.getCampaignId()).ifPresent(c -> notifyBrand(
                c.getBrandId(),
                "DIRECT_HIRE_DELIVERABLE",
                contract.getProfessionalName() + " submitted deliverable \"" + saved.getMilestoneTitle() + "\" for \"" + c.getTitle() + "\"."
        ));
        return saved;
    }

    public Deliverable requestRevision(Long deliverableId, String revisionNotes) {
        Deliverable deliverable = deliverableRepository.findById(deliverableId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deliverable not found: " + deliverableId));
        deliverable.setStatus(DeliverableStatus.REVISION_REQUESTED);
        deliverable.setRevisionNotes(revisionNotes);
        deliverable.setReviewedAt(LocalDateTime.now());
        Deliverable saved = deliverableRepository.save(deliverable);
        notifyProfessional(
                saved.getProfessionalId(),
                "Deliverable Revision Requested: " + saved.getMilestoneTitle(),
                revisionNotes != null && !revisionNotes.isBlank() ? revisionNotes : "Please review and resubmit your deliverable.",
                "BRAND_DIRECT_HIRE_REVISION",
                saved.getId()
        );
        return saved;
    }

    // STATE TRANSITION 3: approveDeliverableAndReleasePayout(deliverableId)
    public Deliverable approveDeliverableAndReleasePayout(Long deliverableId) {
        Deliverable deliverable = deliverableRepository.findById(deliverableId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deliverable not found: " + deliverableId));

        if (deliverable.getStatus() == DeliverableStatus.APPROVED && deliverable.isPayoutReleased()) {
            return deliverable; // Already processed
        }

        DirectContract contract = contractRepository.findById(deliverable.getDirectContractId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found"));

        Campaign campaign = campaignRepository.findById(deliverable.getCampaignId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found"));

        if (campaign.isDisputeFrozen() || contract.isDisputeFrozen()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Payout release is frozen while an active dispute is under review.");
        }

        deliverable.setStatus(DeliverableStatus.APPROVED);
        deliverable.setReviewedAt(LocalDateTime.now());

        // Payout math:
        // Gross Talent Fee (Contract agreed rate)
        BigDecimal grossFee = contract.getAgreedRateInr();
        // Platform Commission deduction: 10%
        BigDecimal commission = grossFee.multiply(new BigDecimal("0.10")).setScale(2, RoundingMode.HALF_UP);
        // TDS deduction under Section 194J / 194C: 2%
        BigDecimal tds = grossFee.multiply(new BigDecimal("0.02")).setScale(2, RoundingMode.HALF_UP);
        // Net Payout Amount to Professional Payout Queue
        BigDecimal netPayout = grossFee.subtract(commission).subtract(tds).setScale(2, RoundingMode.HALF_UP);

        // Generate Consolidated GST Invoice for the Brand
        String invoiceNumber = "INV-GST-" + campaign.getId() + "-" + System.currentTimeMillis() % 100000;
        PaymentInvoice invoice = new PaymentInvoice();
        invoice.setBrandId(campaign.getBrandId());
        invoice.setInvoiceNumber(invoiceNumber);
        invoice.setSubtotal(grossFee);
        invoice.setGstAmount(commission.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP));
        invoice.setTdsAmount(tds);
        invoice.setTotalAmount(grossFee.add(invoice.getGstAmount()));
        invoice.setStatus("PAID");
        invoice.setCreatedAt(LocalDateTime.now());
        invoiceRepository.save(invoice);

        deliverable.setPayoutReleased(true);
        deliverable.setGrossTalentFee(grossFee);
        deliverable.setPlatformCommission(commission);
        deliverable.setTdsDeduction(tds);
        deliverable.setNetPayoutAmount(netPayout);
        deliverable.setGstInvoiceNumber(invoiceNumber);

        Deliverable savedDeliverable = deliverableRepository.save(deliverable);

        // Mark direct contract completed
        contract.setContractStatus(ContractStatus.COMPLETED);
        contractRepository.save(contract);

        recordDirectHirePayment(campaign, contract, savedDeliverable);
        notifyProfessional(
                savedDeliverable.getProfessionalId(),
                "Brand Direct Hire Payout Released: " + savedDeliverable.getMilestoneTitle(),
                "Deliverable approved for \"" + campaign.getTitle() + "\". Net payout: ₹"
                        + netPayout.toPlainString() + " (" + invoiceNumber + ").",
                "BRAND_DIRECT_HIRE_PAYOUT",
                savedDeliverable.getId()
        );

        // Check if all deliverables for this campaign are approved
        List<Deliverable> campaignDeliverables = deliverableRepository.findByCampaignId(campaign.getId());
        boolean allApproved = !campaignDeliverables.isEmpty() && campaignDeliverables.stream().allMatch(d -> d.getStatus() == DeliverableStatus.APPROVED);
        if (allApproved) {
            campaign.setStatus("COMPLETED");
            campaignRepository.save(campaign);
        }

        return savedDeliverable;
    }

    // Query Methods for Brand UI
    public Map<String, Object> getCampaignOverview(Long campaignId) {
        Campaign campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found: " + campaignId));

        List<RoleSlot> slots = roleSlotRepository.findByCampaignId(campaignId);
        List<SlotApplication> applications = applicationRepository.findByCampaignId(campaignId);
        List<DirectContract> contracts = contractRepository.findByCampaignId(campaignId);
        List<EscrowPayment> escrows = escrowPaymentRepository.findByCampaignId(campaignId);
        List<Deliverable> deliverables = deliverableRepository.findByCampaignId(campaignId);

        Map<String, Object> response = new HashMap<>();
        response.put("campaign", campaign);
        response.put("slots", slots);
        response.put("applications", applications);
        response.put("contracts", contracts);
        response.put("escrows", escrows);
        response.put("deliverables", deliverables);

        return response;
    }

    public List<RoleSlot> getCampaignSlots(Long campaignId) {
        return roleSlotRepository.findByCampaignId(campaignId);
    }

    public List<SlotApplication> getSlotApplications(Long slotId) {
        return applicationRepository.findByRoleSlotId(slotId);
    }

    // Query Methods for Professionals (Actors & Influencers)
    public List<Map<String, Object>> listOpenOpportunitiesForProfessional(UserAccount me) {
        Set<String> openStatuses = Set.of("ACTIVE", "ACCEPTING_APPLICATIONS", "PUBLISHED", "APPROVED", "LIVE", "READY_FOR_ESCROW");
        List<RoleSlot> allSlots = roleSlotRepository.findAll();
        if (allSlots.isEmpty()) return List.of();

        Map<Long, List<RoleSlot>> slotsByCampaign = allSlots.stream()
                .collect(Collectors.groupingBy(RoleSlot::getCampaignId, LinkedHashMap::new, Collectors.toList()));
        Map<Long, BrandProfile> brandsById = brandProfileRepository == null
                ? Map.of()
                : brandProfileRepository.findAll().stream().collect(Collectors.toMap(BrandProfile::getId, Function.identity()));
        Map<Long, SlotApplication> myAppBySlotId = applicationRepository.findByProfessionalIdOrderByIdDesc(me.getId()).stream()
                .collect(Collectors.toMap(SlotApplication::getRoleSlotId, Function.identity(), (a, b) -> a));

        List<Map<String, Object>> out = new ArrayList<>();
        List<Campaign> campaigns = new ArrayList<>(campaignRepository.findAllById(slotsByCampaign.keySet()));
        campaigns.sort(Comparator.comparing(Campaign::getId, Comparator.nullsLast(Comparator.reverseOrder())));
        for (Campaign c : campaigns) {
            String st = c.getStatus() != null ? c.getStatus().trim().toUpperCase(Locale.ROOT) : "";
            if (!openStatuses.contains(st)) continue;
            List<RoleSlot> slots = slotsByCampaign.getOrDefault(c.getId(), List.of());
            if (slots.isEmpty()) continue;

            BrandProfile bp = c.getBrandId() != null ? brandsById.get(c.getBrandId()) : null;
            List<Map<String, Object>> slotViews = new ArrayList<>();
            for (RoleSlot s : slots) {
                SlotApplication myApp = myAppBySlotId.get(s.getId());
                Map<String, Object> sm = new LinkedHashMap<>();
                sm.put("id", s.getId());
                sm.put("roleTitle", s.getRoleTitle());
                sm.put("skillCategory", s.getSkillCategory());
                sm.put("headcountNeeded", s.getHeadcountNeeded());
                sm.put("acceptedCount", s.getAcceptedCount());
                sm.put("rateInr", s.getRateInr());
                sm.put("rateType", s.getRateType());
                sm.put("usageRights", s.getUsageRights());
                sm.put("auditionPrompt", s.getAuditionPrompt());
                sm.put("status", s.getStatus().name());
                sm.put("alreadyApplied", myApp != null && myApp.getStatus() != SlotApplicationStatus.DECLINED && myApp.getStatus() != SlotApplicationStatus.REJECTED);
                sm.put("myApplicationId", myApp != null ? myApp.getId() : null);
                sm.put("myApplicationStatus", myApp != null ? myApp.getStatus().name() : null);
                slotViews.add(sm);
            }

            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("campaignId", c.getId());
            cm.put("brandId", c.getBrandId());
            cm.put("brandName", bp != null && bp.getBrandName() != null && !bp.getBrandName().isBlank() ? bp.getBrandName() : "Verified Brand");
            cm.put("title", c.getTitle());
            cm.put("shootType", c.getShootType());
            cm.put("location", c.getShootCity() != null && !c.getShootCity().isBlank() ? c.getShootCity() : c.getLocation());
            cm.put("startDate", c.getStartDate());
            cm.put("endDate", c.getEndDate());
            cm.put("deliverables", c.getDeliverables());
            cm.put("brief", c.getBrief());
            cm.put("applicationInstructions", c.getApplicationInstructions());
            cm.put("status", c.getStatus());
            cm.put("escrowFunded", c.isEscrowFunded());
            cm.put("slots", slotViews);
            out.add(cm);
        }
        return out;
    }

    public List<Map<String, Object>> listApplicationsForProfessional(UserAccount me) {
        List<SlotApplication> apps = applicationRepository.findByProfessionalIdOrderByIdDesc(me.getId());
        if (apps.isEmpty()) return List.of();

        Set<Long> campIds = apps.stream().map(SlotApplication::getCampaignId).collect(Collectors.toSet());
        Set<Long> slotIds = apps.stream().map(SlotApplication::getRoleSlotId).collect(Collectors.toSet());

        Map<Long, Campaign> campById = campaignRepository.findAllById(campIds).stream()
                .collect(Collectors.toMap(Campaign::getId, Function.identity()));
        Map<Long, RoleSlot> slotById = roleSlotRepository.findAllById(slotIds).stream()
                .collect(Collectors.toMap(RoleSlot::getId, Function.identity()));
        Map<Long, BrandProfile> brandById = brandProfileRepository == null
                ? Map.of()
                : brandProfileRepository.findAll().stream().collect(Collectors.toMap(BrandProfile::getId, Function.identity()));
        Map<Long, DirectContract> contractByAppId = contractRepository.findByProfessionalIdOrderByIdDesc(me.getId()).stream()
                .collect(Collectors.toMap(DirectContract::getSlotApplicationId, Function.identity(), (a, b) -> a));
        Map<Long, List<Deliverable>> delivsByContractId = deliverableRepository.findByProfessionalIdOrderByIdDesc(me.getId()).stream()
                .collect(Collectors.groupingBy(Deliverable::getDirectContractId));

        List<Map<String, Object>> out = new ArrayList<>();
        for (SlotApplication a : apps) {
            Campaign c = campById.get(a.getCampaignId());
            RoleSlot s = slotById.get(a.getRoleSlotId());
            BrandProfile bp = c != null && c.getBrandId() != null ? brandById.get(c.getBrandId()) : null;
            DirectContract dc = contractByAppId.get(a.getId());
            List<Deliverable> delivs = dc != null ? delivsByContractId.getOrDefault(dc.getId(), List.of()) : List.of();

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("applicationId", a.getId());
            m.put("campaignId", a.getCampaignId());
            m.put("roleSlotId", a.getRoleSlotId());
            m.put("brandId", c != null ? c.getBrandId() : null);
            m.put("brandName", bp != null && bp.getBrandName() != null && !bp.getBrandName().isBlank() ? bp.getBrandName() : "Verified Brand");
            m.put("campaignTitle", c != null ? c.getTitle() : "Brand Campaign #" + a.getCampaignId());
            m.put("campaignStatus", c != null ? c.getStatus() : "");
            m.put("escrowFunded", c != null && c.isEscrowFunded());
            m.put("callSheetNotes", c != null ? c.getCallSheetNotes() : null);
            m.put("locationPinUrl", c != null ? c.getLocationPinUrl() : null);
            m.put("location", c != null && c.getShootCity() != null ? c.getShootCity() : (c != null ? c.getLocation() : ""));
            m.put("roleTitle", s != null ? s.getRoleTitle() : a.getProfessionalCategory());
            m.put("skillCategory", s != null ? s.getSkillCategory() : a.getProfessionalCategory());
            m.put("rateInr", s != null ? s.getRateInr() : a.getProposedQuoteInr());
            m.put("rateType", s != null ? s.getRateType() : "FIXED");
            m.put("usageRights", s != null ? s.getUsageRights() : "");
            m.put("proposedQuoteInr", a.getProposedQuoteInr());
            m.put("status", a.getStatus().name());
            m.put("appliedAt", a.getAppliedAt() != null ? a.getAppliedAt().toString() : "");
            if (dc != null) {
                Map<String, Object> cm = new LinkedHashMap<>();
                cm.put("id", dc.getId());
                cm.put("contractNumber", dc.getContractNumber());
                cm.put("agreedRateInr", dc.getAgreedRateInr());
                cm.put("usageRights", dc.getUsageRights());
                cm.put("contractTerms", dc.getContractTerms());
                cm.put("contractStatus", dc.getContractStatus().name());
                cm.put("disputeFrozen", dc.isDisputeFrozen());
                cm.put("generatedAt", dc.getGeneratedAt() != null ? dc.getGeneratedAt().toString() : "");
                cm.put("acceptedAt", dc.getAcceptedAt() != null ? dc.getAcceptedAt().toString() : "");
                cm.put("lockedAt", dc.getLockedAt() != null ? dc.getLockedAt().toString() : "");
                m.put("contract", cm);
            } else {
                m.put("contract", null);
            }
            m.put("deliverables", delivs.stream().map(d -> {
                Map<String, Object> dm = new LinkedHashMap<>();
                dm.put("id", d.getId());
                dm.put("milestoneTitle", d.getMilestoneTitle());
                dm.put("fileUrl", d.getFileUrl());
                dm.put("submissionNotes", d.getSubmissionNotes());
                dm.put("revisionNotes", d.getRevisionNotes());
                dm.put("status", d.getStatus().name());
                dm.put("payoutReleased", d.isPayoutReleased());
                dm.put("grossTalentFee", d.getGrossTalentFee());
                dm.put("platformCommission", d.getPlatformCommission());
                dm.put("tdsDeduction", d.getTdsDeduction());
                dm.put("netPayoutAmount", d.getNetPayoutAmount());
                dm.put("gstInvoiceNumber", d.getGstInvoiceNumber());
                dm.put("submittedAt", d.getSubmittedAt() != null ? d.getSubmittedAt().toString() : "");
                return dm;
            }).toList());
            out.add(m);
        }
        return out;
    }

    private void notifyBrand(Long brandId, String type, String message) {
        if (brandNotificationRepository == null || brandId == null) return;
        Notification n = new Notification();
        n.setBrandId(brandId);
        n.setType(type);
        n.setMessage(message);
        n.setRead(false);
        brandNotificationRepository.save(n);
    }

    private void notifyProfessional(Long professionalUserId, String title, String message, String type, Long refId) {
        if (vendorNotificationRepository == null || userAccountRepository == null || professionalUserId == null || professionalUserId <= 0) return;
        userAccountRepository.findById(professionalUserId)
                .filter(u -> u.getRole() == UserRole.ACTOR || u.getRole() == UserRole.INFLUENCER)
                .ifPresent(u -> vendorNotificationRepository.save(new VendorNotification(u, title, message, type, refId)));
    }

    private void recordDirectHirePayment(Campaign campaign, DirectContract contract, Deliverable deliv) {
        if (platformPaymentRecordRepository == null || userAccountRepository == null || brandProfileRepository == null) return;
        UserAccount receiver = contract.getProfessionalId() != null && contract.getProfessionalId() > 0
                ? userAccountRepository.findById(contract.getProfessionalId()).orElse(null)
                : null;
        if (receiver == null) return;
        UserAccount payer = brandProfileRepository.findById(campaign.getBrandId())
                .map(b -> userAccountRepository.findByEmailAndRole(b.getAccountEmail().trim().toLowerCase(Locale.ROOT), UserRole.BRAND).orElse(null))
                .orElse(null);
        if (payer == null) return;

        PlatformPaymentRecord rec = new PlatformPaymentRecord();
        rec.setTransactionReference(deliv.getGstInvoiceNumber() != null ? deliv.getGstInvoiceNumber() : contract.getContractNumber());
        rec.setRelatedModule("BRAND_DIRECT_HIRE");
        rec.setRelatedRecordId(deliv.getId());
        rec.setPayer(payer);
        rec.setReceiver(receiver);
        rec.setTotalAmount(deliv.getGrossTalentFee());
        rec.setAdvanceAmount(BigDecimal.ZERO);
        rec.setPaidAmount(deliv.getNetPayoutAmount() != null ? deliv.getNetPayoutAmount() : deliv.getGrossTalentFee());
        rec.setPendingAmount(BigDecimal.ZERO);
        rec.setPaymentMethod("RAZORPAY_ESCROW");
        rec.setPaymentDate(LocalDate.now());
        rec.setPaymentStatus("PAID");
        rec.setDescription("Brand Direct Hire payout released for " + campaign.getTitle() + " (" + contract.getContractNumber() + ")");
        rec.setCreatedAt(LocalDateTime.now());
        rec.setUpdatedAt(LocalDateTime.now());
        platformPaymentRecordRepository.save(rec);
    }
}
