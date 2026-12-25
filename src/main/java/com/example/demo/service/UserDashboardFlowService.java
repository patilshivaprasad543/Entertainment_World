package com.example.demo.service;

import com.example.demo.controller.AdminGovernanceController;
import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.talentplatform.brand.model.BrandFollow;
import com.talentplatform.brand.model.BrandOffer;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.BrandPromotionalVideo;
import com.talentplatform.brand.model.Notification;
import com.talentplatform.brand.repository.BrandFollowRepository;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.NotificationRepository;
import com.talentplatform.brand.service.BrandFollowerNotificationService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Central automatic synchronization and real-time notification engine connecting
 * the standalone User / Audience Portal with all respective platform dashboards
 * (Admin, Casting, Production House, Brands, Event Management, and Professionals).
 */
@Service
public class UserDashboardFlowService {

    @Autowired(required = false)
    private UserAccountRepository userAccountRepository;

    @Autowired(required = false)
    private VendorNotificationRepository vendorNotificationRepository;

    @Autowired
    private ObjectProvider<SubscriptionService> subscriptionServiceProvider;

    @Autowired(required = false)
    private UserFollowRepository userFollowRepository;

    @Autowired(required = false)
    private BrandFollowRepository brandFollowRepository;

    @Autowired(required = false)
    private BrandProfileRepository brandProfileRepository;

    @Autowired(required = false)
    private NotificationRepository brandNotificationRepository;

    @Autowired(required = false)
    private BrandFollowerNotificationService brandFollowerNotificationService;

    @Autowired(required = false)
    private PlatformContractRepository platformContractRepository;

    @Autowired(required = false)
    private PlatformPaymentRecordRepository platformPaymentRecordRepository;

    /**
     * Automatically provisions the default Audience Free plan, welcomes the new User,
     * and notifies Admin Dashboard when a new User registers.
     */
    public void onUserRegistered(UserAccount user) {
        if (user == null || user.getRole() != UserRole.USER) return;
        try {
            SubscriptionService subSvc = subscriptionServiceProvider != null ? subscriptionServiceProvider.getIfAvailable() : null;
            if (subSvc != null) {
                subSvc.ensureActiveOrDefaultFree(user);
            }
        } catch (Exception ignored) {}

        try {
            if (vendorNotificationRepository != null) {
                vendorNotificationRepository.save(new VendorNotification(
                        user,
                        "Welcome to Entertainment World",
                        "Your User Dashboard is ready! Explore movies, trailers, brand promotions, event showcases, and verified stars.",
                        "USER_WELCOME",
                        user.getId()
                ));
                if (userAccountRepository != null) {
                    List<UserAccount> admins = userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.ADMIN));
                    for (UserAccount admin : admins) {
                        if (admin.isSuspended()) continue;
                        vendorNotificationRepository.save(new VendorNotification(
                                admin,
                                "New User Registered: " + nonBlank(user.getFullName(), user.getEmail()),
                                nonBlank(user.getFullName(), "User") + " (" + nonBlank(user.getEmail(), "") + ")"
                                        + (isNotBlank(user.getCity()) ? " from " + user.getCity() : "")
                                        + " joined the Users & Audience Portal.",
                                "USER_REGISTERED",
                                user.getId()
                        ));
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    /**
     * Notifies Admin Dashboard when a User activates or upgrades a paid subscription plan.
     */
    public void onUserSubscriptionActivated(UserAccount user, UserSubscription saved) {
        if (user == null || saved == null || user.getRole() != UserRole.USER) return;
        BigDecimal total = saved.getTotalPaid() != null ? saved.getTotalPaid() : BigDecimal.ZERO;
        if (total.compareTo(BigDecimal.ZERO) <= 0) return;
        try {
            if (vendorNotificationRepository != null && userAccountRepository != null) {
                String planName = saved.getPlan() != null ? nonBlank(saved.getPlan().getPlanName(), "Audience Plan") : "Audience Plan";
                List<UserAccount> admins = userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.ADMIN));
                for (UserAccount admin : admins) {
                    if (admin.isSuspended()) continue;
                    vendorNotificationRepository.save(new VendorNotification(
                            admin,
                            "User Plan Activated: " + planName,
                            nonBlank(user.getFullName(), user.getEmail()) + " activated " + planName
                                    + " (" + nonBlank(saved.getBillingCycle(), "MONTHLY") + ") — ₹" + total.toPlainString()
                                    + " [" + nonBlank(saved.getInvoiceNumber(), "SUB") + "].",
                            "USER_SUBSCRIPTION_ACTIVATED",
                            saved.getId()
                    ));
                }
            }
        } catch (Exception ignored) {}
    }

    /**
     * Dispatches automatic movie/trailer release notifications to active Users when a
     * Casting Studio or Production House publishes new content.
     */
    public int notifyMovieReleaseToUsers(String studioName, String title, String category, Long sourceId) {
        if (userAccountRepository == null || vendorNotificationRepository == null) return 0;
        String cleanStudio = nonBlank(studioName, "Production Studio");
        String cleanTitle = nonBlank(title, "New Release");
        String cleanCat = nonBlank(category, "Movie");
        int sent = 0;
        try {
            List<UserAccount> users = userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.USER));
            List<VendorNotification> batch = new ArrayList<>();
            for (UserAccount u : users) {
                if (u.isSuspended()) continue;
                batch.add(new VendorNotification(
                        u,
                        "New " + cleanCat + ": " + truncate(cleanTitle, 110),
                        cleanStudio + " just published \"" + cleanTitle + "\" (" + cleanCat + "). Watch it now in Movies & Streaming.",
                        "NEW_MOVIE_RELEASE",
                        sourceId
                ));
                sent++;
            }
            if (!batch.isEmpty()) {
                vendorNotificationRepository.saveAll(batch);
            }
        } catch (Exception ignored) {}
        return sent;
    }

    /**
     * Automatically notifies Brand followers and active Users when a Brand publishes
     * a new Promotional Post / Offer.
     */
    public int notifyBrandPromoPostToUsers(UserAccount brandUser, BrandPromotionalPost post) {
        if (post == null || vendorNotificationRepository == null) return 0;
        String brandName = brandUser != null
                ? nonBlank(brandUser.getOrganizationName(), nonBlank(brandUser.getFullName(), "Brand Partner"))
                : "Brand Partner";
        String brandEmail = brandUser != null ? nonBlank(brandUser.getEmail(), "") : "";
        String codePart = isNotBlank(post.getOfferCode()) ? " (Offer Code: " + post.getOfferCode() + ")" : "";
        String notifTitle = brandName + " — New Promotion: " + truncate(nonBlank(post.getTitle(), "Brand Promo"), 90);
        String notifMsg = brandName + " published \"" + nonBlank(post.getTitle(), "Promotional Post") + "\"" + codePart + ".";

        Set<Long> alreadyNotifiedIds = new HashSet<>();
        int sent = 0;
        try {
            if (brandFollowerNotificationService != null && !brandEmail.isBlank()) {
                sent += brandFollowerNotificationService.notifyFollowers(
                        brandName, brandEmail, notifTitle, notifMsg, "BRAND_PROMO_UPDATE");
                if (brandFollowRepository != null && userAccountRepository != null) {
                    for (BrandFollow bf : brandFollowRepository.findByBrandEmailIgnoreCaseOrderByFollowedAtDesc(brandEmail)) {
                        if (isNotBlank(bf.getFollowerEmail())) {
                            userAccountRepository.findByEmailIgnoreCase(bf.getFollowerEmail().trim())
                                    .ifPresent(u -> alreadyNotifiedIds.add(u.getId()));
                        }
                    }
                }
            }
            if (userAccountRepository != null) {
                List<UserAccount> users = userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.USER));
                List<VendorNotification> batch = new ArrayList<>();
                for (UserAccount u : users) {
                    if (u.isSuspended() || alreadyNotifiedIds.contains(u.getId())) continue;
                    batch.add(new VendorNotification(
                            u, notifTitle, notifMsg, "BRAND_PROMO_UPDATE", post.getId()
                    ));
                    sent++;
                }
                if (!batch.isEmpty()) {
                    vendorNotificationRepository.saveAll(batch);
                }
            }
        } catch (Exception ignored) {}
        return sent;
    }

    /**
     * Automatically notifies a Brand Dashboard (both topbar bell & Brand inbox)
     * when a User or member starts following the Brand.
     */
    public void notifyBrandOfFollower(String brandEmail, String brandCompanyName, UserAccount follower) {
        if (follower == null || !isNotBlank(brandEmail)) return;
        String fName = nonBlank(follower.getFullName(), follower.getEmail());
        String fRole = follower.getRole() != null ? follower.getRole().getDisplayName() : "Member";
        try {
            if (userAccountRepository != null && vendorNotificationRepository != null) {
                userAccountRepository.findByEmailAndRole(brandEmail.trim().toLowerCase(Locale.ROOT), UserRole.BRAND)
                        .or(() -> userAccountRepository.findByEmailIgnoreCase(brandEmail.trim()))
                        .ifPresent(brandAcc -> vendorNotificationRepository.save(new VendorNotification(
                                brandAcc,
                                "New Brand Follower",
                                fName + " (" + fRole + ") started following " + nonBlank(brandCompanyName, "your brand") + ".",
                                "NEW_FOLLOWER",
                                follower.getId()
                        )));
            }
            if (brandProfileRepository != null && brandNotificationRepository != null) {
                brandProfileRepository.findByAccountEmailIgnoreCase(brandEmail.trim()).ifPresent(bp -> {
                    Notification n = new Notification();
                    n.setBrandId(bp.getId());
                    n.setType("NEW_FOLLOWER");
                    n.setMessage(fName + " (" + fRole + ") started following your brand.");
                    n.setRead(false);
                    brandNotificationRepository.save(n);
                });
            }
        } catch (Exception ignored) {}
    }

    /**
     * Syncs User's SavedWishlistItem USER_FOLLOW_BRAND toggle into BrandFollowRepository
     * so Brand Dashboard's Brand Followers module reflects every follow/unfollow immediately.
     */
    public void syncUserBrandFollowFromWishlist(UserAccount user, Long targetId, String brandNameHint, boolean nowFollowing) {
        if (user == null || !isNotBlank(user.getEmail()) || brandFollowRepository == null) return;
        try {
            String brandEmail = "";
            String brandCompanyName = nonBlank(brandNameHint, "");
            if (targetId != null && targetId > 0) {
                if (userAccountRepository != null) {
                    Optional<UserAccount> brandAcc = userAccountRepository.findById(targetId)
                            .filter(u -> u.getRole() == UserRole.BRAND);
                    if (brandAcc.isPresent()) {
                        brandEmail = nonBlank(brandAcc.get().getEmail(), "");
                        brandCompanyName = nonBlank(brandAcc.get().getOrganizationName(),
                                nonBlank(brandAcc.get().getFullName(), brandCompanyName));
                    }
                }
                if (brandEmail.isBlank() && brandProfileRepository != null) {
                    Optional<BrandProfile> bp = brandProfileRepository.findById(targetId);
                    if (bp.isPresent()) {
                        brandEmail = nonBlank(bp.get().getAccountEmail(), "");
                        brandCompanyName = nonBlank(bp.get().getBrandName(), brandCompanyName);
                    }
                }
            }
            if (brandEmail.isBlank() && !brandCompanyName.isBlank() && brandProfileRepository != null) {
                String matchName = brandCompanyName.trim();
                brandEmail = brandProfileRepository.findAll().stream()
                        .filter(b -> b.getBrandName() != null && b.getBrandName().trim().equalsIgnoreCase(matchName))
                        .map(BrandProfile::getAccountEmail)
                        .filter(Objects::nonNull)
                        .findFirst()
                        .orElse("");
            }
            if (brandEmail.isBlank()) return;

            String normBrandEmail = brandEmail.trim().toLowerCase(Locale.ROOT);
            String normFollowerEmail = user.getEmail().trim().toLowerCase(Locale.ROOT);
            Optional<BrandFollow> existing = brandFollowRepository
                    .findByBrandEmailIgnoreCaseAndFollowerEmailIgnoreCase(normBrandEmail, normFollowerEmail);

            if (nowFollowing) {
                if (existing.isEmpty()) {
                    BrandFollow bf = new BrandFollow();
                    bf.setBrandCompanyName(nonBlank(brandCompanyName, "Brand Partner"));
                    bf.setBrandEmail(normBrandEmail);
                    bf.setFollowerName(nonBlank(user.getFullName(), normFollowerEmail));
                    bf.setFollowerEmail(normFollowerEmail);
                    bf.setFollowerRole(user.getRole() == UserRole.USER ? "USER" : "PROFESSIONAL");
                    bf.setFollowedAt(LocalDateTime.now());
                    brandFollowRepository.save(bf);
                    notifyBrandOfFollower(normBrandEmail, bf.getBrandCompanyName(), user);
                }
            } else {
                existing.ifPresent(brandFollowRepository::delete);
            }
        } catch (Exception ignored) {}
    }

    /**
     * Automatically notifies a Brand Dashboard when a User rates or comments on a Promotional Video.
     */
    public void notifyBrandOfVideoReview(BrandPromotionalVideo video, UserAccount reviewer, int rating, String comment) {
        if (video == null || reviewer == null) return;
        String rName = nonBlank(reviewer.getFullName(), reviewer.getEmail());
        String snippet = isNotBlank(comment) ? ": \"" + truncate(comment.trim(), 90) + "\"" : "";
        String msg = rName + " rated your promo video \"" + nonBlank(video.getTitle(), "Video") + "\" " + rating + "★" + snippet;
        try {
            if (brandNotificationRepository != null && video.getBrandId() != null) {
                Notification n = new Notification();
                n.setBrandId(video.getBrandId());
                n.setType("BRAND_VIDEO_REVIEW");
                n.setMessage(msg);
                n.setRead(false);
                brandNotificationRepository.save(n);
            }
            if (brandProfileRepository != null && userAccountRepository != null && vendorNotificationRepository != null && video.getBrandId() != null) {
                brandProfileRepository.findById(video.getBrandId()).ifPresent(bp -> {
                    if (isNotBlank(bp.getAccountEmail())) {
                        userAccountRepository.findByEmailAndRole(bp.getAccountEmail().trim().toLowerCase(Locale.ROOT), UserRole.BRAND)
                                .or(() -> userAccountRepository.findByEmailIgnoreCase(bp.getAccountEmail().trim()))
                                .ifPresent(brandAcc -> vendorNotificationRepository.save(new VendorNotification(
                                        brandAcc,
                                        "New Promotional Video Review",
                                        msg,
                                        "BRAND_VIDEO_REVIEW",
                                        video.getId()
                                )));
                    }
                });
            }
        } catch (Exception ignored) {}
    }

    /**
     * Automatically notifies both the Brand's topbar bell and the claiming User when an Offer is claimed.
     */
    public void notifyBrandOfferClaim(BrandOffer offer, UserAccount claimant, String actionType) {
        if (offer == null || claimant == null || vendorNotificationRepository == null) return;
        String cName = nonBlank(claimant.getFullName(), claimant.getEmail());
        String verb = "APPLY".equalsIgnoreCase(actionType) ? "applied to" : "claimed";
        String codePart = isNotBlank(offer.getCouponCode()) ? " [Code: " + offer.getCouponCode() + "]" : "";
        try {
            vendorNotificationRepository.save(new VendorNotification(
                    claimant,
                    "Offer Claimed: " + truncate(nonBlank(offer.getTitle(), "Brand Offer"), 100),
                    "You " + verb + " \"" + nonBlank(offer.getTitle(), "Brand Offer") + "\" from "
                            + nonBlank(offer.getBrandName(), "Brand Partner") + codePart + ".",
                    "BRAND_OFFER_CLAIMED",
                    offer.getId()
            ));
            if (brandProfileRepository != null && userAccountRepository != null && offer.getBrandId() != null) {
                brandProfileRepository.findById(offer.getBrandId()).ifPresent(bp -> {
                    if (isNotBlank(bp.getAccountEmail())) {
                        userAccountRepository.findByEmailAndRole(bp.getAccountEmail().trim().toLowerCase(Locale.ROOT), UserRole.BRAND)
                                .or(() -> userAccountRepository.findByEmailIgnoreCase(bp.getAccountEmail().trim()))
                                .ifPresent(brandAcc -> vendorNotificationRepository.save(new VendorNotification(
                                        brandAcc,
                                        "New Offer Claim: " + truncate(nonBlank(offer.getTitle(), "Offer"), 90),
                                        cName + " (" + (claimant.getRole() != null ? claimant.getRole().getDisplayName() : "Member")
                                                + ") " + verb + " \"" + nonBlank(offer.getTitle(), "Offer") + "\"" + codePart + ".",
                                        "OFFER_CLAIM",
                                        offer.getId()
                                )));
                    }
                });
            }
        } catch (Exception ignored) {}
    }

    /**
     * Automatically notifies all followers (including Users) when a Professional uploads a new video/showreel.
     */
    public int notifyFollowedProfessionalNewVideo(UserAccount professional, ProfessionalVideo video) {
        if (professional == null || video == null || userFollowRepository == null || vendorNotificationRepository == null) return 0;
        int sent = 0;
        try {
            List<UserFollow> followers = userFollowRepository.findByFollowing(professional);
            List<VendorNotification> batch = new ArrayList<>();
            String proName = nonBlank(professional.getFullName(), "Professional");
            String vTitle = nonBlank(video.getTitle(), "New Showreel");
            for (UserFollow f : followers) {
                UserAccount follower = f.getFollower();
                if (follower == null || follower.isSuspended() || Objects.equals(follower.getId(), professional.getId())) continue;
                batch.add(new VendorNotification(
                        follower,
                        proName + " posted a new video",
                        proName + " uploaded \"" + vTitle + "\" (" + nonBlank(video.getCategory(), "Showreel") + ").",
                        "FOLLOWED_PRO_POST",
                        video.getId()
                ));
                sent++;
            }
            if (!batch.isEmpty()) {
                vendorNotificationRepository.saveAll(batch);
            }
        } catch (Exception ignored) {}
        return sent;
    }

    /**
     * Automatically fans out Admin Dashboard announcements as real-time in-app notifications
     * to every active member of the targeted dashboard(s), including Users.
     */
    public int notifyAdminAnnouncementToTargets(PlatformAnnouncement announcement) {
        if (announcement == null || !announcement.isActive()
                || userAccountRepository == null || vendorNotificationRepository == null) {
            return 0;
        }
        int sent = 0;
        try {
            List<UserAccount> allUsers = userAccountRepository.findAll();
            List<VendorNotification> batch = new ArrayList<>();
            String title = "Announcement: " + truncate(nonBlank(announcement.getTitle(), "Platform Update"), 110);
            String msg = truncate(nonBlank(announcement.getMessage(), ""), 450);
            for (UserAccount u : allUsers) {
                if (u.isSuspended() || u.getRole() == null || u.getRole() == UserRole.ADMIN) continue;
                if (!AdminGovernanceController.matchesAudienceForRole(announcement, u.getRole())) continue;
                batch.add(new VendorNotification(
                        u,
                        title,
                        msg,
                        "PLATFORM_ANNOUNCEMENT",
                        announcement.getId()
                ));
                sent++;
            }
            if (!batch.isEmpty()) {
                vendorNotificationRepository.saveAll(batch);
            }
        } catch (Exception ignored) {}
        return sent;
    }

    /**
     * Automatically notifies Admins when a User (or non-Admin member) replies to a support ticket.
     */
    public void notifyAdminsOfSupportReply(SupportTicket ticket, UserAccount sender, String message) {
        if (ticket == null || sender == null || sender.getRole() == UserRole.ADMIN
                || userAccountRepository == null || vendorNotificationRepository == null) {
            return;
        }
        try {
            String code = nonBlank(ticket.getTicketCode(), "#" + ticket.getId());
            String snippet = truncate(nonBlank(message, ""), 140);
            List<UserAccount> admins = userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.ADMIN));
            for (UserAccount admin : admins) {
                if (admin.isSuspended()) continue;
                vendorNotificationRepository.save(new VendorNotification(
                        admin,
                        "Support Ticket Reply (" + code + ")",
                        nonBlank(sender.getFullName(), sender.getEmail()) + " ("
                                + (sender.getRole() != null ? sender.getRole().getDisplayName() : "Member")
                                + ") replied: " + snippet,
                        "SUPPORT_TICKET_USER_REPLY",
                        ticket.getId()
                ));
            }
        } catch (Exception ignored) {}
    }

    /**
     * Automatically syncs User booking/enquiry cancellation to the Event Management Dashboard
     * (notifying the Event Organizer and cancelling any active CLIENT_ENQUIRY contract).
     */
    public void onUserBookingCancelled(UserAccount user, UserAudienceBooking booking) {
        if (user == null || booking == null) return;
        boolean isEnquiry = "MANAGER_ENQUIRY".equalsIgnoreCase(booking.getBookingType());
        try {
            if (isEnquiry && platformContractRepository != null && booking.getId() != null) {
                List<PlatformContract> contracts = platformContractRepository
                        .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("CLIENT_ENQUIRY", booking.getId());
                for (PlatformContract ct : contracts) {
                    if (!"CANCELLED".equalsIgnoreCase(ct.getContractStatus()) && !"COMPLETED".equalsIgnoreCase(ct.getContractStatus())) {
                        ct.setContractStatus("CANCELLED");
                        ct.setUpdatedAt(LocalDateTime.now());
                        platformContractRepository.save(ct);
                    }
                }
            }
            if (isEnquiry && booking.getTargetId() != null && userAccountRepository != null && vendorNotificationRepository != null) {
                userAccountRepository.findById(booking.getTargetId()).ifPresent(org ->
                        vendorNotificationRepository.save(new VendorNotification(
                                org,
                                "Client Enquiry Cancelled: " + nonBlank(booking.getBookingCode(), "#" + booking.getId()),
                                nonBlank(user.getFullName(), user.getEmail()) + " cancelled enquiry \""
                                        + nonBlank(booking.getTitle(), "Event Enquiry") + "\".",
                                "CLIENT_ENQUIRY_CANCELLED",
                                booking.getId()
                        )));
            }
        } catch (Exception ignored) {}
    }

    /**
     * Automatically records/updates PlatformPaymentRecord and sends User receipt notification
     * when a User pays an Event Management Client Enquiry, keeping Event, Admin, and User ledgers synced.
     */
    public void syncClientEnquiryPaymentToPlatform(
            UserAccount client,
            UserAccount organizer,
            UserAudienceBooking booking,
            BigDecimal total,
            BigDecimal payNow,
            BigDecimal newPaid,
            BigDecimal newRem,
            String payStatus,
            String paymentMode
    ) {
        if (client == null || organizer == null || booking == null) return;
        try {
            if (platformPaymentRecordRepository != null && booking.getId() != null) {
                PlatformPaymentRecord rec = platformPaymentRecordRepository
                        .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc("EVENT_BOOKING", booking.getId())
                        .stream()
                        .findFirst()
                        .orElseGet(() -> {
                            PlatformPaymentRecord np = new PlatformPaymentRecord();
                            np.setRelatedModule("EVENT_BOOKING");
                            np.setRelatedRecordId(booking.getId());
                            np.setPayer(client);
                            np.setReceiver(organizer);
                            np.setCreatedAt(LocalDateTime.now());
                            return np;
                        });
                rec.setTotalAmount(total);
                rec.setPaidAmount(newPaid);
                rec.setPendingAmount(newRem);
                rec.setPaymentStatus(payStatus);
                rec.setPaymentMethod(truncate(nonBlank(paymentMode, "RAZORPAY"), 30));
                rec.setPaymentDate(LocalDate.now());
                rec.setDescription(truncate("Client Enquiry Payment (" + nonBlank(booking.getBookingCode(), "#" + booking.getId())
                        + ") — " + nonBlank(booking.getTitle(), "Event Service"), 500));
                rec.setUpdatedAt(LocalDateTime.now());
                platformPaymentRecordRepository.save(rec);
            }
            if (vendorNotificationRepository != null) {
                vendorNotificationRepository.save(new VendorNotification(
                        client,
                        "Payment Receipt: " + nonBlank(booking.getBookingCode(), "#" + booking.getId()),
                        "Your payment of ₹" + payNow.toPlainString() + " to "
                                + nonBlank(organizer.getOrganizationName(), organizer.getFullName())
                                + " (" + payStatus + ") has been recorded.",
                        "USER_PAYMENT_RECEIPT",
                        booking.getId()
                ));
            }
        } catch (Exception ignored) {}
    }

    /**
     * Automatically notifies the Event Organizer when a User likes, comments on, or reviews
     * an Event Showcase Post.
     */
    public void notifyOrganizerOfPostEngagement(EventPost post, UserAccount actor, String action, String detail) {
        if (post == null || post.getOrganizer() == null || actor == null || vendorNotificationRepository == null) return;
        if (Objects.equals(post.getOrganizer().getId(), actor.getId())) return;
        try {
            String actorName = nonBlank(actor.getFullName(), actor.getEmail());
            String postTitle = nonBlank(post.getTitle(), "Event Showcase");
            String msg = actorName + " " + nonBlank(action, "interacted with") + " your event post \"" + postTitle + "\""
                    + (isNotBlank(detail) ? ": " + truncate(detail.trim(), 100) : ".");
            vendorNotificationRepository.save(new VendorNotification(
                    post.getOrganizer(),
                    "Event Post Activity: " + truncate(postTitle, 90),
                    msg,
                    "EVENT_POST_ENGAGEMENT",
                    post.getId()
            ));
        } catch (Exception ignored) {}
    }

    private static boolean isNotBlank(String s) { return s != null && !s.trim().isEmpty(); }
    private static String nonBlank(String v, String fallback) { return (v == null || v.isBlank()) ? fallback : v.trim(); }
    private static String truncate(String v, int max) { return v == null || v.length() <= max ? v : v.substring(0, max); }
}
