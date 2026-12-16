package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.CastingCompanyRepository;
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
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class PromotionExpiryVideoDeleteIntegrationTest {

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private CastingCompanyRepository castingCompanyRepository;
    @Autowired private BrandProfileRepository brandProfileRepository;
    @Autowired private InfluencerPromotionRequestRepository moviePromoRepo;
    @Autowired private BrandPromotionRequestRepository brandPromoRepo;
    @Autowired private PasswordService passwordService;

    private UserAccount createProfessional(String suffix) {
        UserAccount pro = new UserAccount(
                "Expiry Pro " + suffix,
                "expiry.pro." + suffix + "@example.com",
                "Secret123!",
                UserRole.ACTOR
        );
        pro.setPhone("9800001122");
        pro.setVerificationStatus(VerificationStatus.APPROVED);
        return userAccountRepository.save(pro);
    }

    private MockHttpSession loginProSession(MockMvc mockMvc, UserAccount pro) throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/actors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + pro.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) loginRes.getRequest().getSession(false);
    }

    @Test
    void moviePromotionVideoDeletionAllowedOnlyWhenContractExpiryReached() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        UserAccount pro = createProfessional(suffix);

        CastingCompany company = new CastingCompany();
        company.setRepresentativeName("Rep " + suffix);
        company.setOrganizationType("Production House");
        company.setCompanyName("Expiry Studios " + suffix);
        company.setCompanyLogoPath("/uploads/logos/test.png");
        company.setCompanyEmail("studio.exp." + suffix + "@example.com");
        company.setContactNumber("+91 9800001122");
        company.setPasswordHash(passwordService.hash("Secret123!"));
        company.setCompanyAddress("Indiranagar");
        company.setCity("Bengaluru");
        company.setState("Karnataka");
        company.setCountry("India");
        company.setCompanyDescription("Cinema studio");
        company.setAccountStatus("Approved");
        company.setVerifiedBadge(true);
        company = castingCompanyRepository.save(company);

        // 1. Active contract (expiry in future) -> delete must be blocked (403)
        InfluencerPromotionRequest activeReq = new InfluencerPromotionRequest();
        activeReq.setRequestCode("IPR-ACT-" + suffix);
        activeReq.setCastingCompanyId(company.getId());
        activeReq.setInfluencerId(pro.getId());
        activeReq.setMovieTitle("Future Expiry Movie");
        activeReq.setDeliverables("Instagram Reel");
        activeReq.setOfferAmount(new BigDecimal("10000"));
        activeReq.setStatus("APPROVED_LIVE");
        activeReq.setDraftUrl("https://cdn.example.com/draft-active.mp4");
        activeReq.setLivePostUrl("https://instagram.com/reel/active");
        activeReq.setContractExpiryDate(LocalDate.now().plusDays(5));
        activeReq.setCreatedAt(LocalDateTime.now());
        activeReq.setUpdatedAt(LocalDateTime.now());
        activeReq = moviePromoRepo.save(activeReq);

        // 2. Expired contract (expiry today) -> delete must succeed (200)
        InfluencerPromotionRequest expiredReq = new InfluencerPromotionRequest();
        expiredReq.setRequestCode("IPR-EXP-" + suffix);
        expiredReq.setCastingCompanyId(company.getId());
        expiredReq.setInfluencerId(pro.getId());
        expiredReq.setMovieTitle("Expired Contract Movie");
        expiredReq.setDeliverables("YouTube Short");
        expiredReq.setOfferAmount(new BigDecimal("12000"));
        expiredReq.setStatus("COMPLETED");
        expiredReq.setDraftUrl("https://cdn.example.com/draft-expired.mp4");
        expiredReq.setLivePostUrl("https://youtube.com/shorts/expired");
        expiredReq.setContractExpiryDate(LocalDate.now());
        expiredReq.setCreatedAt(LocalDateTime.now());
        expiredReq.setUpdatedAt(LocalDateTime.now());
        expiredReq = moviePromoRepo.save(expiredReq);

        MockHttpSession session = loginProSession(mockMvc, pro);

        // Verify list flags
        MvcResult listRes = mockMvc.perform(get("/api/professional/movie-promotions").session(session))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode list = objectMapper.readTree(listRes.getResponse().getContentAsString());
        assertEquals(2, list.size());

        // Active request cannot delete
        mockMvc.perform(delete("/api/professional/movie-promotions/" + activeReq.getId() + "/video").session(session))
                .andExpect(status().isForbidden());

        // Expired request can delete
        MvcResult delRes = mockMvc.perform(delete("/api/professional/movie-promotions/" + expiredReq.getId() + "/video").session(session))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode delJson = objectMapper.readTree(delRes.getResponse().getContentAsString());
        assertEquals("", delJson.get("draftUrl").asText());
        assertEquals("", delJson.get("livePostUrl").asText());
        assertTrue(delJson.get("contractExpired").asBoolean());
        assertFalse(delJson.get("canDeleteVideo").asBoolean());
    }

    @Test
    void companyBrandPromotionVideoDeletionAllowedOnlyWhenContractExpiryReached() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 6);
        UserAccount pro = createProfessional("bp" + suffix);

        BrandProfile brand = new BrandProfile();
        brand.setBrandName("Expiry Brand " + suffix);
        brand.setAccountEmail("brand.exp." + suffix + "@example.com");
        brand = brandProfileRepository.save(brand);

        // 1. Active contract (expiry in future) -> delete must be blocked (403)
        BrandPromotionRequest activeReq = new BrandPromotionRequest();
        activeReq.setRequestCode("BPR-ACT-" + suffix);
        activeReq.setBrandId(brand.getId());
        activeReq.setInfluencerId(pro.getId());
        activeReq.setCampaignTitle("Active Brand Campaign");
        activeReq.setDeliverables("Instagram Reel");
        activeReq.setOfferAmount(new BigDecimal("8000"));
        activeReq.setStatus("APPROVED_LIVE");
        activeReq.setDraftUrl("https://cdn.example.com/brand-active.mp4");
        activeReq.setLivePostUrl("https://instagram.com/reel/brand-active");
        activeReq.setContractExpiryDate(LocalDate.now().plusDays(10));
        activeReq.setCreatedAt(LocalDateTime.now());
        activeReq.setUpdatedAt(LocalDateTime.now());
        activeReq = brandPromoRepo.save(activeReq);

        // 2. Expired contract (expiry yesterday) -> delete must succeed (200)
        BrandPromotionRequest expiredReq = new BrandPromotionRequest();
        expiredReq.setRequestCode("BPR-EXP-" + suffix);
        expiredReq.setBrandId(brand.getId());
        expiredReq.setInfluencerId(pro.getId());
        expiredReq.setCampaignTitle("Expired Brand Campaign");
        expiredReq.setDeliverables("Sponsored Reel");
        expiredReq.setOfferAmount(new BigDecimal("15000"));
        expiredReq.setStatus("COMPLETED");
        expiredReq.setDraftUrl("https://cdn.example.com/brand-expired.mp4");
        expiredReq.setLivePostUrl("https://instagram.com/reel/brand-expired");
        expiredReq.setContractExpiryDate(LocalDate.now().minusDays(1));
        expiredReq.setCreatedAt(LocalDateTime.now());
        expiredReq.setUpdatedAt(LocalDateTime.now());
        expiredReq = brandPromoRepo.save(expiredReq);

        MockHttpSession session = loginProSession(mockMvc, pro);

        // Active request cannot delete
        mockMvc.perform(delete("/api/professional/brand-promotions/" + activeReq.getId() + "/video").session(session))
                .andExpect(status().isForbidden());

        // Expired request can delete
        MvcResult delRes = mockMvc.perform(delete("/api/professional/brand-promotions/" + expiredReq.getId() + "/video").session(session))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode delJson = objectMapper.readTree(delRes.getResponse().getContentAsString());
        assertEquals("", delJson.get("draftUrl").asText());
        assertEquals("", delJson.get("livePostUrl").asText());
        assertTrue(delJson.get("contractExpired").asBoolean());
        assertFalse(delJson.get("canDeleteVideo").asBoolean());
    }
}
