package com.talentplatform.brand;

import com.example.demo.EntertainmentWorldApplication;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.ChatMessage;
import com.talentplatform.brand.model.ContractDeliverable;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.ContractDeliverableRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class BrandCreatorDisputeIntegrationTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private BrandProfileRepository brandRepo;
    @Autowired private TalentProfileRepository talentRepo;
    @Autowired private ContractDeliverableRepository contractDeliverableRepo;
    @Autowired @Qualifier("brandChatMessageRepository") private com.talentplatform.brand.repository.ChatMessageRepository brandChatRepo;
    @Autowired private ObjectMapper objectMapper;

    private MockHttpSession sessionFor(UserAccount user) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionAuthService.SESSION_USER_ID, user.getId());
        session.setAttribute(SessionAuthService.SESSION_USER_ROLE, user.getRole().name());
        session.setAttribute(SessionAuthService.SESSION_ROLE_PREFIX + user.getRole().name(), user.getId());
        return session;
    }

    @Test
    void fullDisputeFreezeCaseFileMediationAndNotificationSync() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(wac).build();
        long ts = System.nanoTime();

        // 1. Setup Brand, Professional, and Admin users
        String brandEmail = "dispute-brand-" + ts + "@brand.test";
        UserAccount brandUser = new UserAccount("Dispute Brand Owner", brandEmail, "Pass@123", UserRole.BRAND);
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser = userRepo.save(brandUser);

        BrandProfile brand = new BrandProfile();
        brand.setBrandName("Aura Studio");
        brand.setAccountEmail(brandEmail);
        brand.setPlanType(PlanType.BRAND_AGENCY);
        brand.setSubscriptionTier(PlanType.BRAND_AGENCY);
        brand = brandRepo.save(brand);
        long brandId = brand.getId();

        String proEmail = "dispute-pro-" + ts + "@pro.test";
        UserAccount proUser = new UserAccount("Aanya Creator", proEmail, "Pass@123", UserRole.ACTOR);
        proUser.setVerificationStatus(VerificationStatus.APPROVED);
        proUser = userRepo.save(proUser);

        TalentProfile talent = new TalentProfile();
        talent.setFullName("Aanya Creator");
        talent.setAccountEmail(proEmail);
        talent.setCategory("Influencer");
        talent.setBaseRate(new BigDecimal("40000"));
        talent = talentRepo.save(talent);

        UserAccount adminUser = new UserAccount("Platform Mediator", "admin-dsp-" + ts + "@ew.test", "Pass@123", UserRole.ADMIN);
        adminUser.setVerificationStatus(VerificationStatus.APPROVED);
        adminUser = userRepo.save(adminUser);

        MockHttpSession brandSession = sessionFor(brandUser);
        MockHttpSession proSession = sessionFor(proUser);
        MockHttpSession adminSession = sessionFor(adminUser);

        // 2. Create, sign, and countersign contract -> ACTIVE
        MvcResult createRes = mvc.perform(post("/api/v1/brand/" + brandId + "/contracts")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"talentId\":" + talent.getId()
                                + ",\"title\":\"Summer Reel Agreement\",\"templateType\":\"PROMOTIONAL_CAMPAIGN\""
                                + ",\"paymentAmount\":50000,\"deliverables\":\"1 Launch Reel\",\"sendNow\":true"
                                + ",\"startDate\":\"" + LocalDate.now() + "\",\"endDate\":\"" + LocalDate.now().plusDays(14) + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long contractId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/professional/brand-contracts/" + contractId + "/sign")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"signatureType\":\"TYPED\",\"signatureData\":\"Aanya Creator\"}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/brand/" + brandId + "/contracts/" + contractId + "/countersign")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"signerName\":\"Aura Studio\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        // 3. Seed chat log & uploaded video draft before dispute
        ChatMessage chat = new ChatMessage();
        chat.setBrandId(brandId);
        chat.setTalentId(talent.getId());
        chat.setSenderType("BRAND");
        chat.setMessage("Please deliver the 30s vertical reel by Friday.");
        brandChatRepo.save(chat);

        mvc.perform(get("/api/professional/brand-contracts/" + contractId + "/deliverables").session(proSession))
                .andExpect(status().isOk());
        ContractDeliverable deliv = contractDeliverableRepo.findByContractIdOrderByIdAsc(contractId).get(0);

        mvc.perform(post("/api/professional/brand-contracts/" + contractId + "/deliverables/" + deliv.getId() + "/submit")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"draftMediaUrl\":\"https://cdn.example.com/draft1.mp4\",\"captionText\":\"Summer launch\",\"creatorNotes\":\"Cut v1\"}"))
                .andExpect(status().isOk());

        // 4. Professional raises dispute with supporting screenshot
        MockMultipartFile screenshot = new MockMultipartFile(
                "files", "proof.png", "image/png", "fake-png-bytes".getBytes());

        MvcResult dspRes = mvc.perform(multipart("/api/professional/disputes")
                        .file(screenshot)
                        .param("contractId", String.valueOf(contractId))
                        .param("reason", "Payment Hold Issue")
                        .param("description", "Deliverable submitted on time but payout release has stalled.")
                        .session(proSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.frozen").value(true))
                .andExpect(jsonPath("$.immutableCaseFile.locked").value(true))
                .andExpect(jsonPath("$.immutableCaseFile.signedContractTerms.title").value("Summer Reel Agreement"))
                .andExpect(jsonPath("$.immutableCaseFile.messageThreadLogs", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.immutableCaseFile.uploadedVideoDrafts", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$.immutableCaseFile.evidenceFiles", hasSize(1)))
                .andReturn();

        JsonNode dspNode = objectMapper.readTree(dspRes.getResponse().getContentAsString());
        long disputeId = dspNode.get("id").asLong();
        String originalHash = dspNode.get("immutableCaseFile").get("integrityHash").asString();
        assertFalse(originalHash.isBlank());

        // 5. Verify contract cancellation and deliverable approval/payout are FROZEN (409 Conflict)
        mvc.perform(post("/api/v1/brand/" + brandId + "/contracts/" + contractId + "/cancel").session(brandSession))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/v1/brand/" + brandId + "/contracts/" + contractId + "/deliverables/" + deliv.getId() + "/review")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"APPROVE\",\"comment\":\"Attempted approval while frozen\"}"))
                .andExpect(status().isConflict());

        // 6. Verify unread notifications triggered for Brand & Professional and decrement when read
        MvcResult brandNotifsRes = mvc.perform(get("/api/platform/notifications").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount", greaterThanOrEqualTo(1)))
                .andReturn();
        JsonNode brandNotifsJson = objectMapper.readTree(brandNotifsRes.getResponse().getContentAsString());
        long initialBrandUnread = brandNotifsJson.get("unreadCount").asLong();
        long firstBrandNotifId = brandNotifsJson.get("items").get(0).get("id").asLong();

        mvc.perform(post("/api/platform/notifications/" + firstBrandNotifId + "/read").session(brandSession))
                .andExpect(status().isOk());
        mvc.perform(get("/api/platform/notifications/unread-count").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(initialBrandUnread - 1));

        // 7. Admin inspects in Platform Hub, sends mediation message (auto-moves OPEN -> UNDER_REVIEW), then resolves
        mvc.perform(get("/api/admin/disputes?status=OPEN").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + disputeId + ")]").isNotEmpty());

        mvc.perform(post("/api/platform/disputes/" + disputeId + "/messages")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Reviewing both party submissions and draft v1.\",\"targetAudience\":\"BOTH\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNDER_REVIEW"));

        // Pro unread notifications should include OPEN + UNDER_REVIEW/MESSAGE notifications
        mvc.perform(get("/api/platform/notifications/unread-count").session(proSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount", greaterThanOrEqualTo(2)));

        String extDate = LocalDate.now().plusDays(21).toString();
        MvcResult resolvedRes = mvc.perform(post("/api/admin/disputes/" + disputeId + "/resolve")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolutionOutcome\":\"GRANT_DEADLINE_EXTENSION\",\"resolutionNotes\":\"Granted 7-day extension for final cut.\",\"extendedEndDate\":\"" + extDate + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.frozen").value(false))
                .andExpect(jsonPath("$.resolutionOutcome").value("GRANT_DEADLINE_EXTENSION"))
                .andReturn();

        // Immutable Case File hash must remain unchanged after mediation & resolution
        String postResolveHash = objectMapper.readTree(resolvedRes.getResponse().getContentAsString())
                .get("immutableCaseFile").get("integrityHash").asString();
        assertEquals(originalHash, postResolveHash);

        // Contract is now unfrozen and has the extended endDate
        mvc.perform(get("/api/v1/brand/" + brandId + "/contracts").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contracts[0].disputeFrozen").value(false))
                .andExpect(jsonPath("$.contracts[0].endDate").value(extDate));
    }
}
