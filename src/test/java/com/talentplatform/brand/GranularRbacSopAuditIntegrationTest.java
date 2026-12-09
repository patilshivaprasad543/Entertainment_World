package com.talentplatform.brand;

import com.example.demo.EntertainmentWorldApplication;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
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

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class GranularRbacSopAuditIntegrationTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private BrandProfileRepository brandRepo;
    @Autowired private TalentProfileRepository talentRepo;
    @Autowired private ObjectMapper objectMapper;

    private MockHttpSession sessionFor(UserAccount user) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionAuthService.SESSION_USER_ID, user.getId());
        session.setAttribute(SessionAuthService.SESSION_USER_ROLE, user.getRole().name());
        session.setAttribute(SessionAuthService.SESSION_ROLE_PREFIX + user.getRole().name(), user.getId());
        return session;
    }

    @Test
    void granularRbacSopGuardrailsInviteLifecycleAndAuditExport() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(wac).build();
        long ts = System.nanoTime();

        // 1. Setup Brand Owner (Admin) + Creator
        String ownerEmail = "rbac-owner-" + ts + "@brand.test";
        UserAccount ownerUser = new UserAccount("Workspace Owner", ownerEmail, "Pass@123", UserRole.BRAND);
        ownerUser.setVerificationStatus(VerificationStatus.APPROVED);
        ownerUser = userRepo.save(ownerUser);

        BrandProfile brand = new BrandProfile();
        brand.setBrandName("Apex Agency");
        brand.setAccountEmail(ownerEmail);
        brand.setPlanType(PlanType.BRAND_AGENCY);
        brand.setSubscriptionTier(PlanType.BRAND_AGENCY);
        brand = brandRepo.save(brand);
        long brandId = brand.getId();

        String creatorEmail = "rbac-creator-" + ts + "@pro.test";
        UserAccount creatorUser = new UserAccount("Riya Creator", creatorEmail, "Pass@123", UserRole.ACTOR);
        creatorUser.setVerificationStatus(VerificationStatus.APPROVED);
        creatorUser = userRepo.save(creatorUser);

        TalentProfile talent = new TalentProfile();
        talent.setFullName("Riya Creator");
        talent.setAccountEmail(creatorEmail);
        talent.setCategory("Influencer");
        talent.setBaseRate(new BigDecimal("30000"));
        talent = talentRepo.save(talent);

        MockHttpSession ownerSession = sessionFor(ownerUser);

        // Ensure owner seat is provisioned via /me
        mvc.perform(get("/api/v1/brand/me").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workspaceRole").value("ADMIN"))
                .andExpect(jsonPath("$.permissions.BILLING_GST.approve").value(true));

        // 2. Create two campaigns to test Campaign-Level Scoping
        MvcResult c1Res = mvc.perform(post("/api/v1/brand/" + brandId + "/campaigns")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Assigned Campaign Alpha\",\"budgetPerTalent\":30000}"))
                .andExpect(status().isOk())
                .andReturn();
        long camp1Id = objectMapper.readTree(c1Res.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/v1/brand/" + brandId + "/campaigns")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Restricted Campaign Beta\",\"budgetPerTalent\":40000}"))
                .andExpect(status().isOk());

        // 3. Invite Campaign Manager scoped ONLY to Assigned Campaign Alpha + custom permissions + future expiry
        String cmEmail = "cm-" + ts + "@brand.test";
        MvcResult invRes = mvc.perform(post("/api/v1/brand/" + brandId + "/team-invites")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + cmEmail + "\",\"fullName\":\"Aarav CM\",\"role\":\"CAMPAIGN_MANAGER\","
                                + "\"campaignScope\":\"ASSIGNED\",\"assignedCampaignIds\":\"" + camp1Id + "\","
                                + "\"accessExpiresAt\":\"" + LocalDate.now().plusDays(14) + "\","
                                + "\"permissions\":{\"CAMPAIGN_POST\":{\"view\":true,\"edit\":true,\"approve\":false},"
                                + "\"BILLING_GST\":{\"view\":false,\"edit\":false,\"approve\":false}}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.member.campaignScope").value("ASSIGNED"))
                .andExpect(jsonPath("$.member.assignedCampaignIds").value(String.valueOf(camp1Id)))
                .andReturn();
        JsonNode invJson = objectMapper.readTree(invRes.getResponse().getContentAsString());
        long cmMemberId = invJson.get("member").get("id").asLong();
        String inviteUrl = invJson.get("inviteUrl").asString();
        String inviteToken = inviteUrl.substring(inviteUrl.indexOf("inviteToken=") + "inviteToken=".length());

        // Invite another temporary collaborator & test Resend + Cancel Invite lifecycle
        String tempEmail = "temp-" + ts + "@brand.test";
        MvcResult tempInvRes = mvc.perform(post("/api/v1/brand/" + brandId + "/team-invites")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + tempEmail + "\",\"fullName\":\"Temp Client\",\"role\":\"VIEWER\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        long tempMemberId = objectMapper.readTree(tempInvRes.getResponse().getContentAsString()).get("member").get("id").asLong();

        mvc.perform(get("/api/v1/brand/" + brandId + "/team-summary").session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seatsUsed").value(3))
                .andExpect(jsonPath("$.pendingInvites").value(2));

        mvc.perform(post("/api/v1/brand/" + brandId + "/team-invites/" + tempMemberId + "/resend")
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inviteUrl").value(containsString("inviteToken=")));

        mvc.perform(delete("/api/v1/brand/" + brandId + "/team-invites/" + tempMemberId + "/cancel")
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cancelled").value(true));

        // 4. Last Owner/Admin guardrail: cannot downgrade or revoke owner seat
        MvcResult summaryAfterCancel = mvc.perform(get("/api/v1/brand/" + brandId + "/team-summary").session(ownerSession))
                .andExpect(status().isOk())
                .andReturn();
        long ownerSeatId = -1;
        for (JsonNode m : objectMapper.readTree(summaryAfterCancel.getResponse().getContentAsString()).get("members")) {
            if (ownerEmail.equalsIgnoreCase(m.get("email").asString())) {
                ownerSeatId = m.get("id").asLong();
            }
        }
        assertTrue(ownerSeatId > 0);
        mvc.perform(patch("/api/v1/brand/" + brandId + "/team-members/" + ownerSeatId + "/role")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"VIEWER\"}"))
                .andExpect(status().isConflict());
        mvc.perform(delete("/api/v1/brand/" + brandId + "/team-members/" + ownerSeatId)
                        .session(ownerSession))
                .andExpect(status().isConflict());

        // 5. Campaign Manager accepts invite -> sees ONLY Assigned Campaign Alpha
        mvc.perform(post("/api/v1/brand/invites/" + inviteToken + "/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Aarav CM\",\"password\":\"Secret@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workspaceRole").value("CAMPAIGN_MANAGER"));

        UserAccount cmUser = userRepo.findByEmailAndRole(cmEmail, UserRole.BRAND).orElseThrow();
        MockHttpSession cmSession = sessionFor(cmUser);

        mvc.perform(get("/api/v1/brand/" + brandId + "/campaigns").session(cmSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(camp1Id));

        // 6. Configure SOP Rules: Financial threshold ₹25,000 + 2-Step Content Sign-Off + Pinned Checklist
        mvc.perform(put("/api/v1/brand/" + brandId + "/sop-rules")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requireFinancialApproval\":true,\"financialApprovalThresholdInr\":25000,"
                                + "\"requireTwoStepContentSignOff\":true,"
                                + "\"pinnedSopChecklist\":\"Verify #ad ASCI disclosure and GSTIN before payout\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requireFinancialApproval").value(true))
                .andExpect(jsonPath("$.requireTwoStepContentSignOff").value(true));

        // Financial Guardrail: CM tries to send ₹50,000 contract (> ₹25,000) -> blocked (409 Conflict)
        mvc.perform(post("/api/v1/brand/" + brandId + "/contracts")
                        .session(cmSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"talentId\":" + talent.getId()
                                + ",\"title\":\"High-Value Contract\",\"templateType\":\"PROMOTIONAL_CAMPAIGN\""
                                + ",\"paymentAmount\":50000,\"deliverables\":\"1 Launch Reel\",\"sendNow\":true"
                                + ",\"startDate\":\"" + LocalDate.now() + "\",\"endDate\":\"" + LocalDate.now().plusDays(7) + "\"}"))
                .andExpect(status().isConflict());

        // Owner/Admin CAN create & send ₹50,000 contract
        MvcResult contractRes = mvc.perform(post("/api/v1/brand/" + brandId + "/contracts")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"talentId\":" + talent.getId()
                                + ",\"title\":\"High-Value Contract\",\"templateType\":\"PROMOTIONAL_CAMPAIGN\""
                                + ",\"paymentAmount\":50000,\"deliverables\":\"1 Launch Reel\",\"sendNow\":true"
                                + ",\"startDate\":\"" + LocalDate.now() + "\",\"endDate\":\"" + LocalDate.now().plusDays(7) + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        long contractId = objectMapper.readTree(contractRes.getResponse().getContentAsString()).get("id").asLong();

        // Creator submits deliverable draft
        MvcResult delivsRes = mvc.perform(get("/api/v1/brand/" + brandId + "/contracts/" + contractId + "/deliverables")
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andReturn();
        long delivId = objectMapper.readTree(delivsRes.getResponse().getContentAsString()).get("deliverables").get(0).get("id").asLong();

        MockHttpSession creatorSession = sessionFor(creatorUser);
        mvc.perform(post("/api/professional/brand-contracts/" + contractId + "/deliverables/" + delivId + "/submit")
                        .session(creatorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"draftMediaUrl\":\"https://example.com/reel.mp4\",\"captionText\":\"#ad\"}"))
                .andExpect(status().isOk());

        // 2-Step Content Sign-Off: CM approves Step 1 -> STEP_1_APPROVED; CM cannot do Step 2 -> 409; Admin completes Step 2 -> APPROVED
        mvc.perform(post("/api/v1/brand/" + brandId + "/contracts/" + contractId + "/deliverables/" + delivId + "/review")
                        .session(cmSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"APPROVE\",\"comment\":\"Looks great!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliverables[0].status").value("STEP_1_APPROVED"));

        mvc.perform(post("/api/v1/brand/" + brandId + "/contracts/" + contractId + "/deliverables/" + delivId + "/review")
                        .session(cmSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"APPROVE\"}"))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/v1/brand/" + brandId + "/contracts/" + contractId + "/deliverables/" + delivId + "/review")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"APPROVE\",\"comment\":\"Final Admin sign-off\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliverables[0].status").value("APPROVED"));

        // 7. Temporary Access Expiry blocks access
        mvc.perform(put("/api/v1/brand/" + brandId + "/team-members/" + cmMemberId + "/permissions")
                        .session(ownerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accessExpiresAt\":\"" + LocalDate.now().minusDays(1) + "\"}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/brand/" + brandId + "/campaigns").session(cmSession))
                .andExpect(status().isForbidden());

        // 8. Audit Trail Filters & CSV Export
        mvc.perform(get("/api/v1/brand/" + brandId + "/audit-logs?action=SOP_RULE_CHANGED")
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].action").value("SOP_RULE_CHANGED"));

        MvcResult csvRes = mvc.perform(get("/api/v1/brand/" + brandId + "/audit-logs/export")
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andReturn();
        String csv = csvRes.getResponse().getContentAsString();
        assertTrue(csv.startsWith("Timestamp,Action,ActorEmail,ActorRole,EntityType,EntityId,Details"));
        assertTrue(csv.contains("TEAMMATE_INVITED"));
        assertTrue(csv.contains("SOP_RULE_CHANGED"));
    }
}
