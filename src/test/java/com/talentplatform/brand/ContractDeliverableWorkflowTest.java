package com.talentplatform.brand;

import com.example.demo.EntertainmentWorldApplication;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.model.BrandProfessionalContract;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.Campaign;
import com.talentplatform.brand.repository.BrandProfessionalContractRepository;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.CampaignRepository;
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
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class ContractDeliverableWorkflowTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private BrandProfileRepository brandRepo;
    @Autowired private CampaignRepository campaignRepo;
    @Autowired private BrandProfessionalContractRepository contractRepo;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void offlineCampaignDisablesDraftSubmitAndOnlineCampaignEnforcesCounts() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).build();
        String sfx = UUID.randomUUID().toString().substring(0, 6);

        UserAccount brandUser = new UserAccount("Brand Owner", "bo-" + sfx + "@syncbrand.test", "secret", UserRole.BRAND);
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser = userRepo.save(brandUser);

        BrandProfile bp = new BrandProfile();
        bp.setAccountEmail(brandUser.getEmail());
        bp.setBrandName("Brand " + sfx);
        bp = brandRepo.save(bp);

        UserAccount infUser = new UserAccount("Creator " + sfx, "inf-" + sfx + "@creator.test", "secret", UserRole.INFLUENCER);
        infUser.setVerificationStatus(VerificationStatus.APPROVED);
        infUser = userRepo.save(infUser);

        MockHttpSession infSession = new MockHttpSession();
        infSession.setAttribute(SessionAuthService.SESSION_USER_ID, infUser.getId());

        // 1. Offline campaign
        Campaign offlineCamp = new Campaign();
        offlineCamp.setBrandId(bp.getId());
        offlineCamp.setTitle("Offline Shoot " + sfx);
        offlineCamp.setExecutionMode("Creator Comes to Location (On-Site Shoot)");
        offlineCamp.setDeliverables("1 Reel, 2 Stories");
        offlineCamp.setStatus("ACTIVE");
        offlineCamp = campaignRepo.save(offlineCamp);

        BrandProfessionalContract offContract = new BrandProfessionalContract();
        offContract.setBrandId(bp.getId());
        offContract.setBrandName(bp.getBrandName());
        offContract.setTalentId(infUser.getId());
        offContract.setProfessionalUserId(infUser.getId());
        offContract.setProfessionalName(infUser.getFullName());
        offContract.setProfessionalEmail(infUser.getEmail());
        offContract.setTitle("Offline Shoot — Collaboration Agreement");
        offContract.setScopeOfWork("Campaign #" + offlineCamp.getId() + " — " + offlineCamp.getTitle());
        offContract.setDeliverables("1 Reel, 2 Stories");
        offContract.setPaymentAmount(BigDecimal.valueOf(15000));
        offContract.setStartDate(LocalDate.now());
        offContract.setEndDate(LocalDate.now().plusDays(10));
        offContract.setStatus("ACTIVE");
        offContract = contractRepo.save(offContract);

        MvcResult offListRes = mvc.perform(get("/api/professional/brand-contracts/" + offContract.getId() + "/deliverables")
                        .session(infSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isOfflineCampaign").value(true))
                .andExpect(jsonPath("$.draftSubmissionDisabled").value(true))
                .andReturn();
        Long offDelivId = objectMapper.readTree(offListRes.getResponse().getContentAsString())
                .get("deliverables").get(0).get("id").asLong();

        mvc.perform(post("/api/professional/brand-contracts/" + offContract.getId() + "/deliverables/" + offDelivId + "/submit")
                        .session(infSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"draftMediaUrl\":\"https://example.org/reel.mp4\"}"))
                .andExpect(status().isBadRequest());

        // 2. Online campaign enforcing 1 reel, 2 stories, 3 photos
        Campaign onlineCamp = new Campaign();
        onlineCamp.setBrandId(bp.getId());
        onlineCamp.setTitle("Online UGC " + sfx);
        onlineCamp.setExecutionMode("Creator Sends Video (Remote / UGC)");
        onlineCamp.setDeliverables("1 Reel, 2 Stories, 3 photos");
        onlineCamp.setStatus("ACTIVE");
        onlineCamp = campaignRepo.save(onlineCamp);

        BrandProfessionalContract onContract = new BrandProfessionalContract();
        onContract.setBrandId(bp.getId());
        onContract.setBrandName(bp.getBrandName());
        onContract.setTalentId(infUser.getId());
        onContract.setProfessionalUserId(infUser.getId());
        onContract.setProfessionalName(infUser.getFullName());
        onContract.setProfessionalEmail(infUser.getEmail());
        onContract.setTitle("Online UGC — Collaboration Agreement");
        onContract.setScopeOfWork("Campaign #" + onlineCamp.getId() + " — " + onlineCamp.getTitle());
        onContract.setDeliverables("1 Reel, 2 Stories, 3 photos");
        onContract.setPaymentAmount(BigDecimal.valueOf(20000));
        onContract.setStartDate(LocalDate.now());
        onContract.setEndDate(LocalDate.now().plusDays(10));
        onContract.setStatus("ACTIVE");
        onContract = contractRepo.save(onContract);

        MvcResult onListRes = mvc.perform(get("/api/professional/brand-contracts/" + onContract.getId() + "/deliverables")
                        .session(infSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isOfflineCampaign").value(false))
                .andExpect(jsonPath("$.deliverables[0].requiredCount").value(1))
                .andExpect(jsonPath("$.deliverables[1].requiredCount").value(2))
                .andExpect(jsonPath("$.deliverables[2].requiredCount").value(3))
                .andReturn();
        JsonNode delivs = objectMapper.readTree(onListRes.getResponse().getContentAsString()).get("deliverables");
        Long storiesId = delivs.get(1).get("id").asLong();
        Long photosId = delivs.get(2).get("id").asLong();

        // Submit 1 of 2 stories -> PARTIAL_UPLOAD
        mvc.perform(post("/api/professional/brand-contracts/" + onContract.getId() + "/deliverables/" + storiesId + "/submit")
                        .session(infSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"draftMediaUrl\":\"https://cdn.test/story1.mp4\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PARTIAL_UPLOAD"))
                .andExpect(jsonPath("$.submittedCount").value(1))
                .andExpect(jsonPath("$.remainingCount").value(1))
                .andExpect(jsonPath("$.allItemsSubmitted").value(false));

        // Submit 2nd story -> IN_REVIEW
        mvc.perform(post("/api/professional/brand-contracts/" + onContract.getId() + "/deliverables/" + storiesId + "/submit")
                        .session(infSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"draftMediaUrl\":\"https://cdn.test/story2.mp4\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"))
                .andExpect(jsonPath("$.submittedCount").value(2))
                .andExpect(jsonPath("$.remainingCount").value(0))
                .andExpect(jsonPath("$.allItemsSubmitted").value(true));

        // Remove 2nd story -> back to PARTIAL_UPLOAD
        mvc.perform(post("/api/professional/brand-contracts/" + onContract.getId() + "/deliverables/" + storiesId + "/remove-item")
                        .session(infSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"index\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PARTIAL_UPLOAD"))
                .andExpect(jsonPath("$.submittedCount").value(1));

        // Submit all 3 photos at once -> IN_REVIEW
        mvc.perform(post("/api/professional/brand-contracts/" + onContract.getId() + "/deliverables/" + photosId + "/submit")
                        .session(infSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"draftMediaUrls\":[\"https://cdn.test/p1.jpg\",\"https://cdn.test/p2.jpg\",\"https://cdn.test/p3.jpg\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_REVIEW"))
                .andExpect(jsonPath("$.submittedCount").value(3))
                .andExpect(jsonPath("$.allItemsSubmitted").value(true));
    }
}
