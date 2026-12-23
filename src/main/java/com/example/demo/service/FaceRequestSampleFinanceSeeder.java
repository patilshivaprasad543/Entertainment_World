package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.service.PasswordService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Opt-in sample dataset builder for the Face Request Payment, Agreement,
 * Escrow Ledger, Overdue SLA, Cancellation Refund &amp; Credit Note workflow.
 */
@Service
public class FaceRequestSampleFinanceSeeder {

    private final FaceRequestFinanceService financeService;
    private final PasswordService passwordService;
    private final UserAccountRepository userRepo;
    private final ProductionHouseRepository phRepo;
    private final CastingCompanyRepository companyRepo;
    private final ArtistProfileRepository artistRepo;
    private final FaceRequestRepository faceRequestRepo;
    private final CastingCharacterRepository charRepo;
    private final ShortlistedProfileRepository shortlistRepo;
    private final PaymentRequestRepository paymentRequestRepo;
    private final RazorpayPaymentTransactionRepository razorpayTxRepo;
    private final ActorPaymentRepository actorPaymentRepo;
    private final InvoiceRepository invoiceRepo;
    private final RefundRepository refundRepo;
    private final CreditNoteRepository creditNoteRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CastingCallPostRepository castingCallRepo;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AuditionRepository auditionRepo;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private AuditionInviteRepository inviteRepo;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CastingCallApplicationRepository applicationRepo;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProductionConfirmationRepository confirmationRepo;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private BookingOfferRepository bookingOfferRepo;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private FaceRequestMessagingService messagingService;

    @Value("${app.face-request.seed-sample:false}")
    private boolean seedOnStartup;

    public FaceRequestSampleFinanceSeeder(
            FaceRequestFinanceService financeService,
            PasswordService passwordService,
            UserAccountRepository userRepo,
            ProductionHouseRepository phRepo,
            CastingCompanyRepository companyRepo,
            ArtistProfileRepository artistRepo,
            FaceRequestRepository faceRequestRepo,
            CastingCharacterRepository charRepo,
            ShortlistedProfileRepository shortlistRepo,
            PaymentRequestRepository paymentRequestRepo,
            RazorpayPaymentTransactionRepository razorpayTxRepo,
            ActorPaymentRepository actorPaymentRepo,
            InvoiceRepository invoiceRepo,
            RefundRepository refundRepo,
            CreditNoteRepository creditNoteRepo
    ) {
        this.financeService = financeService;
        this.passwordService = passwordService;
        this.userRepo = userRepo;
        this.phRepo = phRepo;
        this.companyRepo = companyRepo;
        this.artistRepo = artistRepo;
        this.faceRequestRepo = faceRequestRepo;
        this.charRepo = charRepo;
        this.shortlistRepo = shortlistRepo;
        this.paymentRequestRepo = paymentRequestRepo;
        this.razorpayTxRepo = razorpayTxRepo;
        this.actorPaymentRepo = actorPaymentRepo;
        this.invoiceRepo = invoiceRepo;
        this.refundRepo = refundRepo;
        this.creditNoteRepo = creditNoteRepo;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        if (seedOnStartup) {
            seedSampleData("sample");
        }
    }

    @Transactional
    public Map<String, Object> seedSampleData(String rawSuffix) {
        String sfx = (rawSuffix == null || rawSuffix.isBlank()) ? "sample" : rawSuffix.trim().toLowerCase(Locale.ROOT);
        String phEmail = "fr-" + sfx + "-ph@example.org";
        if (userRepo.findByEmailIgnoreCase(phEmail).isPresent()) {
            return Map.of("alreadySeeded", true, "phEmail", phEmail);
        }

        financeService.ensureDefaultTaxSetting();
        financeService.ensureDefaultAgreementTemplate();

        // 1. One Production House (Approved & GST-registered in Karnataka)
        UserAccount phUser = new UserAccount("Saffron Reel Pictures " + sfx, phEmail, "Secret123!", UserRole.PRODUCTION_HOUSE);
        phUser.setVerificationStatus(VerificationStatus.APPROVED);
        phUser = userRepo.save(phUser);

        ProductionHouse ph = new ProductionHouse();
        ph.setUserAccount(phUser);
        ph.setCompanyName("Saffron Reel Pictures Pvt Ltd (" + sfx + ")");
        ph.setCompanyType("Private Limited");
        ph.setYearEstablished(2019);
        ph.setRegisteredOfficeAddress("14 Residency Road, Ashok Nagar");
        ph.setCity("Bengaluru");
        ph.setState("Karnataka");
        ph.setOfficialEmail(phEmail);
        ph.setPhoneNumber("+91 9845011122");
        ph.setWhatsappNumber("+91 9845011122");
        ph.setGstin("29AABCS1234F1Z5");
        ph.setPanNumber("AABCS1234F");
        ph.setContactPersonName("Meenakshi Rao");
        ph.setContactPersonDesignation("Executive Producer");
        ph.setContactPersonMobile("+91 9845011122");
        ph.setContactPersonEmail(phEmail);
        ph.setTermsAccepted(true);
        ph.setNoActorFeeDeclared(true);
        ph.setVerificationStatus("APPROVED");
        ph.setVerifiedBadge(true);
        ph.setSuspended(false);
        ph = phRepo.save(ph);

        // 2. One Casting Company (Karnataka -> intra-state CGST + SGST)
        String ccEmail = "fr-" + sfx + "-cc@example.org";
        CastingCompany cc = new CastingCompany();
        cc.setRepresentativeName("Raghavendra Menon");
        cc.setOrganizationType("Casting Studio");
        cc.setCompanyName("Starlight Casting Bureau (" + sfx + ")");
        cc.setCompanyLogoPath("/uploads/logos/starlight.png");
        cc.setCompanyEmail(ccEmail);
        cc.setContactNumber("+91 9845022233");
        cc.setPasswordHash(passwordService.hash("Secret123!"));
        cc.setCompanyAddress("Indiranagar 100ft Road");
        cc.setCity("Bengaluru");
        cc.setState("Karnataka");
        cc.setCountry("India");
        cc.setYearEstablished(2017);
        cc.setProjectTypesInterest("Film, Web Series, Ad");
        cc.setTalentSought("Kannada, Hindi, Tamil Actors");
        cc.setCompanyDescription("Sample licensed casting bureau for escrow testing.");
        cc.setAccountStatus("Approved");
        cc.setVerifiedBadge(true);
        cc.setSubscriptionActive(true);
        cc.setSubscriptionExpiry(LocalDate.now().plusDays(30));
        cc.setActivePassCode("PASS_3_SUBSCRIPTION");
        cc = companyRepo.save(cc);

        // 3. Three Actors with encrypted payout profiles (Bank/UPI + PAN)
        ActorSeed a1 = createActor(sfx, 1, "Aarav Kulkarni", "Male", "BANK", "AAAPK1234A");
        ActorSeed a2 = createActor(sfx, 2, "Meera Nair", "Female", "UPI", null);
        ActorSeed a3 = createActor(sfx, 3, "Vikram Sen", "Male", "BANK", "BBBPS5678B");

        // 4. Case A: Paid Face Request + Agreement + GST Invoice + Paid Actor Advance + Overdue Actor Advance
        FaceRequest frPaid = createFr(ph, cc, "FR-SMP-PAID-" + sfx.toUpperCase(Locale.ROOT), "Coastal Monsoon");
        CastingCharacter cHero = addChar(frPaid, "Lead Hero", "Male", new BigDecimal("40000.00"));
        CastingCharacter cHeroine = addChar(frPaid, "Lead Actress", "Female", new BigDecimal("30000.00"));
        ShortlistedProfile sp1 = addShortlist(frPaid, cHero, a1.profile(), new BigDecimal("40000.00"));
        ShortlistedProfile sp2 = addShortlist(frPaid, cHeroine, a2.profile(), new BigDecimal("30000.00"));

        financeService.acceptAgreementAsProductionHouse(phUser, frPaid.getId());
        financeService.acceptAgreementAsCastingCompany(cc, frPaid.getId());
        financeService.submitFinalSelectedList(phUser, frPaid.getId(), Map.of());
        Map<String, Object> prPaidMap = financeService.sendPaymentRequest(cc, frPaid.getId(), Map.of("notes", "Sample escrow batch"));
        Long prPaidId = Long.parseLong(String.valueOf(prPaidMap.get("id")));
        PaymentRequest prPaid = paymentRequestRepo.findById(prPaidId).orElseThrow();

        RazorpayPaymentTransaction rzpPaid = new RazorpayPaymentTransaction();
        rzpPaid.setInternalTxnRef("RZP-SMP-" + sfx.toUpperCase(Locale.ROOT) + "-1");
        rzpPaid.setRazorpayOrderId("order_smp_" + sfx + "_paid");
        rzpPaid.setRazorpayPaymentId("pay_smp_" + sfx + "_paid");
        rzpPaid.setModuleType("FACE_REQUEST_PAYMENT");
        rzpPaid.setReferenceId(prPaid.getId());
        rzpPaid.setPaymentRequestId(prPaid.getId());
        rzpPaid.setFaceRequestId(frPaid.getId());
        rzpPaid.setPayerUserId(phUser.getId());
        rzpPaid.setPayerRole("PRODUCTION_HOUSE");
        rzpPaid.setPayerName(ph.getCompanyName());
        rzpPaid.setPayerEmail(phEmail);
        rzpPaid.setAmountInr(prPaid.getTotalPayableAmount().setScale(2, RoundingMode.HALF_UP));
        rzpPaid.setAmountPaise(Math.round(prPaid.getTotalPayableAmount().doubleValue() * 100.0));
        rzpPaid.setCurrency("INR");
        rzpPaid.setReceipt(prPaid.getPaymentRequestCode());
        rzpPaid.setPaymentMethod("UPI");
        rzpPaid.setStatus("PAID");
        rzpPaid.setVerifiedAt(LocalDateTime.now());
        rzpPaid = razorpayTxRepo.save(rzpPaid);

        financeService.onRazorpayPaymentCaptured(rzpPaid, "UPI");
        financeService.confirmPaymentReceipt(cc, prPaid.getId());

        // Pay Actor 1 (Aarav) cleanly & confirm receipt; make Actor 2 (Meera) OVERDUE
        List<ActorPayment> paidAps = actorPaymentRepo.findByFaceRequestIdOrderByIdAsc(frPaid.getId());
        ActorPayment ap1 = paidAps.stream().filter(a -> Objects.equals(a.getArtistId(), a1.profile().getId())).findFirst().orElseThrow();
        ActorPayment ap2 = paidAps.stream().filter(a -> Objects.equals(a.getArtistId(), a2.profile().getId())).findFirst().orElseThrow();

        financeService.respondToBookingOfferAsActor(a1.user(), sp1.getId(), "ACCEPT", "Confirmed dates!");
        financeService.recordActorPayment(cc, ap1.getId(), Map.of(
                "paymentMethod", "IMPS",
                "referenceId", "UTR-SMP-" + sfx.toUpperCase(Locale.ROOT) + "-001",
                "notes", "Advance settled promptly"
        ), null);
        financeService.confirmActorPaymentReceipt(a1.user(), ap1.getId(), true, "Credited via IMPS");

        ap2.setDueAt(LocalDateTime.now().minusDays(3));
        actorPaymentRepo.save(ap2);
        financeService.checkAndEscalateOverdueActorPayments();

        Invoice paidInvoice = invoiceRepo.findByPaymentRequestId(prPaid.getId()).orElseThrow();

        // 5. Case B: Failed Payment Attempt
        FaceRequest frFail = createFr(ph, cc, "FR-SMP-FAIL-" + sfx.toUpperCase(Locale.ROOT), "Midnight Signal");
        CastingCharacter cVillain = addChar(frFail, "Antagonist", "Male", new BigDecimal("25000.00"));
        addShortlist(frFail, cVillain, a3.profile(), new BigDecimal("25000.00"));
        financeService.acceptAgreementAsProductionHouse(phUser, frFail.getId());
        financeService.acceptAgreementAsCastingCompany(cc, frFail.getId());
        financeService.submitFinalSelectedList(phUser, frFail.getId(), Map.of());
        Map<String, Object> prFailMap = financeService.sendPaymentRequest(cc, frFail.getId(), Map.of("notes", "Sample failed payment case"));
        Long prFailId = Long.parseLong(String.valueOf(prFailMap.get("id")));
        PaymentRequest prFail = paymentRequestRepo.findById(prFailId).orElseThrow();

        RazorpayPaymentTransaction rzpFail = new RazorpayPaymentTransaction();
        rzpFail.setInternalTxnRef("RZP-SMP-" + sfx.toUpperCase(Locale.ROOT) + "-FAIL");
        rzpFail.setRazorpayOrderId("order_smp_" + sfx + "_fail");
        rzpFail.setRazorpayPaymentId("pay_smp_" + sfx + "_fail");
        rzpFail.setModuleType("FACE_REQUEST_PAYMENT");
        rzpFail.setReferenceId(prFail.getId());
        rzpFail.setPaymentRequestId(prFail.getId());
        rzpFail.setFaceRequestId(frFail.getId());
        rzpFail.setPayerUserId(phUser.getId());
        rzpFail.setPayerRole("PRODUCTION_HOUSE");
        rzpFail.setPayerName(ph.getCompanyName());
        rzpFail.setPayerEmail(phEmail);
        rzpFail.setAmountInr(prFail.getTotalPayableAmount().setScale(2, RoundingMode.HALF_UP));
        rzpFail.setAmountPaise(Math.round(prFail.getTotalPayableAmount().doubleValue() * 100.0));
        rzpFail.setCurrency("INR");
        rzpFail.setReceipt(prFail.getPaymentRequestCode());
        rzpFail.setStatus("FAILED");
        rzpFail.setFailureReason("Bank declined authorization in test simulation");
        rzpFail = razorpayTxRepo.save(rzpFail);
        financeService.onRazorpayPaymentFailed(rzpFail, "Bank declined authorization in test simulation");

        // 6. Case C: Cancellation with Refund & Credit Note
        FaceRequest frCancel = createFr(ph, cc, "FR-SMP-CANC-" + sfx.toUpperCase(Locale.ROOT), "Harbor Shadows");
        CastingCharacter cSupport = addChar(frCancel, "Detective Aid", "Male", new BigDecimal("20000.00"));
        addShortlist(frCancel, cSupport, a3.profile(), new BigDecimal("20000.00"));
        financeService.acceptAgreementAsProductionHouse(phUser, frCancel.getId());
        financeService.acceptAgreementAsCastingCompany(cc, frCancel.getId());
        financeService.submitFinalSelectedList(phUser, frCancel.getId(), Map.of());
        Map<String, Object> prCancelMap = financeService.sendPaymentRequest(cc, frCancel.getId(), Map.of("notes", "Sample cancellation case"));
        Long prCancelId = Long.parseLong(String.valueOf(prCancelMap.get("id")));
        financeService.submitOfflinePayment(phUser, prCancelId, "BANK_TRANSFER", "NEFT-SMP-" + sfx.toUpperCase(Locale.ROOT), "Sample offline NEFT", null);
        financeService.confirmPaymentReceipt(cc, prCancelId);
        Map<String, Object> cancelRes = financeService.cancelFaceRequestWithRefund(
                frCancel.getId(), "PRODUCTION_HOUSE", phUser.getId(), ph.getCompanyName(),
                "Shoot schedule deferred; refunding under agreement terms.", null, "RFD-NEFT-" + sfx.toUpperCase(Locale.ROOT));

        Refund cancelRefund = refundRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(frCancel.getId()).stream().findFirst().orElseThrow();
        CreditNote cancelCn = creditNoteRepo.findByFaceRequestIdOrderByIdDesc(frCancel.getId()).stream().findFirst().orElseThrow();

        // Seed CastingCallPost, Audition, AuditionInvite, Application, ProductionConfirmation, BookingOffer & MessageThread on Paid Case
        if (castingCallRepo != null && auditionRepo != null && confirmationRepo != null && bookingOfferRepo != null) {
            frPaid.setSynopsis("High-stakes coastal mystery shot in Karnataka & Maharashtra.");
            frPaid.setLanguage("Kannada, Hindi");
            frPaid.setShootLocation("Bengaluru / Coastal Karnataka");
            faceRequestRepo.save(frPaid);

            CastingCallPost post = new CastingCallPost();
            post.setFaceRequest(frPaid);
            post.setCastingCompany(cc);
            post.setProductionHouse(ph);
            post.setPostCode("CC-SMP-" + sfx.toUpperCase(Locale.ROOT));
            post.setTitle(frPaid.getProjectName());
            post.setProjectType(frPaid.getProjectType());
            post.setSynopsis(frPaid.getSynopsis());
            post.setLanguage(frPaid.getLanguage());
            post.setShootLocation(frPaid.getShootLocation());
            post.setAuditionLocation("Bengaluru Studio / Self-Tape");
            post.setAuditionStartDate(frPaid.getAuditionStartDate());
            post.setAuditionEndDate(frPaid.getAuditionEndDate());
            post.setCharactersPublicJson("[{\"id\":" + cHero.getId() + ",\"name\":\"" + cHero.getName() + "\",\"gender\":\"Male\",\"ageMin\":22,\"ageMax\":36}]");
            post.setPublicMediaJson("[]");
            post.setStatus("LIVE");
            post.setPublishedAt(LocalDateTime.now().minusDays(2));
            post = castingCallRepo.save(post);

            if (inviteRepo != null) {
                AuditionInvite inv = new AuditionInvite();
                inv.setFaceRequest(frPaid);
                inv.setCharacter(cHero);
                inv.setCastingCompany(cc);
                inv.setArtist(a1.profile());
                inv.setAuditionMode("SELF_TAPE");
                inv.setScheduledDate(LocalDate.now());
                inv.setScheduledTime("11:00 AM");
                inv.setStatus("ACCEPTED");
                inv.setRespondedAt(LocalDateTime.now().minusHours(12));
                inviteRepo.save(inv);
            }
            if (applicationRepo != null) {
                CastingCallApplication app = new CastingCallApplication();
                app.setCastingCallPost(post);
                app.setFaceRequest(frPaid);
                app.setCharacter(cHeroine);
                app.setArtist(a2.profile());
                app.setCoverMessage("Theatre lead available immediately.");
                app.setStatus("SHORTLISTED_FOR_AUDITION");
                applicationRepo.save(app);
            }
            Audition au = new Audition();
            au.setFaceRequest(frPaid);
            au.setCharacter(cHero);
            au.setArtist(a1.profile());
            au.setAuditionMode("SELF_TAPE");
            au.setScheduledDate(LocalDate.now());
            au.setRating(5);
            au.setStatus("COMPLETED");
            au.setNotes("Strong dramatic range");
            au = auditionRepo.save(au);

            ProductionConfirmation conf = new ProductionConfirmation();
            conf.setFaceRequest(frPaid);
            conf.setShortlistedProfile(sp1);
            conf.setCharacter(cHero);
            conf.setArtist(a1.profile());
            conf.setConfirmedAdvanceAmount(sp1.getAgreedAdvanceAmount());
            conf.setStatus("CONFIRMED");
            conf = confirmationRepo.save(conf);

            BookingOffer offer = new BookingOffer();
            offer.setFaceRequest(frPaid);
            offer.setShortlistedProfile(sp1);
            offer.setConfirmation(conf);
            offer.setCharacter(cHero);
            offer.setCastingCompany(cc);
            offer.setArtist(a1.profile());
            offer.setRoleName(cHero.getName());
            offer.setTotalFeeAmount(new BigDecimal("100000.00"));
            offer.setAdvanceAmount(sp1.getAgreedAdvanceAmount());
            offer.setStatus("CONFIRMED");
            offer.setConfirmedAt(LocalDateTime.now());
            bookingOfferRepo.save(offer);
        }
        if (messagingService != null) {
            messagingService.ensurePcCcThread(frPaid);
            messagingService.postSystemMessage(frPaid, "Sample workflow ready: Casting Call, Audition, Confirmation, Booking Offer & Razorpay Invoice.");
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("alreadySeeded", false);
        out.put("productionHouseId", ph.getId());
        out.put("phEmail", phEmail);
        out.put("castingCompanyId", cc.getId());
        out.put("ccEmail", ccEmail);
        out.put("actorIds", List.of(a1.profile().getId(), a2.profile().getId(), a3.profile().getId()));
        out.put("paidFaceRequestId", frPaid.getId());
        out.put("invoiceNumber", paidInvoice.getInvoiceNumber());
        out.put("overdueActorPaymentId", ap2.getId());
        out.put("failedFaceRequestId", frFail.getId());
        out.put("cancelledFaceRequestId", frCancel.getId());
        out.put("refundCode", cancelRefund.getRefundCode());
        out.put("creditNoteNumber", cancelCn.getCreditNoteNumber());
        out.put("cancelSummary", cancelRes);
        return out;
    }

    private record ActorSeed(UserAccount user, ArtistProfile profile) {}

    private ActorSeed createActor(String sfx, int idx, String name, String gender, String mode, String pan) {
        String email = "fr-" + sfx + "-actor" + idx + "@example.org";
        UserAccount u = new UserAccount(name + " " + sfx, email, "Secret123!", UserRole.ACTOR);
        u.setPhone("+91 984509900" + idx);
        u.setVerificationStatus(VerificationStatus.APPROVED);
        u = userRepo.save(u);

        ArtistProfile a = new ArtistProfile();
        a.setFullName(name + " " + sfx);
        a.setEmail(email);
        a.setPhone("+91 984509900" + idx);
        a.setCategory("Actor");
        a.setGender(gender);
        a.setAge(26 + idx);
        a.setCity("Bengaluru");
        a.setAgencyName("Independent");
        a.setExpertise("Experienced");
        a.setLanguages("Kannada, Hindi, English");
        a.setSkills("Drama, Action");
        a.setAvatarUrl("/images/talent-actor.jpg");
        a.setHasVideo(false);
        a.setProfileVerified(true);
        a = artistRepo.save(a);

        Map<String, Object> profileReq = new LinkedHashMap<>();
        profileReq.put("preferredMode", mode);
        profileReq.put("accountHolderName", name);
        profileReq.put("bankName", "HDFC Bank");
        profileReq.put("accountNumber", "5010002233445" + idx);
        profileReq.put("ifscCode", "HDFC0001234");
        profileReq.put("upiId", "actor" + idx + sfx + "@okicici");
        if (pan != null) profileReq.put("panNumber", pan);
        financeService.saveActorPayoutProfile(u, profileReq);
        return new ActorSeed(u, a);
    }

    private FaceRequest createFr(ProductionHouse ph, CastingCompany cc, String code, String projectName) {
        FaceRequest fr = new FaceRequest();
        fr.setRequestCode(code);
        fr.setProductionHouse(ph);
        fr.setCastingCompany(cc);
        fr.setProjectName(projectName);
        fr.setProjectType("Film");
        fr.setAuditionStartDate(LocalDate.now().plusDays(1));
        fr.setAuditionEndDate(LocalDate.now().plusDays(4));
        fr.setShootStartDate(LocalDate.now().plusDays(15));
        fr.setShootEndDate(LocalDate.now().plusDays(30));
        fr.setPaymentModel("LEGACY_ESCROW");
        fr.setStatus("PROFILES_SHARED");
        return faceRequestRepo.save(fr);
    }

    private CastingCharacter addChar(FaceRequest fr, String name, String gender, BigDecimal advanceBudget) {
        CastingCharacter c = new CastingCharacter();
        c.setFaceRequest(fr);
        c.setName(name);
        c.setRoleDescription("Key speaking role: " + name);
        c.setGender(gender);
        c.setAgeMin(22);
        c.setAgeMax(36);
        c.setLanguage("Kannada, Hindi");
        c.setLookOrSkills("Dramatic performance");
        c.setActorsNeeded(1);
        c.setBudgetPerActor(advanceBudget);
        return charRepo.save(c);
    }

    private ShortlistedProfile addShortlist(FaceRequest fr, CastingCharacter ch, ArtistProfile artist, BigDecimal advance) {
        ShortlistedProfile sp = new ShortlistedProfile();
        sp.setFaceRequest(fr);
        sp.setCharacter(ch);
        sp.setArtist(artist);
        sp.setSharedWithProductionHouse(true);
        sp.setCastingNotes("Shortlisted & evaluated by casting team");
        sp.setPhDecision("SELECTED");
        sp.setAgreedAdvanceAmount(advance);
        sp.setBookingStatus("NONE");
        sp.setSharedAt(LocalDateTime.now().minusHours(4));
        sp.setDecidedAt(LocalDateTime.now().minusHours(2));
        return shortlistRepo.save(sp);
    }
}
