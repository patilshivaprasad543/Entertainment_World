package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.ContactReleaseService;
import com.example.demo.service.FaceRequestMessagingService;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.service.PasswordService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class ContactReleaseWorkflowEndToEndTest {

    @Autowired private ContactReleaseService contactReleaseService;
    @Autowired private FaceRequestMessagingService messagingService;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private ProductionHouseRepository phRepo;
    @Autowired private CastingCompanyRepository ccRepo;
    @Autowired private ArtistProfileRepository artistRepo;
    @Autowired private FaceRequestRepository faceRequestRepo;
    @Autowired private CastingCharacterRepository charRepo;
    @Autowired private ShortlistedProfileRepository shortlistRepo;
    @Autowired private PaymentRequestRepository paymentRequestRepo;
    @Autowired private OfferLetterRepository offerLetterRepo;
    @Autowired private AgreementRepository agreementRepo;

    @Test
    void fullContactReleaseLifecycleAndServerGuards() {
        String sfx = UUID.randomUUID().toString().substring(0, 8);

        // 1. Setup Verified PH, CC, 2 Actors
        UserAccount phUser = new UserAccount("PH Owner " + sfx, "ph-" + sfx + "@test.in", "Secret123!", UserRole.PRODUCTION_HOUSE);
        phUser.setVerificationStatus(VerificationStatus.APPROVED);
        phUser = userRepo.save(phUser);

        ProductionHouse ph = new ProductionHouse();
        ph.setUserAccount(phUser);
        ph.setCompanyName("Test Production " + sfx);
        ph.setCompanyType("Private Limited");
        ph.setYearEstablished(2020);
        ph.setRegisteredOfficeAddress("MG Road");
        ph.setCity("Bengaluru");
        ph.setState("Karnataka");
        ph.setOfficialEmail(phUser.getEmail());
        ph.setPhoneNumber("9876543210");
        ph.setContactPersonName("Owner");
        ph.setContactPersonDesignation("Producer");
        ph.setContactPersonMobile("9876543210");
        ph.setContactPersonEmail(phUser.getEmail());
        ph.setTermsAccepted(true);
        ph.setNoActorFeeDeclared(true);
        ph.setVerificationStatus("APPROVED");
        ph.setVerifiedBadge(true);
        ph = phRepo.save(ph);

        CastingCompany cc = new CastingCompany();
        cc.setRepresentativeName("Casting Lead");
        cc.setCompanyName("Test Casting " + sfx);
        cc.setCompanyLogoPath("/img/logo.png");
        cc.setCompanyEmail("cc-" + sfx + "@test.in");
        cc.setContactNumber("9876500000");
        cc.setPasswordHash("hash");
        cc.setCompanyAddress("Indiranagar");
        cc.setCity("Bengaluru");
        cc.setState("Karnataka");
        cc.setCountry("India");
        cc.setCompanyDescription("Test casting company");
        cc = ccRepo.save(cc);

        ArtistProfile a1 = createActor("Actor Allow " + sfx, "a1-" + sfx + "@test.in", "9999900001");
        ArtistProfile a2 = createActor("Actor Decline " + sfx, "a2-" + sfx + "@test.in", "9999900002");

        UserAccount u1 = createActorUser(a1);
        UserAccount u2 = createActorUser(a2);

        FaceRequest fr = new FaceRequest();
        fr.setRequestCode("FR-CR-" + sfx.toUpperCase());
        fr.setProductionHouse(ph);
        fr.setCastingCompany(cc);
        fr.setProjectName("Contact Release Movie " + sfx);
        fr.setProjectType("Film");
        fr.setStatus("PROFILES_SHARED");
        fr.setPaymentModel("CONTACT_RELEASE");
        fr = faceRequestRepo.save(fr);

        CastingCharacter ch = new CastingCharacter();
        ch.setFaceRequest(fr);
        ch.setName("Lead Hero");
        ch.setBudgetPerActor(new BigDecimal("50000"));
        ch = charRepo.save(ch);

        ShortlistedProfile sp1 = createSelectedProfile(fr, ch, a1);
        ShortlistedProfile sp2 = createSelectedProfile(fr, ch, a2);

        // Guard A: Message containing phone/email is blocked before any contact release
        final UserAccount fPhUser = phUser;
        final FaceRequest fFr = fr;
        assertThrows(ResponseStatusException.class, () ->
                messagingService.postMessageFromProductionHouse(fPhUser, fFr.getId(),
                        Map.of("body", "Call me on 9876543210 or email test@example.com"), null));

        // Guard B: Offer Letter is blocked before contact release
        assertThrows(ResponseStatusException.class, () ->
                contactReleaseService.saveOfferLetter(fPhUser,
                        Map.of("shortlistedProfileId", sp1.getId(), "feeAmount", "50000"), true));

        // 2. Request consents (with anti-bypass acceptance)
        Map<String, Object> consentReq = contactReleaseService.requestConsentsForSelected(phUser, fr.getId(), true);
        assertEquals(2, consentReq.get("requestedCount"));

        // 3. Actor 1 ALLOWS, Actor 2 DECLINES
        List<Map<String, Object>> a1Consents = contactReleaseService.listConsentsForActor(u1);
        assertEquals(1, a1Consents.size());
        Long c1Id = Long.valueOf(String.valueOf(a1Consents.get(0).get("id")));
        contactReleaseService.respondConsent(u1, c1Id, "ALLOW", "Happy to share");

        List<Map<String, Object>> a2Consents = contactReleaseService.listConsentsForActor(u2);
        Long c2Id = Long.valueOf(String.valueOf(a2Consents.get(0).get("id")));
        contactReleaseService.respondConsent(u2, c2Id, "DECLINE", "Busy");

        assertEquals("REJECTED", shortlistRepo.findById(sp2.getId()).orElseThrow().getPhDecision());

        // 4. CC sends Contact Release Payment Request (1 consenting candidate only)
        Map<String, Object> prResp = contactReleaseService.sendContactReleasePaymentRequest(cc, fr.getId(), null, 5);
        assertEquals(1, prResp.get("candidateCount"));
        Long prId = Long.valueOf(String.valueOf(prResp.get("paymentRequestId")));

        // Mark verified & confirmed (simulating Razorpay capture + confirmation)
        PaymentRequest pr = paymentRequestRepo.findById(prId).orElseThrow();
        pr.setStatus("FUNDS_CONFIRMED");
        pr.setFundsConfirmed(true);
        paymentRequestRepo.save(pr);

        int released = contactReleaseService.releaseContactsForVerifiedPayment(prId, "Test Webhook");
        assertEquals(1, released);

        // Verify ONLY Actor 1 contact is released
        List<Map<String, Object>> releasedList = contactReleaseService.listReleasedContactsForProductionHouse(phUser, fr.getId());
        assertEquals(1, releasedList.size());
        assertEquals("9999900001", releasedList.get(0).get("phone"));

        // 5. Create & Send Offer Letter (Actor 1)
        Map<String, Object> offerResp = contactReleaseService.saveOfferLetter(phUser, Map.of(
                "shortlistedProfileId", sp1.getId(),
                "offerType", "PER_PROJECT",
                "feeAmount", "50000",
                "advanceAmount", "15000",
                "balanceDueDate", LocalDate.now().plusDays(15).toString(),
                "validUntil", LocalDate.now().plusDays(5).toString()
        ), true);
        Long offerId = Long.valueOf(String.valueOf(offerResp.get("id")));
        assertEquals("SENT", offerResp.get("status"));

        // Guard C: Shoot schedule blocked before Advance recorded
        assertThrows(ResponseStatusException.class, () ->
                contactReleaseService.scheduleActorShoot(fPhUser, Map.of("offerLetterId", offerId)));

        // CC view-only follow-up MUST NOT leak salary/money amounts
        List<Map<String, Object>> ccView = contactReleaseService.listCcFollowUpStatuses(cc, fr.getId());
        assertEquals(1, ccView.size());
        assertFalse(ccView.get(0).containsKey("feeAmount"));
        assertFalse(ccView.get(0).containsKey("totalFeeAmount"));
        assertFalse(ccView.get(0).containsKey("advanceAmount"));

        // 6. Actor accepts Offer -> auto-generates read-only Agreement
        Map<String, Object> accepted = contactReleaseService.respondToOffer(u1, offerId, "ACCEPT", "Accepted!");
        assertEquals("ACCEPTED", accepted.get("status"));
        assertNotNull(accepted.get("generatedAgreementId"));

        // Mark agreement both-accepted for direct advance recording test
        Long agrId = Long.valueOf(String.valueOf(accepted.get("generatedAgreementId")));
        Agreement agr = agreementRepo.findById(agrId).orElseThrow();
        agr.setPhAccepted(true);
        agr.setCcAccepted(true);
        agr.setStatus("BOTH_ACCEPTED");
        agreementRepo.save(agr);

        // 7. PH records Direct Advance (with TDS)
        Map<String, Object> adv = contactReleaseService.recordDirectActorPayment(phUser, Map.of(
                "offerLetterId", offerId,
                "paymentStage", "ADVANCE",
                "grossAmount", "15000",
                "paymentMethod", "NEFT",
                "referenceId", "UTR123456"
        ));
        assertEquals("PAID", adv.get("status"));
        assertEquals("PRODUCTION_HOUSE", adv.get("payerRole"));

        // 8. Schedule Shoot -> Actor Confirms -> Mark JOINED
        Map<String, Object> sched = contactReleaseService.scheduleActorShoot(phUser, Map.of(
                "offerLetterId", offerId,
                "shootDate", LocalDate.now().plusDays(4).toString(),
                "location", "Bengaluru Studio",
                "callTime", "07:00 AM"
        ));
        Long attId = Long.valueOf(String.valueOf(sched.get("id")));
        Map<String, Object> confirmed = contactReleaseService.confirmShootSchedule(u1, attId);
        assertEquals(true, confirmed.get("actorConfirmedSchedule"));

        Map<String, Object> marked = contactReleaseService.markShootAttendance(phUser, attId, "JOINED", "SHOOTING", "On set");
        assertEquals("JOINED", marked.get("attendanceStatus"));
        assertEquals("SHOOTING", marked.get("bookingStage"));

        // 9. Offer expiry job expires past-due SENT offers
        OfferLetter expiredOffer = new OfferLetter();
        expiredOffer.setOfferNumber("OFR-EXP-" + sfx);
        expiredOffer.setFaceRequestId(fr.getId());
        expiredOffer.setShortlistedProfileId(sp1.getId());
        expiredOffer.setProductionHouseId(ph.getId());
        expiredOffer.setCastingCompanyId(cc.getId());
        expiredOffer.setArtistId(a1.getId());
        expiredOffer.setStatus("SENT");
        expiredOffer.setValidUntil(LocalDate.now().minusDays(2));
        expiredOffer = offerLetterRepo.save(expiredOffer);

        contactReleaseService.processOfferExpiriesAndBalanceOverdue();
        assertEquals("EXPIRED", offerLetterRepo.findById(expiredOffer.getId()).orElseThrow().getStatus());
    }

    private ArtistProfile createActor(String name, String email, String phone) {
        ArtistProfile a = new ArtistProfile();
        a.setFullName(name);
        a.setEmail(email);
        a.setPhone(phone);
        a.setCategory("Actor");
        a.setGender("Male");
        a.setAge(26);
        a.setCity("Bengaluru");
        a.setAgencyName("Independent");
        a.setExpertise("Intermediate");
        a.setLanguages("English, Hindi, Kannada");
        a.setAvatarUrl("/img/avatar.png");
        a.setHasVideo(false);
        a.setSkills("Acting, Drama");
        a.setVerificationStatus("APPROVED");
        return artistRepo.save(a);
    }

    private UserAccount createActorUser(ArtistProfile a) {
        UserAccount u = new UserAccount(a.getFullName(), a.getEmail(), "Secret123!", UserRole.ACTOR);
        u.setVerificationStatus(VerificationStatus.APPROVED);
        return userRepo.save(u);
    }

    private ShortlistedProfile createSelectedProfile(FaceRequest fr, CastingCharacter ch, ArtistProfile a) {
        ShortlistedProfile sp = new ShortlistedProfile();
        sp.setFaceRequest(fr);
        sp.setCharacter(ch);
        sp.setArtist(a);
        sp.setSharedWithProductionHouse(true);
        sp.setPhDecision("SELECTED");
        sp.setConsentStatus("NOT_REQUESTED");
        sp.setContactReleased(false);
        return shortlistRepo.save(sp);
    }
}
