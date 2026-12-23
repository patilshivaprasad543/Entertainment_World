package com.talentplatform.brand;

import com.example.demo.EntertainmentWorldApplication;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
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

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class WorkspaceRbacAndWorkflowTest {

    @Autowired
    private WebApplicationContext wac;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private BrandProfileRepository brandProfileRepository;

    private MockHttpSession signInBrand(MockMvc mvc, String email, String password) throws Exception {
        MvcResult res = mvc.perform(post("/api/v1/brand/auth/sign-in")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    private String inviteAndAccept(MockMvc mvc, MockHttpSession adminSession, long brandId,
                                   String email, String name, String role) throws Exception {
        String inviteJson = mvc.perform(post("/api/v1/brand/" + brandId + "/team-invites")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"fullName\":\"" + name + "\",\"role\":\"" + role + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.member.role").value(role))
                .andReturn().getResponse().getContentAsString();

        String marker = "\"inviteToken\":\"";
        int idx = inviteJson.indexOf(marker);
        int end = inviteJson.indexOf("\"", idx + marker.length());
        return inviteJson.substring(idx + marker.length(), end);
    }

    @Test
    void rbacMatrixInvitesMaxTwoAdminsAndCampaignStateMachine() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(wac).build();

        String ownerEmail = "rbac-owner-" + System.nanoTime() + "@brand.test";
        UserAccount owner = new UserAccount("Workspace Owner", ownerEmail, "Pass@123", UserRole.BRAND);
        owner.setVerificationStatus(VerificationStatus.APPROVED);
        userAccountRepository.save(owner);

        BrandProfile brand = new BrandProfile();
        brand.setBrandName("RBAC Test Brand");
        brand.setAccountEmail(ownerEmail);
        brand.setPlanType(PlanType.BRAND_AGENCY);
        brand.setSubscriptionTier(PlanType.BRAND_AGENCY);
        brand = brandProfileRepository.save(brand);
        long brandId = brand.getId();

        MockHttpSession adminSession = signInBrand(mvc, ownerEmail, "Pass@123");

        // Owner resolves as ADMIN
        mvc.perform(get("/api/v1/brand/me").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.brandId").value(brandId))
                .andExpect(jsonPath("$.workspaceRole").value("ADMIN"));

        // Max 2 Admin seats guardrail: 2nd Admin succeeds, 3rd fails with 409 Conflict
        String admin2Token = inviteAndAccept(mvc, adminSession, brandId, "admin2-" + System.nanoTime() + "@brand.test", "Second Admin", "ADMIN");
        mvc.perform(post("/api/v1/brand/" + brandId + "/team-invites")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin3-" + System.nanoTime() + "@brand.test\",\"fullName\":\"Third Admin\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isConflict());

        // Invite Editor, Approver, Viewer
        String editorToken = inviteAndAccept(mvc, adminSession, brandId, "editor-" + System.nanoTime() + "@brand.test", "Editor User", "EDITOR");
        String approverToken = inviteAndAccept(mvc, adminSession, brandId, "approver-" + System.nanoTime() + "@brand.test", "Approver User", "APPROVER");
        String viewerToken = inviteAndAccept(mvc, adminSession, brandId, "viewer-" + System.nanoTime() + "@brand.test", "Viewer User", "VIEWER");

        // Accept invites -> establish role-scoped sessions
        MockHttpSession editorSession = (MockHttpSession) mvc.perform(post("/api/v1/brand/invites/" + editorToken + "/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Editor User\",\"password\":\"Pass@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workspaceRole").value("EDITOR"))
                .andReturn().getRequest().getSession(false);

        MockHttpSession approverSession = (MockHttpSession) mvc.perform(post("/api/v1/brand/invites/" + approverToken + "/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Approver User\",\"password\":\"Pass@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workspaceRole").value("APPROVER"))
                .andReturn().getRequest().getSession(false);

        MockHttpSession viewerSession = (MockHttpSession) mvc.perform(post("/api/v1/brand/invites/" + viewerToken + "/accept")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Viewer User\",\"password\":\"Pass@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.workspaceRole").value("VIEWER"))
                .andReturn().getRequest().getSession(false);

        // Non-Admins can view team roster (read-only) but are strictly blocked (403) from modifying Team or Subscription
        mvc.perform(get("/api/v1/brand/" + brandId + "/team-members").session(editorSession)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/brand/" + brandId + "/team-members").session(approverSession)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/brand/" + brandId + "/team-members").session(viewerSession)).andExpect(status().isOk());
        mvc.perform(post("/api/v1/brand/" + brandId + "/team-members").session(editorSession)
                .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"x@test.com\",\"role\":\"EDITOR\"}")).andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/brand/" + brandId + "/subscription").session(editorSession)
                .contentType(MediaType.APPLICATION_JSON).content("{\"planType\":\"PRO\"}")).andExpect(status().isForbidden());

        // Viewer is read-only: can GET campaigns, blocked (403) from invoices and creating campaigns
        mvc.perform(get("/api/v1/brand/" + brandId + "/campaigns").session(viewerSession)).andExpect(status().isOk());
        mvc.perform(get("/api/v1/brand/" + brandId + "/invoices").session(viewerSession)).andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/brand/" + brandId + "/campaigns").session(viewerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Blocked Viewer Campaign\"}"))
                .andExpect(status().isForbidden());

        // 1. Editor creates Draft campaign
        String campJson = mvc.perform(post("/api/v1/brand/" + brandId + "/campaigns").session(editorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Summer Creator Launch\",\"shootCity\":\"Mumbai\",\"budgetPerTalent\":5000,\"status\":\"DRAFT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andReturn().getResponse().getContentAsString();
        String idMarker = "\"id\":";
        int idStart = campJson.indexOf(idMarker) + idMarker.length();
        int idEnd = campJson.indexOf(",", idStart);
        long campaignId = Long.parseLong(campJson.substring(idStart, idEnd).trim());

        // Editor cannot approve or publish (403)
        mvc.perform(post("/api/v1/brand/" + brandId + "/campaigns/" + campaignId + "/publish").session(editorSession))
                .andExpect(status().isForbidden());

        // 2. Editor submits Draft -> IN_REVIEW
        mvc.perform(post("/api/v1/brand/" + brandId + "/campaigns/" + campaignId + "/submit-review").session(editorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"));

        // 3. Approver requests changes -> CHANGES_REQUESTED
        mvc.perform(post("/api/v1/brand/" + brandId + "/campaigns/" + campaignId + "/request-changes").session(approverSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"notes\":\"Add deliverables timeline\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHANGES_REQUESTED"));

        // Editor re-submits -> IN_REVIEW
        mvc.perform(post("/api/v1/brand/" + brandId + "/campaigns/" + campaignId + "/submit-review").session(editorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"));

        // 4. Approver approves -> APPROVED (but Approver cannot publish live -> 403)
        mvc.perform(post("/api/v1/brand/" + brandId + "/campaigns/" + campaignId + "/approve").session(approverSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        mvc.perform(post("/api/v1/brand/" + brandId + "/campaigns/" + campaignId + "/publish").session(approverSession))
                .andExpect(status().isForbidden());

        // 5. Admin publishes -> LIVE
        mvc.perform(post("/api/v1/brand/" + brandId + "/campaigns/" + campaignId + "/publish").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LIVE"));

        // 6. Admin releases payout -> COMPLETED_PAID
        mvc.perform(post("/api/v1/brand/" + brandId + "/campaigns/" + campaignId + "/release-payout").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED_PAID"));

        // Audit logs recorded the key lifecycle actions
        mvc.perform(get("/api/v1/brand/" + brandId + "/audit-logs").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].action", hasItems(
                        "TEAMMATE_INVITED", "MEMBER_JOINED", "BRIEF_CREATED",
                        "SUBMITTED_FOR_REVIEW", "CHANGES_REQUESTED",
                        "CAMPAIGN_APPROVED", "CAMPAIGN_PUBLISHED", "PAYOUT_RELEASED"
                )));
    }
}
