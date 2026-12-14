package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.enums.HireRequestStatus;
import com.talentplatform.brand.model.*;
import com.talentplatform.brand.repository.*;
import com.talentplatform.brand.service.BrandProfessionalContractService;
import com.talentplatform.brand.service.SubscriptionGuardService;
import com.talentplatform.brand.service.WorkspaceAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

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
                             BrandFollowRepository brandFollows) {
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
    }

    @PostMapping("/{brandId}/ai-assistant")
    public Map<String, Object> askAssistant(@PathVariable("brandId") Long brandId,
                                            @RequestBody Map<String, String> body,
                                            HttpServletRequest httpRequest) {
        BrandProfile profile = accessService.requireAccess(httpRequest, brandId).brand();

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
        List<PaymentInvoice> brandInvoices = invoices.findByBrandIdOrderByCreatedAtDesc(brandId);
        List<BrandPromotionalVideo> brandVideos = videos.findByBrandIdOrderByCreatedAtDescIdDesc(brandId);
        List<InfluencerTeamSquad> brandSquads = squads.findByBrandId(brandId);
        List<EventVenueEnquiry> venueEnquiries = eventVenueEnquiries.findByBrandIdOrderByCreatedAtDesc(brandId);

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

        String contextSnapshot = String.format(
                "Brand: %s | Industry: %s | Plan: %s (%s) | Campaigns: %d (%s) | Pending Pitches: %d | Total Pitches: %d | Wishlist: %d | Unread Notifications: %d | Pending Hire Requests: %d | Team Seats Used: %d | Invoices: %d | Promotional Videos: %d | Followers: %s | Event Sponsorships (%d): %s | Event & Venue Enquiries (%d):\n%s\n| Contracts with Professionals:\n%s",
                brandName, industry, planName, profile.getBillingCycle(),
                brandCampaigns.size(), campaignSummary,
                brandPitches.stream().filter(p -> "PENDING".equalsIgnoreCase(p.getStatus())).count(),
                brandPitches.size(), wishlistCount, unreadNotifs, pendingRequests, teamCount, brandInvoices.size(), brandVideos.size(),
                followerSummary, brandSponsorships.size(), sponsorshipSummary,
                venueEnquiries.size(), eventVenueSummary, contractSummary
        );

        String geminiReply = tryCallGemini(prompt, mode, contextSnapshot, profile);
        if (geminiReply != null && !geminiReply.isBlank()) {
            return Map.of("reply", geminiReply, "provider", "gemini", "contextSummary", contextSnapshot);
        }

        if (prompt.toLowerCase().contains("contract") || prompt.toLowerCase().contains("agreement")
                || prompt.toLowerCase().contains("nda") || prompt.toLowerCase().contains("expir")) {
            return Map.of(
                    "reply", "Contracts with Professionals for " + brandName + ":\n\n" + contractSummary
                            + "\nOpen the 'Contract with Professional' module to create, send, countersign, renew, or download PDFs.",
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

        String smartReply = buildContextualReply(prompt, mode, brandName, industry, planName,
                brandCampaigns, brandPitches, unreadNotifs, wishlistCount, teamCount, brandMembers, brandSquads, pendingRequests, brandInvoices, brandVideos);
        return Map.of("reply", smartReply, "provider", "live-context", "contextSummary", contextSnapshot);
    }

    @SuppressWarnings("unchecked")
    private String tryCallGemini(String prompt, String mode, String contextSnapshot, BrandProfile profile) {
        if (geminiApiKey == null || geminiApiKey.isBlank()) {
            return null;
        }
        String key = geminiApiKey.trim();
        String systemInstruction = "You are the Entertainment World Brand Workspace AI Assistant. "
                + "Answer concisely, clearly, and actionably using ONLY the live brand dashboard data and workspace guide below. "
                + "Mode: " + mode + ". "
                + "Live Dashboard Context: " + contextSnapshot + ". "
                + "About Company: " + (profile.getAboutCompany() != null ? profile.getAboutCompany() : "N/A") + ". "
                + "Team Roles & Security Matrix (8 roles): "
                + "1) Admin (max 2, Brand Owner/Lead: full workspace access, Subscription, Billing, Seats, Final Publish & Payouts); "
                + "2) Editor (Campaign/Content Manager: create/edit Campaign Posts, upload Promo Videos, draft briefs, shortlist creators, submit for review; cannot publish live or release payouts); "
                + "3) Approver (Brand Head/Creative Director: review scripts, pitches & deliverables, request edits, give final Approve sign-off before going live); "
                + "4) Viewer (Stakeholder/Analyst: read-only access to Dashboard, Analytics, Campaign status & Invoices); "
                + "5) Campaign Manager (create/manage campaign posts, briefs, creator shortlists & submit for review); "
                + "6) Finance Manager (manage invoices, budgets, Razorpay billing & release payouts); "
                + "7) Talent Scout (find creators, manage Wishlist & send collaboration requests); "
                + "8) Content Reviewer (review scripts/cuts & request timestamped changes during IN_REVIEW). "
                + "Step-by-Step Workflow: Stage 1 Idea (Editor/Campaign Manager + Admin) -> Stage 2 Scripting (Editor -> Approver) -> Stage 3 Editing (Editor/Creator) -> Stage 4 Review (Approver/Content Reviewer + Viewer) -> Stage 5 Publishing (Admin/Finance Manager). "
                + "Team Rules (SOP): 1) File naming [Campaign]_[Type]_v[Number]_[YYYY-MM-DD] (never final_final); 2) Keep all feedback in dashboard Messages/Deliverable Review; 3) Batch revisions into one numbered list with timestamps; 4) Approval Gate: nothing goes live or gets paid without Approver sign-off; 5) Clear Handoffs: update status and tag @Role.";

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

    private String buildContextualReply(String prompt, String mode, String brandName, String industry, String planName,
                                        List<Campaign> brandCampaigns, List<BrandCampaignPitch> brandPitches,
                                        long unreadNotifs, int wishlistCount, int teamCount, List<TeamMember> brandMembers,
                                        List<InfluencerTeamSquad> brandSquads, long pendingRequests,
                                        List<PaymentInvoice> brandInvoices, List<BrandPromotionalVideo> brandVideos) {
        String lower = prompt.toLowerCase(Locale.ROOT);
        long pendingPitches = brandPitches.stream().filter(p -> "PENDING".equalsIgnoreCase(p.getStatus())).count();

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
                        "Live Brandboard Insights for %s:\n"
                                + "• Plan: %s | Team Seats Used: %d\n"
                                + "• Active Campaigns: %d | Incoming Pitches: %d (%d pending)\n"
                                + "• Wishlisted Creators: %d | Team Groups: %d | Promotional Videos: %d\n"
                                + "• Unread Notifications: %d | Pending Hire Requests: %d | Invoices: %d",
                        brandName, planName, teamCount, brandCampaigns.size(), brandPitches.size(), pendingPitches,
                        wishlistCount, brandSquads.size(), brandVideos.size(), unreadNotifs, pendingRequests, brandInvoices.size());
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

        if (lower.contains("invoice") || lower.contains("bill") || lower.contains("pay")) {
            String existingInv = brandInvoices.isEmpty()
                    ? "• No invoices created yet."
                    : brandInvoices.stream().limit(5)
                    .map(i -> "• " + i.getInvoiceNumber() + " — ₹" + i.getTotalAmount() + " [" + i.getStatus() + "]")
                    .collect(Collectors.joining("\n"));
            return String.format(
                    "Payments & Invoices for %s:\n\n"
                            + "Already Existing Invoices (%d):\n%s\n\n"
                            + "How to Create & Pay a New Invoice:\n"
                            + "1. Open Payments & Invoices (Billing) in the sidebar.\n"
                            + "2. Enter the subtotal amount (GST 18% & TDS 10% are calculated automatically) and click Create invoice.\n"
                            + "3. Click Pay via Razorpay on any pending invoice to complete verified payment.",
                    brandName, brandInvoices.size(), existingInv);
        }

        return String.format(
                "Live Snapshot for %s (%s • %s):\n"
                        + "• Campaigns: %d | Incoming Pitches: %d (%d pending)\n"
                        + "• Wishlisted Creators: %d | Promo Videos: %d\n"
                        + "• Unread Notifications: %d | Team Seats Used: %d\n\n"
                        + "Ask me about Subscription & Pricing, Campaigns & Pitches, Find Creators, Team Seats, Promotional Videos, or Invoices (including existing items and how to create new ones)!",
                brandName, industry, planName, brandCampaigns.size(), brandPitches.size(), pendingPitches,
                wishlistCount, brandVideos.size(), unreadNotifs, teamCount);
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
