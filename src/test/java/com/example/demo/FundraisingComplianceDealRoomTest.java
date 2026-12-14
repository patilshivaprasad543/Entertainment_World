package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.service.PasswordService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class FundraisingComplianceDealRoomTest {

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private InvestorProfileRepository investorProfileRepository;
    @Autowired private CastingCompanyRepository castingCompanyRepository;
    @Autowired private CastingProjectRepository castingProjectRepository;
    @Autowired private CastingPitchProfileRepository pitchProfileRepository;
    @Autowired private RazorpayPaymentTransactionRepository razorpayTxRepository;
    @Autowired private com.example.demo.service.InvestorWorkspaceService investorWorkspaceService;
    @Autowired private PasswordService passwordService;

    private MockHttpSession login(MockMvc mockMvc, String endpoint, String email, String extraFieldsJson) throws Exception {
        String body = "{\"email\":\"" + email + "\",\"password\":\"Secret123!\"" + extraFieldsJson + "}";
        MvcResult res = mockMvc.perform(post(endpoint)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    @Test
    void fullSection42ComplianceAndDealRoomLifecycleWorksEndToEnd() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // 1. Seed Super Admin, Investor (PRO for NDA test), 2nd Investor (for 200-offeree cap test), and Casting Company + Project
        UserAccount admin = new UserAccount("Compliance Admin " + suffix, "adm-s42-" + suffix + "@example.org", "Secret123!", UserRole.ADMIN);
        admin.setVerificationStatus(VerificationStatus.APPROVED);
        admin = userAccountRepository.save(admin);
        MockHttpSession admSession = login(mockMvc, "/api/auth/admin/login", admin.getEmail(), "");

        UserAccount investor = new UserAccount("Vikram Sethi " + suffix, "inv-s42-" + suffix + "@example.org", "Secret123!", UserRole.INVESTOR);
        investor = userAccountRepository.save(investor);
        MockHttpSession invSession = login(mockMvc, "/api/auth/investors/login", investor.getEmail(), "");

        UserAccount investor2 = new UserAccount("Neha Kapoor " + suffix, "inv2-s42-" + suffix + "@example.org", "Secret123!", UserRole.INVESTOR);
        investor2 = userAccountRepository.save(investor2);

        CastingCompany studio = new CastingCompany();
        studio.setRepresentativeName("Rohan Studio " + suffix);
        studio.setOrganizationType("Production House");
        studio.setCompanyName("Surya Pictures " + suffix);
        studio.setCompanyLogoPath("/uploads/logos/surya.png");
        studio.setCompanyEmail("cast-s42-" + suffix + "@example.org");
        studio.setContactNumber("+91 9820012345");
        studio.setPasswordHash(passwordService.hash("Secret123!"));
        studio.setCompanyAddress("Andheri West");
        studio.setCity("Mumbai");
        studio.setState("Maharashtra");
        studio.setCountry("India");
        studio.setCompanyDescription("Feature film production house");
        studio.setAccountStatus("Approved");
        studio.setVerifiedBadge(true);
        studio.setSubscriptionActive(true);
        studio.setSubscriptionExpiry(LocalDate.now().plusDays(30));
        studio.setActivePassCode("PASS_3_SUBSCRIPTION");
        studio = castingCompanyRepository.save(studio);
        MockHttpSession castSession = login(mockMvc, "/api/auth/login", studio.getCompanyEmail(), ",\"portal\":\"COMPANY\"");

        CastingProject project = new CastingProject();
        project.setCompanyId(studio.getId());
        project.setProjectTitle("Section 42 Noir " + suffix);
        project.setProjectType("Feature Film");
        project.setGenre("Thriller");
        project.setProductionHouseName(studio.getCompanyName());
        project.setCastingCompanyName(studio.getCompanyName());
        project.setProjectDetails("Neo-noir screenplay with OTT lock");
        project.setLogline("Private placement slate feature");
        project.setProjectLanguage("Hindi");
        project.setProductionStage("Pre-production");
        project.setProjectStage("Pre-production");
        project.setTargetCategory("Actor");
        project.setRequiresExternalInvestment(true);
        project.setOpenForInvestment(true);
        project.setFundraisingApprovalStatus("APPROVED");
        project.setFundingGoal(new BigDecimal("5000000"));
        project.setRequiredInvestmentAmount(new BigDecimal("5000000"));
        project.setTotalEstimatedBudget(new BigDecimal("10000000"));
        project.setExpectedReturns("15% Equity + 1st Priority Recoupment");
        project.setPitchDeckUrl("https://docs.example.org/deck-" + suffix + ".pdf");
        project.setStatus("ACTIVE");
        project.setPostedDate(LocalDate.now());
        project = castingProjectRepository.save(project);

        // 2. Investor updates Profile with PAN/CIN + Registered Bank Details (PRO tier for NDA test)
        mockMvc.perform(put("/api/investor/profile")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "investorName": "Vikram Sethi",
                                  "firmName": "Sethi Capital AIF",
                                  "panOrCin": "ABCPV1234K",
                                  "investorType": "VC_FUND",
                                  "registeredBankName": "HDFC Bank",
                                  "registeredBankAccountLast4": "4321",
                                  "registeredBankIfsc": "HDFC0000123",
                                  "investmentModel": "Equity"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.panOrCin").value("ABCPV1234K"))
                .andExpect(jsonPath("$.registeredBankAccountLast4").value("4321"))
                .andExpect(jsonPath("$.kycStatus").value("PENDING_REVIEW"));

        InvestorProfile invProf = investorProfileRepository.findByUserAccountId(investor.getId()).orElseThrow();
        invProf.setSubscriptionTier("PRO");
        invProf.setPlanExpiryDate(java.time.LocalDateTime.now().plusDays(30));
        invProf = investorProfileRepository.save(invProf);

        // 3. Casting submits Section 42 Pitch Profile -> missing docs rejected; complete submission stays hidden & blocked until Super Admin approves
        mockMvc.perform(post("/api/dashboard/investments/pitch-profile")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + project.getId()
                                + ",\"incorporationCertificateUrl\":\"https://docs.example.org/incorp.pdf\"}"))
                .andExpect(status().isBadRequest());

        MvcResult cppRes = mockMvc.perform(post("/api/dashboard/investments/pitch-profile")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + project.getId()
                                + ",\"incorporationCertificateUrl\":\"https://docs.example.org/incorp.pdf\""
                                + ",\"registeredValuerReportUrl\":\"https://docs.example.org/valuer.pdf\""
                                + ",\"boardResolutionUrl\":\"https://docs.example.org/board-res.pdf\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminApprovalStatus").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.maxOffereesAllowed").value(200))
                .andReturn();
        Long pitchProfileId = objectMapper.readTree(cppRes.getResponse().getContentAsString()).get("id").asLong();

        // Even though FundraisingRequest is APPROVED, pitching investors & marketplace stay blocked (409) until Admin approves Section 42 Pitch Profile!
        mockMvc.perform(post("/api/dashboard/investments/requests")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"investorUserId\":" + investor.getId()
                                + ",\"projectId\":" + project.getId()
                                + ",\"askAmount\":1500000,\"proposedTerms\":\"12% Equity\",\"pitchMessage\":\"Blocked before Sec 42 approval\"}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/investor/marketplace/" + project.getId() + "/express-interest")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"notes\":\"Blocked before Sec 42 approval\"}"))
                .andExpect(status().isConflict());

        MvcResult hiddenMp = mockMvc.perform(get("/api/investor/marketplace").session(invSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode hiddenArr = objectMapper.readTree(hiddenMp.getResponse().getContentAsString());
        boolean visibleBeforeAdmin = false;
        for (JsonNode n : hiddenArr) {
            if (n.get("projectId").asLong() == project.getId()) visibleBeforeAdmin = true;
        }
        assertFalse(visibleBeforeAdmin, "Project must stay hidden until Admin approves CastingPitchProfile");

        // 4. Super Admin KYC & Pitch Profile Queue moderation -> approves both!
        mockMvc.perform(get("/api/admin/compliance/queue").session(admSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.investorKycQueue[?(@.investorProfileId==" + invProf.getId() + ")].panOrCin").value("ABCPV1234K"))
                .andExpect(jsonPath("$.castingPitchProfiles[?(@.id==" + pitchProfileId + ")].adminApprovalStatus").value("PENDING_REVIEW"));

        mockMvc.perform(post("/api/admin/compliance/investor-kyc/" + invProf.getId() + "/approve")
                        .session(admSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"PAN & HDFC bank verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kycStatus").value("APPROVED"));

        mockMvc.perform(post("/api/admin/compliance/pitch-profiles/" + pitchProfileId + "/approve")
                        .session(admSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remarks\":\"Board resolution & valuer report approved\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminApprovalStatus").value("APPROVED"));

        // Now project appears in Investor Marketplace!
        MvcResult openMp = mockMvc.perform(get("/api/investor/marketplace").session(invSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode openArr = objectMapper.readTree(openMp.getResponse().getContentAsString());
        boolean visibleAfterAdmin = false;
        for (JsonNode n : openArr) {
            if (n.get("projectId").asLong() == project.getId()) visibleAfterAdmin = true;
        }
        assertTrue(visibleAfterAdmin, "Approved CastingPitchProfile project must appear in Investor Marketplace");

        // 5. Casting pitches Investor 1 & Unlock Deal Room (+ Section 42 200-offeree check)
        MvcResult pitchReqRes = mockMvc.perform(post("/api/dashboard/investments/requests")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"investorUserId\":" + investor.getId()
                                + ",\"projectId\":" + project.getId()
                                + ",\"askAmount\":1500000,\"proposedTerms\":\"12% Equity\",\"pitchMessage\":\"Private placement invite\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long req1Id = objectMapper.readTree(pitchReqRes.getResponse().getContentAsString()).get("requestId").asLong();

        MvcResult unlockRes = mockMvc.perform(post("/api/dashboard/investments/deals/" + req1Id + "/unlock-deal-room")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pas4OfferLetterUrl\":\"https://docs.example.org/pas4-" + suffix + ".pdf\",\"issuePas4Offer\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentOffereesCount").value(1))
                .andReturn();
        Long dealId = objectMapper.readTree(unlockRes.getResponse().getContentAsString()).get("dealId").asLong();

        // Simulate 200-offeree cap reached & ensure 2nd investor unlock is blocked with 409 Conflict!
        CastingPitchProfile cppEntity = pitchProfileRepository.findById(pitchProfileId).orElseThrow();
        cppEntity.setCurrentOffereesCount(200);
        pitchProfileRepository.save(cppEntity);

        MvcResult pitchReq2Res = mockMvc.perform(post("/api/dashboard/investments/requests")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"investorUserId\":" + investor2.getId()
                                + ",\"projectId\":" + project.getId()
                                + ",\"askAmount\":1000000,\"proposedTerms\":\"8% Equity\",\"pitchMessage\":\"201st investor test\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long req2Id = objectMapper.readTree(pitchReq2Res.getResponse().getContentAsString()).get("requestId").asLong();

        mockMvc.perform(post("/api/dashboard/investments/deals/" + req2Id + "/unlock-deal-room")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict());

        // Restore count to 1
        cppEntity.setCurrentOffereesCount(1);
        pitchProfileRepository.save(cppEntity);

        // 6. Investor signs NDA, views watermarked deck & downloads financials -> verified in Audit Logs
        mockMvc.perform(post("/api/investor/projects/" + project.getId() + "/sign-nda")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accepted\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ndaSigned").value(true));

        mockMvc.perform(get("/api/investor/watermark-context").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.panOrCin").value("ABCPV1234K"));

        mockMvc.perform(post("/api/investor/deals/" + dealId + "/audit")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentId\":\"DECK-1\",\"documentName\":\"Noir Pitch Deck\",\"actionType\":\"VIEWED_DECK\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.actionType").value("VIEWED_DECK"));

        mockMvc.perform(post("/api/investor/deals/" + dealId + "/audit")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentId\":\"FIN-1\",\"documentName\":\"Budget Sheet\",\"actionType\":\"DOWNLOADED_FINANCIALS\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/dashboard/investments/deals/" + dealId + "/audit-logs").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        // 7. In-App Deal Q&A + Meeting Scheduler
        mockMvc.perform(post("/api/investor/deals/" + dealId + "/qa")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messageText\":\"Please confirm OTT pre-sale floor.\",\"meetingDate\":\"2026-12-15\",\"meetingTime\":\"04:00 PM\",\"meetingLink\":\"https://meet.example.org/noir\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.senderRole").value("INVESTOR"));

        mockMvc.perform(post("/api/dashboard/investments/deals/" + dealId + "/qa")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"messageText\":\"Minimum Guarantee signed with streaming partner.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.senderRole").value("CASTING_COMPANY"));

        // 8. Strict Bank Matching Escrow Payment: wrong last-4 rejected, matching last-4 + IFSC accepted!
        mockMvc.perform(post("/api/investor/deals/" + dealId + "/escrow-payment")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remitterBankAccountLast4\":\"9999\",\"remitterIfsc\":\"HDFC0000123\",\"transactionReferenceUtr\":\"UTRWRONG99\",\"amountPaid\":1500000}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/investor/deals/" + dealId + "/escrow-payment")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"remitterBankAccountLast4\":\"4321\",\"remitterIfsc\":\"HDFC0000123\",\"transactionReferenceUtr\":\"UTR2026SEC42\",\"amountPaid\":1500000,\"bankReceiptUrl\":\"https://docs.example.org/utr.pdf\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PAYMENT_SUBMITTED"));

        // 9. Casting confirms receipt of funds -> 60-day allotment timer starts + uploads PAS-3 & Share Certificate -> SHARES_ALLOTTED
        mockMvc.perform(post("/api/dashboard/investments/deals/" + dealId + "/confirm-receipt")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.complianceStatus").value("PAYMENT_CONFIRMED"))
                .andExpect(jsonPath("$.allotmentDeadlineDate").value(LocalDate.now().plusDays(60).toString()))
                .andExpect(jsonPath("$.fundsWithdrawalLocked").value(true));

        mockMvc.perform(post("/api/dashboard/investments/deals/" + dealId + "/allotment-proof")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pas3FilingUrl\":\"https://docs.example.org/pas3-" + suffix + ".pdf\",\"shareCertificateUrl\":\"https://docs.example.org/cert-" + suffix + ".pdf\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.complianceStatus").value("SHARES_ALLOTTED"))
                .andExpect(jsonPath("$.fundsWithdrawalLocked").value(false));

        // Verify live Cap Table & downloadable Official Share Allotment Certificate
        mockMvc.perform(get("/api/dashboard/investments/cap-table").session(castSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.capTableEntries[?(@.dealId==" + dealId + ")].complianceStatus").value("SHARES_ALLOTTED"))
                .andExpect(jsonPath("$.totalAllottedCapital").value(1500000));

        mockMvc.perform(get("/api/investor/deals/" + dealId + "/allotment-certificate").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.complianceStatus").value("SHARES_ALLOTTED"))
                .andExpect(jsonPath("$.panOrCin").value("ABCPV1234K"))
                .andExpect(jsonPath("$.utrReference").value("UTR2026SEC42"));

        mockMvc.perform(get("/api/investor/deals/" + dealId + "/allotment-certificate/download").session(invSession))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Official Share Allotment")));

        // 10. Verify GET /api/investor/transactions includes both Escrow UTR + Razorpay rows and cumulative commitment works
        RazorpayPaymentTransaction rzp = new RazorpayPaymentTransaction();
        rzp.setInternalTxnRef("EW-RZP-" + suffix);
        rzp.setRazorpayOrderId("order_s42_" + suffix);
        rzp.setRazorpayPaymentId("pay_s42_" + suffix);
        rzp.setModuleType("INVESTOR_COMMITMENT");
        rzp.setReferenceId(dealId);
        rzp.setPayerUserId(investor.getId());
        rzp.setAmountInr(new BigDecimal("50000"));
        rzp.setAmountPaise(5000000L);
        rzp.setStatus("PAID");
        rzp.setMetadataJson("{\"dealId\":" + dealId + ",\"projectId\":" + project.getId() + "}");
        rzp.setVerifiedAt(java.time.LocalDateTime.now());
        rzp = razorpayTxRepository.save(rzp);

        Map<String, Object> incBody = new java.util.LinkedHashMap<>();
        incBody.put("dealStage", "COMMITTED");
        incBody.put("committedAmount", new BigDecimal("50000"));
        incBody.put("incrementCommitment", Boolean.TRUE);
        Map<String, Object> updatedDeal = investorWorkspaceService.updateDealStage(investor, dealId, incBody);
        assertEquals(0, new BigDecimal("1550000").compareTo(new BigDecimal(String.valueOf(updatedDeal.get("committedAmount")))));

        mockMvc.perform(get("/api/investor/transactions").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.paymentChannel=='BANK_ESCROW')].transactionReferenceUtr").value("UTR2026SEC42"))
                .andExpect(jsonPath("$[?(@.paymentChannel=='RAZORPAY')].transactionReferenceUtr").value("pay_s42_" + suffix));

        mockMvc.perform(get("/api/investor/transactions/razorpay/" + rzp.getId() + "/receipt").session(invSession))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Razorpay Payment Receipt")));

        // 11. Withdraw & Refund UTR flow on request #2
        mockMvc.perform(post("/api/dashboard/investments/deals/" + req2Id + "/withdraw-refund")
                        .session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"REFUND\",\"refundUtrNumber\":\"REFUNDUTR999\",\"reason\":\"Compliance cancellation\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.complianceStatus").value("REFUNDED"))
                .andExpect(jsonPath("$.refundUtrNumber").value("REFUNDUTR999"));
    }
}
