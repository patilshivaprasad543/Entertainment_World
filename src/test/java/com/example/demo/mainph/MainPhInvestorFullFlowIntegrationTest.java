package com.example.demo.mainph;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.MainProductionHouseService;
import com.example.demo.service.SessionAuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MainPhInvestorFullFlowIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private ProductionHouseRepository phRepo;
    @Autowired private ProductionProjectRepository projectRepo;
    @Autowired private InvestorProfileRepository investorProfileRepo;
    @Autowired private MainProductionHouseService mainPhService;

    private UserAccount adminUser, kycInvestor, pendingInvestor, otherPhUser, castingUser;
    private ProductionHouse mainPh;
    private ProductionProject movie;

    @BeforeEach
    void setUp() {
        adminUser = saveUser("Admin", "adm-flow@ew.test", UserRole.ADMIN);
        mainPh = mainPhService.ensureMainProductionHouse(adminUser);

        movie = new ProductionProject();
        movie.setProductionHouse(mainPh);
        movie.setProjectTitle("Flagship Cinema");
        movie.setGenre("Drama");
        movie.setProjectLanguage("Hindi");
        movie.setTotalEstimatedBudget(new BigDecimal("1000000"));
        movie.setFundingGoal(new BigDecimal("1000000"));
        movie.setOpenForInvestment(true);
        movie.setStatus("ACTIVE");
        movie = projectRepo.save(movie);

        kycInvestor = saveUser("KYC Investor", "inv-kyc@ew.test", UserRole.INVESTOR);
        InvestorProfile ip = new InvestorProfile();
        ip.setUserAccount(kycInvestor);
        ip.setInvestorName("KYC Investor");
        ip.setKycStatus("APPROVED");
        ip.setVerified(true);
        ip.setUpdatedAt(LocalDateTime.now());
        investorProfileRepo.save(ip);

        pendingInvestor = saveUser("Pending Investor", "inv-pend@ew.test", UserRole.INVESTOR);
        InvestorProfile pip = new InvestorProfile();
        pip.setUserAccount(pendingInvestor);
        pip.setInvestorName("Pending Investor");
        pip.setKycStatus("PENDING_REVIEW");
        pip.setVerified(false);
        investorProfileRepo.save(pip);

        otherPhUser = saveUser("Other PH", "other-flow@ew.test", UserRole.PRODUCTION_HOUSE);
        ProductionHouse oph = new ProductionHouse();
        oph.setUserAccount(otherPhUser);
        oph.setCompanyName("Other Studio");
        oph.setCompanyType("Private Limited");
        oph.setRegisteredOfficeAddress("Addr");
        oph.setCity("Mumbai");
        oph.setState("MH");
        oph.setOfficialEmail("other-flow@ew.test");
        oph.setPhoneNumber("9999999999");
        oph.setContactPersonName("Owner");
        oph.setContactPersonDesignation("Producer");
        oph.setContactPersonMobile("9999999999");
        oph.setContactPersonEmail("other-flow@ew.test");
        oph.setVerificationStatus("APPROVED");
        oph.setMainProductionHouse(false);
        phRepo.save(oph);

        castingUser = saveUser("Casting Co", "cast-flow@ew.test", UserRole.CASTING);
    }

    private UserAccount saveUser(String name, String email, UserRole role) {
        UserAccount u = new UserAccount(name, email, "pass1234", role);
        u.setVerificationStatus(VerificationStatus.APPROVED);
        return userRepo.save(u);
    }

    private MockHttpSession sessionFor(UserAccount u) {
        MockHttpSession s = new MockHttpSession();
        s.setAttribute(SessionAuthService.SESSION_USER_ID, u.getId());
        s.setAttribute(SessionAuthService.SESSION_USER_ROLE, u.getRole().name());
        s.setAttribute(SessionAuthService.SESSION_ROLE_PREFIX + u.getRole().name(), u.getId());
        return s;
    }

    @Test
    void wayAFullLifecycleWithStrictGuardsAndExactPayout() throws Exception {
        MockHttpSession adm = sessionFor(adminUser);
        MockHttpSession inv = sessionFor(kycInvestor);

        // Over-cap blocked
        mockMvc.perform(post("/api/investor/main-ph/deals/posted-movie").session(inv)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + movie.getId() + ",\"amount\":2000000,\"message\":\"Too much\"}"))
                .andExpect(status().isConflict());

        // Start Way A deal
        MvcResult createRes = mockMvc.perform(post("/api/investor/main-ph/deals/posted-movie").session(inv)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + movie.getId() + ",\"amount\":100000,\"message\":\"In\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long dealId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // Skipping straight to SHOOTING is blocked
        mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/status").session(adm)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SHOOTING\"}"))
                .andExpect(status().isConflict());

        // Approve -> Negotiation -> Agreement v1 -> Both Approve -> Both Sign
        mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/approve").session(adm)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"approvedAmount\":100000,\"investorPoolPercent\":50}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ADMIN_APPROVED"));

        mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/status").session(adm)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"NEGOTIATION\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/agreements").session(adm)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Agreement v1\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.versionNumber").value(1));

        // Cannot sign before both approve
        mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/agreements/1/sign").session(adm))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/agreements/1/approve").session(adm)).andExpect(status().isOk());
        mockMvc.perform(post("/api/investor/main-ph/deals/" + dealId + "/agreements/1/approve").session(inv)).andExpect(status().isOk());

        mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/agreements/1/sign").session(adm)).andExpect(status().isOk());
        mockMvc.perform(post("/api/investor/main-ph/deals/" + dealId + "/agreements/1/sign").session(inv))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("AGREEMENT_SIGNED"));

        // Signed copy cannot be edited
        mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/agreements").session(adm)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Tamper\"}"))
                .andExpect(status().isConflict());

        // Upload bank proof to private storage
        MockMultipartFile proof = new MockMultipartFile("proofFile", "utr.pdf", "application/pdf", "%PDF-1.4 test".getBytes(StandardCharsets.UTF_8));
        MvcResult payRes = mockMvc.perform(multipart("/api/investor/main-ph/deals/" + dealId + "/payments")
                        .file(proof).param("amount", "100000").param("bankReferenceUtr", "UTR12345").session(inv))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAYMENT_SUBMITTED"))
                .andReturn();
        long payId = objectMapper.readTree(payRes.getResponse().getContentAsString()).get("payments").get(0).get("id").asLong();

        // Other PH & Casting blocked from downloading private proof
        mockMvc.perform(get("/api/main-ph/deals/" + dealId + "/payments/" + payId + "/proof").session(sessionFor(otherPhUser)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/main-ph/deals/" + dealId + "/payments/" + payId + "/proof").session(sessionFor(castingUser)))
                .andExpect(status().isForbidden());

        // Verify payment & advance all production stages
        mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/payments/" + payId + "/verify").session(adm)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"verified\":true}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAYMENT_VERIFIED"));

        for (String step : new String[]{"PRE_PRODUCTION", "SHOOTING", "POST_PRODUCTION", "RELEASED", "STATEMENTS_READY"}) {
            mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/status").session(adm)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + step + "\"}"))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value(step));
        }

        // Add income = 1,500,000 (deductions = 0) -> payout must equal 125,000.00
        mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/ledger").session(adm)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entryType\":\"INCOME\",\"category\":\"THEATRICAL\",\"amount\":1500000}"))
                .andExpect(status().isOk());

        MvcResult payoutRes = mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/payouts").session(adm)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"bankReferenceUtr\":\"PAYOUT-UTR\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PAYOUT_RECORDED"))
                .andExpect(jsonPath("$.payouts[0].payoutAmount").value(125000.0))
                .andReturn();
        long payoutId = objectMapper.readTree(payoutRes.getResponse().getContentAsString()).get("payouts").get(0).get("id").asLong();

        mockMvc.perform(post("/api/investor/main-ph/deals/" + dealId + "/payouts/" + payoutId + "/confirm").session(inv))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAYOUT_CONFIRMED"));

        mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/status").session(adm)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CLOSED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CLOSED"));
    }

    @Test
    void wayBRequirementFirstAndKycAndRoleIsolation() throws Exception {
        // Pending KYC blocked
        mockMvc.perform(post("/api/investor/main-ph/deals/requirement").session(sessionFor(pendingInvestor))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":100000,\"movieType\":\"Feature\"}"))
                .andExpect(status().isForbidden());

        // Other PH & Casting blocked
        mockMvc.perform(get("/api/investor/main-ph/movies").session(sessionFor(otherPhUser))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/investor/main-ph/movies").session(sessionFor(castingUser))).andExpect(status().isForbidden());

        MockHttpSession adm = sessionFor(adminUser);
        MockHttpSession inv = sessionFor(kycInvestor);

        MvcResult reqRes = mockMvc.perform(post("/api/investor/main-ph/deals/requirement").session(inv)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":100000,\"movieType\":\"Feature Film\",\"language\":\"Hindi\",\"budgetMin\":500000,\"budgetMax\":1500000}"))
                .andExpect(status().isCreated()).andReturn();
        long dealId = objectMapper.readTree(reqRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult offerRes = mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/offers").session(adm)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + movie.getId() + ",\"offeredAmount\":100000,\"investorPoolPercent\":50}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("OFFER_SENT")).andReturn();
        long offerId = objectMapper.readTree(offerRes.getResponse().getContentAsString()).get("offers").get(0).get("id").asLong();

        // Ask for changes
        mockMvc.perform(post("/api/investor/main-ph/deals/" + dealId + "/offers/" + offerId + "/respond").session(inv)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"CHANGES_REQUESTED\",\"note\":\"Need revised dates\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CHANGES_REQUESTED"));

        // Accept revised offer
        MvcResult offer2 = mockMvc.perform(post("/api/admin/main-ph/deals/" + dealId + "/offers").session(adm)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":" + movie.getId() + ",\"offeredAmount\":100000,\"investorPoolPercent\":50}"))
                .andExpect(status().isOk()).andReturn();
        long offer2Id = objectMapper.readTree(offer2.getResponse().getContentAsString()).get("offers").get(0).get("id").asLong();

        mockMvc.perform(post("/api/investor/main-ph/deals/" + dealId + "/offers/" + offer2Id + "/respond").session(inv)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"ACCEPT\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ADMIN_APPROVED"));
    }
}
