package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.InfluencerBrandPromotionService;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.enums.HireRequestStatus;
import com.talentplatform.brand.model.*;
import com.talentplatform.brand.repository.*;
import com.talentplatform.brand.service.BrandProfessionalContractService;
import com.talentplatform.brand.service.SubscriptionGuardService;
import com.talentplatform.brand.service.WorkspaceAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/brand")
public class BrandAiController {

    private final SubscriptionGuardService guard;
    private final WorkspaceAccessService accessService;
    private final SessionAuthService sessionAuthService;
    private final CampaignRepository campaigns;
    private final BrandCampaignPitchRepository pitches;
    private final HireRequestRepository requests;
    private final NotificationRepository notifications;
    private final TeamMemberRepository members;
    private final PaymentInvoiceRepository invoices;
    private final WishlistItemRepository wishlists;
    private final BrandPromotionalVideoRepository videos;
    private final InfluencerTeamSquadRepository squads;
    private final BrandProfessionalContractService contractService;
    private final EventVenueEnquiryRepository eventVenueEnquiries;
    private final EventSponsorshipApplicationRepository sponsorshipApplications;
    private final BrandFollowRepository brandFollows;
    private final BrandProfessionalContractRepository contractsRepo;
    private final ProductSeedingShipmentRepository shipmentsRepo;
    private final ChatMessageRepository chatMessagesRepo;
    private final InfluencerBrandPromotionService influencerBrandPromotionService;
    private final com.talentplatform.brand.bph.service.SponsorshipWorkflowService sponsorshipService;
    private final com.talentplatform.brand.bph.service.BrandBillingSyncService billingSyncService;
    private final com.talentplatform.brand.bph.service.PromotionAgreementService promotionAgreementService;
    private final com.talentplatform.brand.service.EventAgreementService eventAgreementService;

    @Value("${gemini.api.key:${GEMINI_API_KEY:}}")
    private String geminiApiKey;

    @Value("${gemini.api.model:${GEMINI_MODEL:google/gemini-2.0-flash}}")
    private String geminiModel;

    public BrandAiController(SubscriptionGuardService guard,
                             WorkspaceAccessService accessService,
                             SessionAuthService sessionAuthService,
                             CampaignRepository campaigns,
                             BrandCampaignPitchRepository pitches,
                             HireRequestRepository requests,
                             NotificationRepository notifications,
                             TeamMemberRepository members,
                             PaymentInvoiceRepository invoices,
                             WishlistItemRepository wishlists,
                             BrandPromotionalVideoRepository videos,
                             InfluencerTeamSquadRepository squads,
                             BrandProfessionalContractService contractService,
                             EventVenueEnquiryRepository eventVenueEnquiries,
                             EventSponsorshipApplicationRepository sponsorshipApplications,
                             BrandFollowRepository brandFollows,
                             BrandProfessionalContractRepository contractsRepo,
                             ProductSeedingShipmentRepository shipmentsRepo,
                             @Qualifier("brandChatMessageRepository") ChatMessageRepository chatMessagesRepo,
                             InfluencerBrandPromotionService influencerBrandPromotionService,
                             com.talentplatform.brand.bph.service.SponsorshipWorkflowService sponsorshipService,
                             com.talentplatform.brand.bph.service.BrandBillingSyncService billingSyncService,
                             com.talentplatform.brand.bph.service.PromotionAgreementService promotionAgreementService,
                             com.talentplatform.brand.service.EventAgreementService eventAgreementService) {
        this.guard = guard;
        this.accessService = accessService;
        this.sessionAuthService = sessionAuthService;
        this.campaigns = campaigns;
        this.pitches = pitches;
        this.requests = requests;
        this.notifications = notifications;
        this.members = members;
        this.invoices = invoices;
        this.wishlists = wishlists;
        this.videos = videos;
        this.squads = squads;
        this.contractService = contractService;
        this.eventVenueEnquiries = eventVenueEnquiries;
        this.sponsorshipApplications = sponsorshipApplications;
        this.brandFollows = brandFollows;
        this.contractsRepo = contractsRepo;
        this.shipmentsRepo = shipmentsRepo;
        this.chatMessagesRepo = chatMessagesRepo;
        this.influencerBrandPromotionService = influencerBrandPromotionService;
        this.sponsorshipService = sponsorshipService;
        this.billingSyncService = billingSyncService;
        this.promotionAgreementService = promotionAgreementService;
        this.eventAgreementService = eventAgreementService;
    }

    @GetMapping("/{brandId}/ai-welcome")
    public Map<String, Object> welcomeSummary(@PathVariable("brandId") Long brandId,
                                              HttpServletRequest httpRequest) {
        WorkspaceAccessService.WorkspaceMembership membership = accessService.requireAccess(httpRequest, brandId);
        BrandProfile profile = membership.brand();
        String workspaceRole = membership.role() != null ? membership.role().name() : "OWNER";
        String brandName = profile.getBrandName() != null && !profile.getBrandName().isBlank()
                ? profile.getBrandName() : "Your Brand";

        Map<String, Object> promoSummary = influencerBrandPromotionService.getBrandContentSummary(brandId);
        long pendingDraftReviews = ((Number) promoSummary.getOrDefault("pendingDraftReview", 0L)).longValue();
        long publishedReadyForPayout = ((Number) promoSummary.getOrDefault("publishedReadyForPayout", 0L)).longValue();
        List<Map<String, Object>> pastCollaborators = influencerBrandPromotionService.getPastCollaboratorsForBrand(brandId);
        long unratedCollaborators = pastCollaborators.stream().filter(c -> c.get("rating") == null).count();
        long unreadAlerts = notifications.findByBrandIdOrderByCreatedAtDesc(brandId).stream().filter(n -> !n.isRead()).count();

        List<String> highlights = new ArrayList<>();
        if (pendingDraftReviews > 0) {
            highlights.add("• **" + pendingDraftReviews + "** Brand Promotion draft(s) pending review — [Open Brand Promotions](#tab-promotions)");
        }
        if (publishedReadyForPayout > 0) {
            highlights.add("• **" + publishedReadyForPayout + "** published promotion(s) ready for payout — [Open Brand Promotions](#tab-promotions)");
        }
        if (unratedCollaborators > 0) {
            highlights.add("• **" + unratedCollaborators + "** collaborator(s) awaiting your rating — [Rate Creators](#tab-reviews)");
        }
        if (unreadAlerts > 0) {
            highlights.add("• **" + unreadAlerts + "** unread notification(s) — [Requests & Alerts](#tab-requests)");
        }

        String welcomeMarkdown = highlights.isEmpty()
                ? "Welcome back, **" + brandName + "**! Everything looks caught up in your workspace (**" + workspaceRole + "** seat). Ask me for a summary, invoices, or campaign ideas!"
                : "Welcome back, **" + brandName + "**! Here is what needs your attention (**" + workspaceRole + "** seat):\n" + String.join("\n", highlights);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("brandName", brandName);
        out.put("workspaceRole", workspaceRole);
        out.put("pendingDraftReviews", pendingDraftReviews);
        out.put("publishedReadyForPayout", publishedReadyForPayout);
        out.put("unratedCollaborators", unratedCollaborators);
        out.put("unreadAlerts", unreadAlerts);
        out.put("welcomeMarkdown", welcomeMarkdown);
        return out;
    }

    @PostMapping("/{brandId}/ai-assistant")
    public Map<String, Object> askAssistant(@PathVariable("brandId") Long brandId,
                                            @RequestBody Map<String, String> body,
                                            HttpServletRequest httpRequest) {
        WorkspaceAccessService.WorkspaceMembership membership = accessService.requireAccess(httpRequest, brandId);
        BrandProfile profile = membership.brand();
        String workspaceRole = membership.role() != null ? membership.role().name() : "OWNER";

        String prompt = body == null ? "" : body.getOrDefault("prompt", body.getOrDefault("question", "")).trim();
        String mode = body == null ? "support" : body.getOrDefault("mode", "support").trim();
        if (prompt.isEmpty()) {
            return Map.of("reply", "Please enter a question or prompt about your Brand workspace.", "provider", "live-context");
        }

        List<Campaign> brandCampaigns = campaigns.findByBrandId(brandId);
        List<BrandCampaignPitch> brandPitches = pitches.findByBrandIdOrderByCreatedAtDesc(brandId);
        List<Notification> brandNotifications = notifications.findByBrandIdOrderByCreatedAtDesc(brandId);
        long unreadNotifs = brandNotifications.stream().filter(n -> !n.isRead()).count();
        int wishlistCount = wishlists.findByBrandId(brandId).size();
        List<TeamMember> brandMembers = members.findByBrandId(brandId);
        int teamCount = brandMembers.size() + 1;
        long pendingRequests = requests.countByBrandIdAndStatus(brandId, HireRequestStatus.PENDING_RESPONSE);
        long acceptedRequests = requests.countByBrandIdAndStatus(brandId, HireRequestStatus.ACCEPTED);
        long negotiatingRequests = requests.countByBrandIdAndStatus(brandId, HireRequestStatus.NEGOTIATING);
        List<PaymentInvoice> brandInvoices = invoices.findByBrandIdOrderByCreatedAtDesc(brandId);
        List<BrandPromotionalVideo> brandVideos = videos.findByBrandIdOrderByCreatedAtDescIdDesc(brandId);
        List<InfluencerTeamSquad> brandSquads = squads.findByBrandId(brandId);
        List<EventVenueEnquiry> venueEnquiries = eventVenueEnquiries.findByBrandIdOrderByCreatedAtDesc(brandId);
        List<BrandProfessionalContract> brandContracts = contractsRepo.findByBrandIdOrderByUpdatedAtDesc(brandId);
        List<ProductSeedingShipment> brandShipments = shipmentsRepo.findByBrandIdOrderByUpdatedAtDesc(brandId);
        long messageCount = chatMessagesRepo.countByBrandId(brandId);

        Map<String, Object> promoSummary = influencerBrandPromotionService.getBrandContentSummary(brandId);
        List<Map<String, Object>> promoInvoices = influencerBrandPromotionService.getBrandPromotionInvoices(brandId);
        List<Map<String, Object>> pastCollaborators = influencerBrandPromotionService.getPastCollaboratorsForBrand(brandId);
        long completedPromos = ((Number) promoSummary.getOrDefault("completedCampaigns", 0L)).longValue();
        long pendingPromoReviews = ((Number) promoSummary.getOrDefault("pendingDraftReview", 0L)).longValue();
        long changesReqPromos = ((Number) promoSummary.getOrDefault("changesRequested", 0L)).longValue();
        long approvedSchedPromos = ((Number) promoSummary.getOrDefault("approvedAndScheduled", 0L)).longValue();
        long publishedPromoReady = ((Number) promoSummary.getOrDefault("publishedReadyForPayout", 0L)).longValue();
        int totalInvoicesCount = brandInvoices.size() + promoInvoices.size();

        String gstinStatus = (profile.getGstin() != null && !profile.getGstin().isBlank())
                ? "Entered (" + profile.getGstin().trim() + ")" : "Missing";
        List<String> missingProfileFields = new ArrayList<>();
        if (profile.getGstin() == null || profile.getGstin().isBlank()) missingProfileFields.add("GSTIN");
        if (profile.getWebsiteUrl() == null || profile.getWebsiteUrl().isBlank()) missingProfileFields.add("Website");
        if (profile.getAboutCompany() == null || profile.getAboutCompany().isBlank()) missingProfileFields.add("About Company");
        if (profile.getBillingState() == null || profile.getBillingState().isBlank()) missingProfileFields.add("Billing State");

        long contractsAwaitingBrand = brandContracts.stream().filter(c -> "PROFESSIONAL_SIGNED".equalsIgnoreCase(c.getStatus())).count();
        long contractsActive = brandContracts.stream().filter(c -> "ACTIVE".equalsIgnoreCase(c.getStatus())).count();
        LocalDate today = LocalDate.now();
        long contractsExpiringSoon = brandContracts.stream()
                .filter(c -> "ACTIVE".equalsIgnoreCase(c.getStatus()) && c.getEndDate() != null
                        && !c.getEndDate().isBefore(today) && !c.getEndDate().isAfter(today.plusDays(14)))
                .count();

        long shipPending = brandShipments.stream().filter(s -> s.getStatus() == null || s.getStatus().toUpperCase(Locale.ROOT).contains("PENDING")).count();
        long shipInTransit = brandShipments.stream().filter(s -> s.getStatus() != null && (s.getStatus().toUpperCase(Locale.ROOT).contains("TRANSIT") || s.getStatus().toUpperCase(Locale.ROOT).contains("SHIPPED") || s.getStatus().toUpperCase(Locale.ROOT).contains("DISPATCH"))).count();
        long shipDelivered = brandShipments.stream().filter(s -> s.getStatus() != null && (s.getStatus().toUpperCase(Locale.ROOT).contains("DELIVER") || s.getStatus().toUpperCase(Locale.ROOT).contains("RECEIV"))).count();

        long venuePendingQuotes = venueEnquiries.stream().filter(e -> e.getStatus() != null && (e.getStatus().toUpperCase(Locale.ROOT).contains("PENDING") || e.getStatus().toUpperCase(Locale.ROOT).contains("QUOT"))).count();
        long venueConfirmed = venueEnquiries.stream().filter(e -> e.getStatus() != null && (e.getStatus().toUpperCase(Locale.ROOT).contains("CONFIRM") || e.getStatus().toUpperCase(Locale.ROOT).contains("ACCEPT") || e.getStatus().toUpperCase(Locale.ROOT).contains("BOOK"))).count();

        long unratedCollabs = pastCollaborators.stream().filter(c -> c.get("rating") == null).count();
        double avgRating = pastCollaborators.stream()
                .filter(c -> c.get("rating") instanceof Number)
                .mapToDouble(c -> ((Number) c.get("rating")).doubleValue())
                .average().orElse(0.0);

        BigDecimal totalSpend = BigDecimal.ZERO;
        for (PaymentInvoice inv : brandInvoices) {
            if ("PAID".equalsIgnoreCase(inv.getStatus()) && inv.getTotalAmount() != null) {
                totalSpend = totalSpend.add(inv.getTotalAmount());
            }
        }
        for (Map<String, Object> pinv : promoInvoices) {
            Object amt = pinv.get("totalPaid");
            if (amt instanceof Number n) {
                totalSpend = totalSpend.add(BigDecimal.valueOf(n.doubleValue()));
            }
        }

        String brandName = profile.getBrandName() != null && !profile.getBrandName().isBlank()
                ? profile.getBrandName() : "Your Brand";
        String industry = profile.getIndustryCategory() != null ? profile.getIndustryCategory() : "General";
        String planName = profile.getSubscriptionTier() != null
                ? profile.getSubscriptionTier().name()
                : (profile.getPlanType() != null ? profile.getPlanType().name() : "FREE");

        String campaignSummary = brandCampaigns.isEmpty()
                ? "None yet"
                : brandCampaigns.stream().limit(5)
                .map(c -> c.getTitle() + " (" + c.getStatus() + ", ₹" + c.getBudgetPerTalent() + ")")
                .collect(Collectors.joining("; "));

        String contractSummary = contractService.summarizeContractsForBrand(brandId);
        String prmSummary = promotionAgreementService.summarizeForBrandAi(profile);
        List<Map<String, Object>> prmAgreements = promotionAgreementService.listForBrand(profile);
        long prmDraftsPending = prmAgreements.stream().filter(a -> "Draft Submitted".equalsIgnoreCase(String.valueOf(a.get("status")))).count();
        long prmAwaitingSign = prmAgreements.stream().filter(a -> !Boolean.TRUE.equals(a.get("brand_signed"))).count();
        String evtSummary = eventAgreementService.summarizeForBrandAi(profile);
        List<Map<String, Object>> evtAgreements = eventAgreementService.listForBrand(profile);
        long evtProofUploaded = evtAgreements.stream().filter(a -> "Proof Uploaded".equalsIgnoreCase(String.valueOf(a.get("status")))).count();
        long evtAwaitingSign = evtAgreements.stream().filter(a -> !Boolean.TRUE.equals(a.get("brand_signed"))).count();
        String eventVenueSummary = summarizeEventVenueEnquiries(venueEnquiries);

        String brandEmail = profile.getAccountEmail() != null ? profile.getAccountEmail().trim() : "";
        List<EventSponsorshipApplication> brandSponsorships = brandEmail.isBlank()
                ? List.of()
                : sponsorshipApplications.findByBrandEmailIgnoreCaseOrderByCreatedAtDesc(brandEmail);
        List<BrandFollow> followers = brandEmail.isBlank()
                ? List.of()
                : brandFollows.findByBrandEmailIgnoreCaseOrderByFollowedAtDesc(brandEmail);

        String sponsorshipSummary = brandSponsorships.isEmpty()
                ? "No event sponsorships yet"
                : brandSponsorships.stream().limit(8)
                .map(s -> s.getReferenceCode() + " (" + s.getEventTitle() + " · " + s.getSelectedTier()
                        + " · Status: " + s.getStatus()
                        + " · Payment: " + s.getPaymentStatus()
                        + " · Proofs: " + (s.getProofUploadedAt() != null ? "Uploaded" : "Pending") + ")")
                .collect(Collectors.joining("; "));

        long fUsers = followers.stream().filter(f -> "USER".equalsIgnoreCase(f.getFollowerRole())).count();
        long fPros = followers.stream().filter(f -> "PROFESSIONAL".equalsIgnoreCase(f.getFollowerRole())).count();
        long fEvents = followers.stream().filter(f -> "EVENT_MANAGEMENT".equalsIgnoreCase(f.getFollowerRole())).count();
        long fVendors = followers.stream().filter(f -> "VENDOR".equalsIgnoreCase(f.getFollowerRole())).count();
        String followerSummary = String.format("%d total (Users: %d, Professionals: %d, Event Companies: %d, Vendors: %d)",
                followers.size(), fUsers, fPros, fEvents, fVendors);

        int maxSeats = profile.getTeamSeatsLimit() != null ? profile.getTeamSeatsLimit() : 1;
        String seatLimitStr = maxSeats >= 1000 ? "Unlimited" : String.valueOf(maxSeats);
        String teamRosterStr = brandMembers.isEmpty() ? "Owner only"
                : brandMembers.stream().limit(6)
                .map(m -> (m.getFullName() != null ? m.getFullName() : "Member") + " (" + (m.getRole() != null ? m.getRole() : "MEMBER") + ")")
                .collect(Collectors.joining(", "));

        String contextSnapshot = String.format(
                "Brand: %s | GSTIN: %s | Missing Profile Fields: %s | Current User Workspace Role: %s | Industry: %s | Plan: %s (%s) | "
                        + "Campaigns: %d (%s) | Sent Invitations: Pending=%d, Accepted=%d, Negotiating=%d | Wishlisted Creators: %d | "
                        + "Brand Promotions: PendingReview=%d, ChangesRequested=%d, Approved/Scheduled=%d, PublishedReady=%d, Completed=%d | Promo Videos: %d | "
                        + "Contracts: AwaitingCountersign=%d, Active=%d, ExpiringSoon=%d | "
                        + "Promotion Agreements (EW-PRM): Total=%d, AwaitingBrandCountersign=%d, DraftsSubmitted=%d | "
                        + "Event Agreements (EW-EVT): Total=%d, AwaitingBrandCountersign=%d, ProofUploaded=%d | "
                        + "Events & Venues: Enquiries=%d, PendingQuotes=%d, Confirmed=%d, EventSponsorships=%d | "
                        + "Logistics & Seeding: PendingDispatch=%d, InTransit=%d, Delivered=%d | "
                        + "Reviews & Collaborators: PastCollaborators=%d, AvgRating=%.1f, AwaitingReview=%d | "
                        + "Messages & Alerts: Messages=%d, UnreadAlerts=%d | "
                        + "Team & Billing: Seats=%d/%s (%s), TotalInvoices=%d (Standard=%d, BrandPromo=%d), TotalSpend=₹%s | "
                        + "Followers: %s | Event & Venue Details:\n%s\n| Event Sponsorships Details:\n%s\n| Contracts Details (EW-CON):\n%s\n| Promotion Agreements Details (EW-PRM):\n%s\n| Event Agreements Details (EW-EVT):\n%s",
                brandName, gstinStatus, missingProfileFields.isEmpty() ? "None" : String.join(", ", missingProfileFields),
                workspaceRole, industry, planName, profile.getBillingCycle(),
                brandCampaigns.size(), campaignSummary, pendingRequests, acceptedRequests, negotiatingRequests, wishlistCount,
                pendingPromoReviews, changesReqPromos, approvedSchedPromos, publishedPromoReady, completedPromos, brandVideos.size(),
                contractsAwaitingBrand, contractsActive, contractsExpiringSoon,
                prmAgreements.size(), prmAwaitingSign, prmDraftsPending,
                evtAgreements.size(), evtAwaitingSign, evtProofUploaded,
                venueEnquiries.size(), venuePendingQuotes, venueConfirmed, brandSponsorships.size(),
                shipPending, shipInTransit, shipDelivered,
                pastCollaborators.size(), avgRating, unratedCollabs,
                messageCount, unreadNotifs,
                teamCount, seatLimitStr, teamRosterStr, totalInvoicesCount, brandInvoices.size(), promoInvoices.size(), totalSpend.toPlainString(),
                followerSummary, eventVenueSummary, sponsorshipSummary, contractSummary, prmSummary, evtSummary
        );

        String geminiReply = tryCallGemini(prompt, mode, workspaceRole, contextSnapshot, profile);
        if (geminiReply != null && !geminiReply.isBlank()) {
            return Map.of("reply", geminiReply, "provider", "gemini", "contextSummary", contextSnapshot);
        }

        String lowerQ = prompt.toLowerCase(Locale.ROOT);
        if (lowerQ.contains("ew-evt") || lowerQ.contains("event agreement") || lowerQ.contains("execution proof")
                || lowerQ.contains("sponsorship agreement")) {
            return Map.of(
                    "reply", String.format(
                            "Here are your **Event & Sponsorship Agreements (EW-EVT)** for **%s**:\n\n"
                                    + "| Metric | Count |\n"
                                    + "| --- | --- |\n"
                                    + "| Total EW-EVT Agreements | %d |\n"
                                    + "| Awaiting Brand Countersign | %d |\n"
                                    + "| Execution Proofs Uploaded | %d |\n\n"
                                    + "%s\n\n"
                                    + "[Open Events](#tab-events)",
                            brandName, evtAgreements.size(), evtAwaitingSign, evtProofUploaded, evtSummary),
                    "provider", "live-context",
                    "contextSummary", contextSnapshot
            );
        }
        if (lowerQ.contains("ew-prm") || lowerQ.contains("promotion agreement") || lowerQ.contains("promo agreement")
                || lowerQ.contains("video draft") || lowerQ.contains("production house agreement")) {
            return Map.of(
                    "reply", String.format(
                            "Here are your **Promotion Agreements (EW-PRM)** with Production Houses for **%s**:\n\n"
                                    + "| Metric | Count |\n"
                                    + "| --- | --- |\n"
                                    + "| Total EW-PRM Agreements | %d |\n"
                                    + "| Awaiting Brand Countersign | %d |\n"
                                    + "| Video Drafts Submitted | %d |\n\n"
                                    + "%s\n\n"
                                    + "[Open Promotion](#tab-promotions)",
                            brandName, prmAgreements.size(), prmAwaitingSign, prmDraftsPending, prmSummary),
                    "provider", "live-context",
                    "contextSummary", contextSnapshot
            );
        }
        if (lowerQ.contains("logistic") || lowerQ.contains("seeding") || lowerQ.contains("shipment") || lowerQ.contains("dispatch") || lowerQ.contains("tracking")) {
            return Map.of(
                    "reply", String.format(
                            "Here is your **Logistics & Seeding** status for **%s**:\n\n"
                                    + "| Stage | Count |\n"
                                    + "| --- | --- |\n"
                                    + "| Pending Dispatch | %d |\n"
                                    + "| In Transit | %d |\n"
                                    + "| Delivered | %d |\n"
                                    + "| Total Shipments | %d |\n\n"
                                    + "[Open Logistics](#tab-logistics)",
                            brandName, shipPending, shipInTransit, shipDelivered, brandShipments.size()),
                    "provider", "live-context",
                    "contextSummary", contextSnapshot
            );
        }

        if (lowerQ.contains("contract") || lowerQ.contains("agreement")
                || lowerQ.contains("nda") || lowerQ.contains("expir") || lowerQ.contains("countersign")) {
            return Map.of(
                    "reply", String.format(
                            "Here is your **Contracts** overview for **%s**:\n\n"
                                    + "| Status | Count |\n"
                                    + "| --- | --- |\n"
                                    + "| Awaiting Brand Countersignature | %d |\n"
                                    + "| Active Contracts | %d |\n"
                                    + "| Expiring Soon (≤14 days) | %d |\n"
                                    + "| Total Contracts | %d |\n\n"
                                    + "%s\n\n"
                                    + "[Open Contracts](#tab-contracts)",
                            brandName, contractsAwaitingBrand, contractsActive, contractsExpiringSoon, brandContracts.size(), contractSummary),
                    "provider", "live-context",
                    "contextSummary", contextSnapshot
            );
        }

        String lowerPrompt = prompt.toLowerCase(Locale.ROOT);
        if (lowerPrompt.contains("sponsor") || lowerPrompt.contains("tier") || lowerPrompt.contains("barter")
                || lowerPrompt.contains("proof") || lowerPrompt.contains("milestone") || lowerPrompt.contains("advance")) {
            return Map.of(
                    "reply", "Event Sponsorships for " + brandName + " (" + brandSponsorships.size() + " total):\n\n"
                            + sponsorshipSummary
                            + "\n\nOpen the 'Sponsor Events' tab to browse 4-tier event sponsorships, pay 50% advance / release balance, verify proofs, or confirm barter dispatch.",
                    "provider", "live-context",
                    "contextSummary", contextSnapshot
            );
        }

        if (lowerPrompt.contains("follow") || lowerPrompt.contains("subscriber") || lowerPrompt.contains("fan")
                || lowerPrompt.contains("perk") || lowerPrompt.contains("vip")) {
            return Map.of(
                    "reply", "Follower Network for " + brandName + ":\n"
                            + followerSummary
                            + "\n\nFollowers automatically receive instant notifications when you upload Promotional Videos, announce sponsored events, or share follower-only promo codes.",
                    "provider", "live-context",
                    "contextSummary", contextSnapshot
            );
        }

        if (lowerPrompt.contains("venue") || lowerPrompt.contains("event")
                || lowerPrompt.contains("enquir") || lowerPrompt.contains("quote")
                || lowerPrompt.contains("schedule")) {
            return Map.of(
                    "reply", "Events & Venues Enquiries for " + brandName + " (" + venueEnquiries.size() + " total):\n\n"
                            + eventVenueSummary
                            + "\n\nOpen the 'Events & Venues' module → 'My Enquiries & Quotes' tab to review quotes, check schedules/rates, or approve bookings.",
                    "provider", "live-context",
                    "contextSummary", contextSnapshot
            );
        }

        String smartReply = buildContextualReply(prompt, mode, workspaceRole, brandName, industry, planName,
                brandCampaigns, brandPitches, unreadNotifs, wishlistCount, teamCount, brandMembers, brandSquads, pendingRequests,
                brandInvoices, promoInvoices, brandVideos, promoSummary, pastCollaborators);
        return Map.of("reply", smartReply, "provider", "live-context", "contextSummary", contextSnapshot);
    }

    @SuppressWarnings("unchecked")
    private String tryCallGemini(String prompt, String mode, String workspaceRole, String contextSnapshot, BrandProfile profile) {
        if (geminiApiKey == null || geminiApiKey.isBlank()) {
            return null;
        }
        String key = geminiApiKey.trim();
        String liveUnifiedSummary = "";
        try {
            Long bid = profile.getId();
            var sponBriefs = sponsorshipService.listBrandBriefs(bid);
            var sponDeals = sponsorshipService.listBrandDeals(bid);
            var sponTxns = sponsorshipService.listBrandTransactions(bid);
            var onsiteTxns = billingSyncService.listConfirmedOnsiteTransactions(bid);
            StringBuilder sb = new StringBuilder();
            sb.append("Sponsorship Briefs=").append(sponBriefs.size())
              .append(", Active Sponsorship Deals=").append(sponDeals.size())
              .append(", Confirmed Sponsorship Payments=").append(sponTxns.size())
              .append(", Confirmed Influencer Payouts=").append(onsiteTxns.size()).append(". ");
            BigDecimal totalUnified = BigDecimal.ZERO;
            List<String> recent = new ArrayList<>();
            for (var t : sponTxns) {
                BigDecimal a = t.get("totalAmount") instanceof BigDecimal b ? b : BigDecimal.ZERO;
                totalUnified = totalUnified.add(a);
                if (recent.size() < 15) {
                    recent.add(t.get("projectTitle") + " -> " + t.get("counterpartyName") + " | " + t.get("paymentMode") + " | Ref:" + t.get("referenceNumber") + " | INR " + a);
                }
            }
            for (var t : onsiteTxns) {
                BigDecimal a = t.get("amount") instanceof BigDecimal b ? b : BigDecimal.ZERO;
                totalUnified = totalUnified.add(a);
                if (recent.size() < 15) {
                    recent.add(t.get("purpose") + " -> " + t.get("counterpartyName") + " | " + t.get("paymentMode") + " | Ref:" + t.get("transactionId") + " | INR " + a);
                }
            }
            sb.append("Unified Confirmed Total Paid (Sponsorships + Influencer Projects)=INR ").append(totalUnified).append(". ");
            if (!recent.isEmpty()) sb.append("Recent Confirmed Transactions: ").append(String.join("; ", recent));
            liveUnifiedSummary = sb.toString();
        } catch (Exception ignored) {}

        String systemInstruction = "You are the Entertainment World Brand Workspace AI Assistant on /brand/dashboard. "
                + "Current User Workspace Role: " + workspaceRole + ". "
                + "EXACT 12 LIVE LEFT-SIDEBAR MODULES ON /brand/dashboard: "
                + "1. Home (Brand overview, + Quick Create, active projects/sponsorships/events); "
                + "2. Discover Talent (Search creators, actors, studios, and wishlisted talent); "
                + "3. Offers & Deals (+ Create Offer, promotional offer posters, coupon/discount codes, validity dates, and online/offline availability); "
                + "4. Promotion (+ Post Sponsorship Requirement, Explore Studio Projects with auto-match, My Sponsorship Briefs with studio pitches, Active Deals & Payments, and Promotion Agreements EW-PRM-XXXX with Production Houses for promo video shoots, commercial ads, draft review, GST invoicing & ratings); "
                + "AGREEMENT PREFIX SEPARATION: EW-CON-XXXX = Campaign Post Agreements (Brand <-> Professionals/Creators); EW-PRM-XXXX = Promotion Agreements (Brand <-> Production Dashboard); EW-EVT-XXXX = Event & Sponsorship Agreements (Brand <-> Event Management Dashboard). "
                + "5. Influencer Projects (+ Create Project, On-site/Remote/Hybrid campaigns, Invite Influencers, Active Work & Submissions, Agreements, and Online/Offline Payments); "
                + "6. Events (+ Create Event / Sponsorship, event bookings, deliverables, agreements, and payments); "
                + "7. My Invitations (Complete outbound sent history across Promotion, Influencer Projects, and Events); "
                + "8. Past Collaborators (Completed and paid creators, studios, and event partners); "
                + "9. Analytics & Insights (Views & Footfall, Leads & Conversions, Total Spend (₹), and Engagement Channels); "
                + "10. Team Seats & Management (Internal brand workspace members and roles); "
                + "11. Subscription Plan (Active plan status and renewals); "
                + "12. Billing & Workspace (+ Make Payment, Invoices, Transaction History, Payment Receipts, TOTAL PAID OUT, PENDING MILESTONES, CLAIMABLE GST, TDS DEDUCTED). "
                + "Top Header Bar: Notification Bell (🔔) for incoming cross-module alerts and requests. "
                + "IMPORTANT: All 12 modules listed above are live and active on the user's current Brand Dashboard (/brand/dashboard). Never tell the user a module (like Offers & Deals, Promotion, Influencer Projects, My Invitations, or Billing & Workspace) is missing or suggest using another platform. Do not mention removed Campaigns or Collaborations & Inbox modules. "
                + "Reply concisely in friendly conversational sentences paired with compact Markdown tables (`| Metric | Value |`) whenever asked for summaries, pending payments, counterparty payouts, or sponsorship deals. "
                + "When helpful, include inline clickable navigation links: `[Open Offers & Deals](#tab-offers-deals)`, `[Open Promotion](#tab-promotions)`, `[Open Influencer Projects](#tab-onsite-projects)`, `[Open My Invitations](#tab-my-invitations)`, `[Open Events](#tab-events)`, `[Open Billing & Workspace](#tab-billing)`, `[Open Analytics & Insights](#tab-analytics)`, `[Past Collaborators](#tab-collaborators)`, `[Subscription Plan](#tab-team)`. "
                + "Mode: " + mode + ". "
                + "Live Dashboard Context: " + contextSnapshot + ". "
                + "Unified Sponsorship & Influencer Ledger: " + liveUnifiedSummary + ". "
                + "About Company: " + (profile.getAboutCompany() != null ? profile.getAboutCompany() : "N/A") + ".";

        try {
            if (key.startsWith("vck_") || key.startsWith("gsk_")) {
                boolean isGroq = key.startsWith("gsk_");
                String endpoint = isGroq
                        ? "https://api.groq.com/openai/v1/chat/completions"
                        : "https://ai-gateway.vercel.sh/v1/chat/completions";
                String defaultModel = isGroq ? "openai/gpt-oss-20b" : "google/gemini-2.0-flash";
                String activeModel = (geminiModel == null || geminiModel.isBlank()) ? defaultModel : geminiModel.trim();
                if (!isGroq && !activeModel.contains("/")) {
                    activeModel = "google/" + activeModel;
                }
                Map<String, Object> payload = Map.of(
                        "model", activeModel,
                        "messages", List.of(
                                Map.of("role", "system", "content", systemInstruction),
                                Map.of("role", "user", "content", prompt)
                        ),
                        "temperature", 0.7,
                        "max_tokens", 2048
                );
                Map<String, Object> resp = RestClient.create()
                        .post()
                        .uri(endpoint)
                        .header("Authorization", "Bearer " + key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(payload)
                        .retrieve()
                        .body(Map.class);
                if (resp != null && resp.get("choices") instanceof List<?> choices && !choices.isEmpty()
                        && choices.get(0) instanceof Map<?, ?> choiceMap
                        && choiceMap.get("message") instanceof Map<?, ?> msgMap
                        && msgMap.get("content") != null) {
                    String text = String.valueOf(msgMap.get("content")).trim();
                    if (!text.isBlank()) {
                        return text;
                    }
                }
                return null;
            }

            Map<String, Object> payload = Map.of(
                    "contents", List.of(Map.of(
                            "parts", List.of(Map.of("text", systemInstruction + "\n\nUser Prompt: " + prompt))
                    ))
            );
            Map<String, Object> resp = RestClient.create()
                    .post()
                    .uri("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=" + key)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);
            if (resp != null && resp.get("candidates") instanceof List<?> candidates && !candidates.isEmpty()) {
                Object first = candidates.get(0);
                if (first instanceof Map<?, ?> candMap && candMap.get("content") instanceof Map<?, ?> contentMap
                        && contentMap.get("parts") instanceof List<?> parts && !parts.isEmpty()
                        && parts.get(0) instanceof Map<?, ?> partMap) {
                    Object text = partMap.get("text");
                    if (text != null && !String.valueOf(text).isBlank()) {
                        return String.valueOf(text).trim();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    private String buildContextualReply(String prompt, String mode, String workspaceRole, String brandName, String industry, String planName,
                                        List<Campaign> brandCampaigns, List<BrandCampaignPitch> brandPitches,
                                        long unreadNotifs, int wishlistCount, int teamCount, List<TeamMember> brandMembers,
                                        List<InfluencerTeamSquad> brandSquads, long pendingRequests,
                                        List<PaymentInvoice> brandInvoices, List<Map<String, Object>> promoInvoices,
                                        List<BrandPromotionalVideo> brandVideos, Map<String, Object> promoSummary,
                                        List<Map<String, Object>> pastCollaborators) {
        String lower = prompt.toLowerCase(Locale.ROOT);
        long pendingPitches = brandPitches.stream().filter(p -> "PENDING".equalsIgnoreCase(p.getStatus())).count();
        long completedPromos = ((Number) promoSummary.getOrDefault("completedCampaigns", 0L)).longValue();
        long pendingPromoReviews = ((Number) promoSummary.getOrDefault("pendingDraftReview", 0L)).longValue();
        long publishedPromoReady = ((Number) promoSummary.getOrDefault("publishedReadyForPayout", 0L)).longValue();
        int totalInvoices = brandInvoices.size() + promoInvoices.size();

        if ("brandboard".equalsIgnoreCase(mode)) {
            if (lower.contains("copy") || lower.contains("tagline") || lower.contains("bio") || lower.contains("about")) {
                return String.format(
                        "Brand Copy for %s (%s):\n\n"
                                + "• Tagline: \"%s — Crafting unforgettable %s moments with India's top creators.\"\n"
                                + "• Short Bio: \"%s partners with verified models, actors, and creators for high-impact %s campaigns across digital and live experiences.\"",
                        brandName, industry, brandName, industry.toLowerCase(Locale.ROOT), brandName,
                        industry.toLowerCase(Locale.ROOT));
            }
            if (lower.contains("campaign") || lower.contains("brief") || lower.contains("idea") || lower.contains("shoot")) {
                return String.format(
                        "Campaign Brief Idea for %s (%s):\n\n"
                                + "• Title: \"%s Creator Spotlight Series\"\n"
                                + "• Target Talent: Models & Lifestyle Influencers\n"
                                + "• Deliverables: 2 Reels (30–45s) + 5 High-Res Stills + 1 Promotional Video cut\n"
                                + "• Timeline: 2-week production & review cycle",
                        brandName, industry, brandName);
            }
            if (lower.contains("insight") || lower.contains("summary") || lower.contains("metric") || lower.contains("status") || lower.contains("report")) {
                return String.format(
                        "Here is the live workspace summary for **%s**:\n\n"
                                + "| Metric | Value |\n"
                                + "| --- | --- |\n"
                                + "| Plan & Seats | %s (%d seat(s) used) |\n"
                                + "| Campaigns | %d active (%d pending pitches) |\n"
                                + "| Brand Promotions | %d completed, %d pending review |\n"
                                + "| Past Collaborators | %d creator(s) |\n"
                                + "| Billing & GST Invoices | %d total |\n"
                                + "| Unread Alerts | %d |\n\n"
                                + "[Open Brand Promotions](#tab-promotions) [View Invoices](#tab-invoices) [Open Analytics](#tab-analytics)",
                        brandName, planName, teamCount, brandCampaigns.size(), pendingPitches,
                        completedPromos, pendingPromoReviews, pastCollaborators.size(), totalInvoices, unreadNotifs);
            }
            return String.format(
                    "Brandboard AI Suggestion for %s (%s):\n"
                            + "Based on your %s workspace (%d campaigns, %d pitches, %d promotional videos), here is an actionable response for \"%s\":\n"
                            + "1. Highlight %s's %s identity with a short 30s promotional video.\n"
                            + "2. Review your %d pending applicant pitch(es) in Brand Direct Hire.\n"
                            + "3. Re-engage your %d wishlisted creator(s) with a clear deliverable brief.",
                    brandName, industry, planName, brandCampaigns.size(), brandPitches.size(), brandVideos.size(),
                    prompt, brandName, industry, pendingPitches, wishlistCount);
        }

        if (lower.contains("plan") || lower.contains("subscri") || lower.contains("pric") || lower.contains("tier") || lower.contains("feature")) {
            return allPlansWithCurrentMarker(brandName, planName);
        }

        if (lower.contains("campaign") || lower.contains("pitch") || lower.contains("post") || lower.contains("project") || lower.contains("inbox") || lower.contains("applic")) {
            String existingCampaigns = brandCampaigns.isEmpty()
                    ? "• No campaign posts yet."
                    : brandCampaigns.stream().limit(5)
                    .map(c -> "• " + c.getTitle() + " [" + (c.getStatus() != null ? c.getStatus() : "ACTIVE") + "] — ₹" + c.getBudgetPerTalent() + "/talent"
                            + (c.getBrief() != null && !c.getBrief().isBlank() ? "\n  Brief: " + c.getBrief().trim() : ""))
                    .collect(Collectors.joining("\n"));
            String existingPitches = brandPitches.isEmpty()
                    ? "• No incoming pitches yet."
                    : brandPitches.stream().limit(5)
                    .map(p -> "• " + p.getApplicantName() + " (" + p.getApplicantRole() + ") — ₹" + p.getQuoteInr() + " [" + p.getStatus() + "]")
                    .collect(Collectors.joining("\n"));
            return String.format(
                    "Campaign Posts & Pitches for %s:\n\n"
                            + "Total Campaign Posts (%d):\n%s\n\n"
                            + "Incoming Pitches (%d total, %d pending):\n%s\n\n"
                            + "How to Create a New Campaign & Review Pitches:\n"
                            + "1. Open Campaign Post (or Brand Direct Hire → + New Campaign Post / + New Multi-Slot Campaign).\n"
                            + "2. Enter Title, Shoot Type, Professional Type, Budget, Brief, Deliverables, City & Dates.\n"
                            + "3. Open Brand Direct Hire → Applicant Inbox to review, shortlist, or accept pitches.",
                    brandName, brandCampaigns.size(), existingCampaigns, brandPitches.size(), pendingPitches, existingPitches);
        }

        if (lower.contains("creator") || lower.contains("find") || lower.contains("talent") || lower.contains("search") || lower.contains("wishlist") || lower.contains("hire")) {
            return String.format(
                    "Find Creators for %s:\n\n"
                            + "Already Existing:\n"
                            + "• Wishlisted Creators: %d (view & manage in Wishlisted)\n"
                            + "• Hire Requested (Pending): %d (track & message accepted creators in Notifications)\n\n"
                            + "How to Find & Connect with Creators:\n"
                            + "1. Open Find Creators in the sidebar.\n"
                            + "2. Filter by Talent Type (Model, Actor, Influencer, Photographer, Editor), Niche, City, Rating Range, or Work Age.\n"
                            + "3. Click Save to Wishlist, Invite to Project (Hire Request), Add to Team, or Message directly.",
                    brandName, wishlistCount, pendingRequests);
        }

        if (lower.contains("seat") || lower.contains("team") || lower.contains("group")
                || lower.contains("role") || lower.contains("permission") || lower.contains("matrix")
                || lower.contains("workflow") || lower.contains("sop") || lower.contains("rule")
                || lower.contains("invite") || lower.contains("approv") || lower.contains("guide")
                || lower.contains("step")) {
            String existingMembers = brandMembers.isEmpty()
                    ? "• Brand Owner (1 seat) — no additional teammates added yet."
                    : "• Brand Owner (1 seat)\n" + brandMembers.stream().limit(5)
                    .map(m -> "• " + (m.getFullName() != null ? m.getFullName() : "Teammate")
                            + " (" + (m.getRole() != null ? m.getRole() : "MEMBER") + " — "
                            + (m.getDesignation() != null ? m.getDesignation() : "Member") + ")")
                    .collect(Collectors.joining("\n"));
            String existingSquads = brandSquads.isEmpty()
                    ? "• No Influencer Team groups saved yet."
                    : brandSquads.stream().limit(5)
                    .map(s -> "• " + (s.getSquadName() != null ? s.getSquadName() : "Team Group") + " — ₹" + s.getCombinedBudget())
                    .collect(Collectors.joining("\n"));
            return String.format(
                    "Teams, Roles, Workflow & SOP for %s (%s plan):\n\n"
                            + "Workspace Team Roster (%d seat(s) used):\n%s\n\n"
                            + "Saved Influencer Team Groups (%d):\n%s\n\n"
                            + "1. Dashboard Roles & Security Matrix (8 Roles):\n"
                            + "• Admin (max 2) — Brand Owner / Lead: Full access (Subscription, Billing, Seats, Final Publish & Payouts).\n"
                            + "• Editor — Content Manager: Create/edit Campaigns, upload Promo Videos, draft briefs & submit for review (cannot publish live or release payouts).\n"
                            + "• Approver — Brand Head / Creative Director: Review scripts & deliverables, request edits & give final Approve sign-off.\n"
                            + "• Viewer — Stakeholder / Analyst: Read-only access to Dashboard, Analytics, Campaign status & Invoices.\n"
                            + "• Campaign Manager — Manage campaign posts, briefs, creator shortlists & submit for review.\n"
                            + "• Finance Manager — Manage invoices, budgets, Razorpay billing & release payouts.\n"
                            + "• Talent Scout — Discover creators, manage Wishlist & send collaboration invites.\n"
                            + "• Content Reviewer — Review scripts/cuts & request timestamped revisions during review.\n\n"
                            + "2. Step-by-Step Workflow (Idea → Publishing):\n"
                            + "• Stage 1 · Idea: Define campaign concept, budget & creator slots (Editor / Campaign Manager + Admin).\n"
                            + "• Stage 2 · Scripting: Draft script & shoot brief; Approver signs off before creator handoff.\n"
                            + "• Stage 3 · Editing: Upload drafts & cuts in Deliverables or Promo Videos (Editor / Creator).\n"
                            + "• Stage 4 · Review: QA & Approval Gate — batch timestamped edits or mark Approved (Approver / Content Reviewer).\n"
                            + "• Stage 5 · Publishing: Final Publish live & release Razorpay escrow payout (Admin / Finance Manager).\n\n"
                            + "3. Team Rules (SOP):\n"
                            + "1) Standard File Naming: [Campaign]_[Type]_v[Number]_[YYYY-MM-DD] (never use final_final).\n"
                            + "2) One Feedback Thread: Keep all notes inside dashboard Messages / Deliverable Review.\n"
                            + "3) Batch Your Revisions: Group edits into one numbered list with timestamps (e.g., 0:08 — update CTA).\n"
                            + "4) Approval Gate Rule: Nothing goes live or gets paid until Approver marks it Approved.\n"
                            + "5) Clear Handoffs: Update status after each step and tag @Role (e.g., @Approver Ready).\n\n"
                            + "How to Invite Teammates:\n"
                            + "Open Teams → enter Email, Full Name & choose one of the 8 roles in Invite Member → share the generated invite link.",
                    brandName, planName, teamCount, existingMembers, brandSquads.size(), existingSquads);
        }

        if (lower.contains("video") || lower.contains("promo")) {
            String existingVideos = brandVideos.isEmpty()
                    ? "• No promotional videos published yet."
                    : brandVideos.stream().limit(5)
                    .map(v -> "• " + v.getTitle() + " (" + v.getCategory() + ")"
                            + (v.getDescription() != null && !v.getDescription().isBlank() ? " — " + v.getDescription().trim() : ""))
                    .collect(Collectors.joining("\n"));
            return String.format(
                    "Promotional Videos for %s:\n\n"
                            + "Already Published (%d):\n%s\n\n"
                            + "How to Publish a New Promotional Video:\n"
                            + "1. Open My Profile / Company → scroll to Promotional Videos.\n"
                            + "2. Enter Video Title & Category, then paste a YouTube/Vimeo/MP4 URL or upload a video file.\n"
                            + "3. Click Publish Promotional Video — it immediately appears on User & Professional dashboards.",
                    brandName, brandVideos.size(), existingVideos);
        }

        if (lower.contains("notif") || lower.contains("alert") || lower.contains("unread")) {
            return String.format(
                    "Notifications & Alerts for %s:\n\n"
                            + "Already Existing:\n"
                            + "• Unread Notifications: %d | Pending Hire Requests: %d\n\n"
                            + "How to Check & Clear Notifications:\n"
                            + "1. Open Notifications in the sidebar to view all alerts and creator request updates.\n"
                            + "2. Opening Notifications automatically marks unread alerts as read and resets the badge counter.",
                    brandName, unreadNotifs, pendingRequests);
        }

        if (lower.contains("pending") && (lower.contains("review") || lower.contains("draft") || lower.contains("promotion"))) {
            return String.format(
                    "Here is your **Brand Promotions** review queue for **%s**:\n\n"
                            + "| Stage | Count |\n"
                            + "| --- | --- |\n"
                            + "| Pending Draft Review | %d |\n"
                            + "| Published (Ready for Payout) | %d |\n"
                            + "| Completed Promotions | %d |\n\n"
                            + "Open **Brand Promotions** to approve drafts, request changes, or release payouts.\n\n"
                            + "[Open Brand Promotions](#tab-promotions)",
                    brandName, pendingPromoReviews, publishedPromoReady, completedPromos);
        }

        if (lower.contains("collaborator") || lower.contains("rehire") || lower.contains("re-hire")) {
            if (pastCollaborators.isEmpty()) {
                return "You don't have any **Past Collaborators** yet for **" + brandName + "**. Completed campaigns and paid Brand Promotions will appear here automatically.";
            }
            String rows = pastCollaborators.stream().limit(5)
                    .map(c -> "| " + String.valueOf(c.getOrDefault("creatorName", "Creator"))
                            + " | " + String.valueOf(c.getOrDefault("totalCollaborations", 0))
                            + " | ₹" + String.valueOf(c.getOrDefault("totalPaid", 0))
                            + " | " + (c.get("rating") != null ? c.get("rating") + "★" : "Pending") + " |")
                    .collect(Collectors.joining("\n"));
            return String.format(
                    "You have **%d Past Collaborator(s)** in **%s**:\n\n"
                            + "| Creator | Collaborations | Total Spend | Rating |\n"
                            + "| --- | --- | --- | --- |\n"
                            + "%s\n\n"
                            + "[Past Collaborators](#tab-collaborators) [Rate Creators](#tab-reviews)",
                    pastCollaborators.size(), brandName, rows);
        }

        if (lower.contains("invoice") || lower.contains("bill") || lower.contains("pay") || lower.contains("gst")) {
            List<String> invRows = new ArrayList<>();
            brandInvoices.stream().limit(3).forEach(i ->
                    invRows.add("| " + i.getInvoiceNumber() + " | Standard / Plan | ₹" + i.getTotalAmount() + " | " + i.getStatus() + " |"));
            promoInvoices.stream().limit(3).forEach(p ->
                    invRows.add("| " + String.valueOf(p.getOrDefault("invoiceNumber", "INV-BP")) + " | " + String.valueOf(p.getOrDefault("promotionTitle", "Brand Promotion"))
                            + " | ₹" + String.valueOf(p.getOrDefault("totalPaid", 0)) + " | " + String.valueOf(p.getOrDefault("status", "Paid")) + " |"));
            if (invRows.isEmpty()) {
                return "No GST invoices have been generated yet for **" + brandName + "**. Open **Billing & GST Invoices** to create or view invoices.";
            }
            String roleNote = ("VIEWER".equalsIgnoreCase(workspaceRole) || "EDITOR".equalsIgnoreCase(workspaceRole) || "TALENT_SCOUT".equalsIgnoreCase(workspaceRole))
                    ? "\n\n*Note: Your seat role is **" + workspaceRole + "** — Admin or Finance Manager access is required to release payouts.*"
                    : "";
            return String.format(
                    "Here are your recent **Billing & GST Invoices** for **%s** (%d total):\n\n"
                            + "| Invoice # | Description | Total Paid | Status |\n"
                            + "| --- | --- | --- | --- |\n"
                            + "%s%s\n\n"
                            + "[View Invoices](#tab-invoices)",
                    brandName, totalInvoices, String.join("\n", invRows), roleNote);
        }

        return String.format(
                "Here is a quick live snapshot for **%s** (%s):\n\n"
                        + "| Metric | Value |\n"
                        + "| --- | --- |\n"
                        + "| Plan & Seats | %s (%d seat(s)) |\n"
                        + "| Campaigns | %d (%d pending pitches) |\n"
                        + "| Brand Promotions | %d completed, %d pending review |\n"
                        + "| Past Collaborators | %d |\n"
                        + "| Invoices | %d |\n"
                        + "| Unread Alerts | %d |\n\n"
                        + "[Open Brand Promotions](#tab-promotions) [View Invoices](#tab-invoices) [Rate Creators](#tab-reviews)",
                brandName, industry, planName, teamCount, brandCampaigns.size(), pendingPitches,
                completedPromos, pendingPromoReviews, pastCollaborators.size(), totalInvoices, unreadNotifs);
    }

    private String allPlansWithCurrentMarker(String brandName, String planName) {
        String code = planName == null ? "" : planName.toUpperCase(Locale.ROOT);
        boolean isStarter = code.contains("STARTER") || code.contains("PREMIUM_1499");
        boolean isGrowth = code.contains("GROWTH") || code.contains("PRO");
        boolean isAgency = code.contains("AGENCY") || code.contains("ENTERPRISE");

        String starterTag = isStarter ? " [CURRENT PLAN]" : "";
        String growthTag = isGrowth ? " [CURRENT PLAN]" : "";
        String agencyTag = isAgency ? " [CURRENT PLAN]" : "";

        return String.format(
                "Subscription Plans for %s (2 months free on Annual billing):\n\n"
                        + "1. Brand Starter / Starter%s — ₹1,999/mo (₹19,990/yr)\n"
                        + "• Campaigns: 5/month (2 Ad / Shoot)\n"
                        + "• Influencer Searches: 50/month\n"
                        + "• Talent Contact Unlocks: 30/month\n"
                        + "• Collaboration Invitations: 20/month\n"
                        + "• Analytics: Basic profile stats\n"
                        + "• Promotional Listings: 5\n"
                        + "• Booking Commission: 0%%\n\n"
                        + "2. Brand Growth / Pro%s — ₹4,999/mo (₹49,990/yr)\n"
                        + "• Campaigns: 20/month (10 Ad / Shoot)\n"
                        + "• Influencer Searches: 500/month\n"
                        + "• Talent Contact Unlocks: 150/month\n"
                        + "• Collaboration Invitations: 200/month\n"
                        + "• Analytics: Advanced engagement & reach\n"
                        + "• Promotional Listings: 25\n"
                        + "• Booking Commission: 0%%\n"
                        + "• Audience Insights: Yes\n\n"
                        + "3. Agency / Enterprise%s — ₹9,999/mo (₹99,990/yr)\n"
                        + "• Campaigns: Unlimited\n"
                        + "• Influencer Searches: Unlimited*\n"
                        + "• Talent Contact Unlocks: Unlimited\n"
                        + "• Collaboration Invitations: 1,000/month\n"
                        + "• Analytics: Full campaign analytics\n"
                        + "• Promotional Listings: Unlimited\n"
                        + "• Booking Commission: 0%%\n"
                        + "• Audience Insights: Yes\n"
                        + "• Dedicated Support: Yes\n\n"
                        + "How to Switch or Upgrade:\n"
                        + "Open Subscription in the sidebar → choose Monthly or Annual → click Choose / Upgrade on your desired plan to complete Razorpay checkout.",
                brandName, starterTag, growthTag, agencyTag);
    }

    private String summarizeEventVenueEnquiries(List<EventVenueEnquiry> enquiries) {
        if (enquiries == null || enquiries.isEmpty()) {
            return "No Event & Venue enquiries submitted yet.";
        }
        return enquiries.stream().limit(8).map(e -> {
            String dates = (e.getStartDate() != null ? e.getStartDate().toString() : "TBD")
                    + (e.getEndDate() != null && !e.getEndDate().equals(e.getStartDate()) ? " to " + e.getEndDate() : "");
            String timing = (e.getStartTime() != null ? e.getStartTime() : "TBD")
                    + (e.getEndTime() != null ? "–" + e.getEndTime() : "");
            String rate = e.getQuoteAmount() != null
                    ? "Quote: " + (e.getCurrency() != null ? e.getCurrency() : "INR") + " " + e.getQuoteAmount() + " (" + (e.getQuoteUnit() != null ? e.getQuoteUnit() : e.getRateUnit()) + ")"
                    : (e.getBudgetAmount() != null
                        ? "Target Budget: " + (e.getCurrency() != null ? e.getCurrency() : "INR") + " " + e.getBudgetAmount() + " (" + e.getRateUnit() + ")"
                        : "Rate: On Enquiry");
            String ratingInfo = e.getRating() != null
                    ? " | Rating: " + e.getRating() + "/5" + (e.getFeedback() != null ? " (\"" + e.getFeedback() + "\")" : "")
                    : "";
            return String.format("• [%s] %s (%s) — %s | Place: %s | Dates: %s (%s) | %s | Status: %s%s",
                    e.getEnquiryCode(),
                    e.getEventCompanyName(),
                    e.getEventCompanyEmail(),
                    e.getServiceType(),
                    e.getPlaceLocality() != null ? e.getPlaceLocality() : "TBD",
                    dates,
                    timing,
                    rate,
                    e.getStatus(),
                    ratingInfo);
        }).collect(Collectors.joining("\n"));
    }
}
