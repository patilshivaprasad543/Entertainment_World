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
class ProductSeedingShipmentIntegrationTest {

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
    void physicalProductSeedingPrivacyUnlockTrackingAndCountdownFlow() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(wac).build();
        long ts = System.nanoTime();

        // 1. Setup Brand and Creator users
        String brandEmail = "seeding-brand-" + ts + "@brand.test";
        UserAccount brandUser = new UserAccount("Seeding Brand Owner", brandEmail, "Pass@123", UserRole.BRAND);
        brandUser.setVerificationStatus(VerificationStatus.APPROVED);
        brandUser = userRepo.save(brandUser);

        BrandProfile brand = new BrandProfile();
        brand.setBrandName("GlowCo Beauty");
        brand.setAccountEmail(brandEmail);
        brand.setPlanType(PlanType.BRAND_AGENCY);
        brand.setSubscriptionTier(PlanType.BRAND_AGENCY);
        brand = brandRepo.save(brand);
        long brandId = brand.getId();

        String proEmail = "seeding-pro-" + ts + "@pro.test";
        UserAccount proUser = new UserAccount("Meera Creator", proEmail, "Pass@123", UserRole.ACTOR);
        proUser.setVerificationStatus(VerificationStatus.APPROVED);
        proUser = userRepo.save(proUser);

        TalentProfile talent = new TalentProfile();
        talent.setFullName("Meera Creator");
        talent.setAccountEmail(proEmail);
        talent.setCategory("Influencer");
        talent.setCity("Mumbai");
        talent.setBaseRate(new BigDecimal("25000"));
        talent = talentRepo.save(talent);

        MockHttpSession brandSession = sessionFor(brandUser);
        MockHttpSession proSession = sessionFor(proUser);

        // 2. Creator saves shipping address, pin code, and phone
        mvc.perform(put("/api/professional/profile")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Meera Creator\",\"phone\":\"+91-9876543210\","
                                + "\"city\":\"Mumbai\",\"shippingAddress\":\"Flat 402, Sea Breeze, Bandra West\","
                                + "\"shippingPinCode\":\"400050\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shippingAddress").value("Flat 402, Sea Breeze, Bandra West"))
                .andExpect(jsonPath("$.shippingPinCode").value("400050"));

        // 3. Brand creates campaign with productShippingRequired = true
        mvc.perform(post("/api/v1/brand/" + brandId + "/campaigns")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Serum Launch Drop\",\"shootType\":\"Influencer\",\"budgetPerTalent\":25000,"
                                + "\"deliverables\":\"2 Unboxing Reels\",\"productShippingRequired\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productShippingRequired").value(true));

        // 4. Brand sends contract requiring physical shipment -> address remains hidden before signing
        MvcResult createContractRes = mvc.perform(post("/api/v1/brand/" + brandId + "/contracts")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"talentId\":" + talent.getId()
                                + ",\"title\":\"Serum Seeding Contract\",\"templateType\":\"PROMOTIONAL_CAMPAIGN\""
                                + ",\"paymentAmount\":25000,\"deliverables\":\"2 Unboxing Reels\",\"sendNow\":true"
                                + ",\"requiresPhysicalShipment\":true"
                                + ",\"startDate\":\"" + LocalDate.now() + "\",\"endDate\":\"" + LocalDate.now().plusDays(7) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresPhysicalShipment").value(true))
                .andExpect(jsonPath("$.deliverableDeadlinePaused").value(true))
                .andReturn();
        long contractId = objectMapper.readTree(createContractRes.getResponse().getContentAsString()).get("id").asLong();

        // Privacy check BEFORE acceptance: brand sees shipment record with addressUnlocked == false & masked fields
        MvcResult preSignShipments = mvc.perform(get("/api/v1/brand/" + brandId + "/shipments")
                        .session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].contractId").value(contractId))
                .andExpect(jsonPath("$[0].addressUnlocked").value(false))
                .andExpect(jsonPath("$[0].deliverableDeadlinePaused").value(true))
                .andReturn();
        JsonNode preNode = objectMapper.readTree(preSignShipments.getResponse().getContentAsString()).get(0);
        long shipmentId = preNode.get("id").asLong();
        assertTrue(preNode.get("shippingAddress").isNull(), "Address must remain hidden before creator signs");
        assertTrue(preNode.get("pinCode").isNull(), "Pin code must remain hidden before creator signs");
        assertTrue(preNode.get("contactNumber").isNull(), "Phone must remain hidden before creator signs");

        // 5. Creator signs contract -> address securely unlocks in Brand Logistics Tab
        mvc.perform(post("/api/professional/brand-contracts/" + contractId + "/sign")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"signatureType\":\"TYPED\",\"signatureData\":\"Meera Creator\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PROFESSIONAL_SIGNED"));

        mvc.perform(get("/api/v1/brand/" + brandId + "/shipments")
                        .session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].addressUnlocked").value(true))
                .andExpect(jsonPath("$[0].shippingAddress").value("Flat 402, Sea Breeze, Bandra West"))
                .andExpect(jsonPath("$[0].pinCode").value("400050"))
                .andExpect(jsonPath("$[0].contactNumber").value("+91-9876543210"));

        // 6. Brand logs Product SKU, Courier, Tracking ID/URL and transitions: PENDING_DISPATCH -> SHIPPED -> OUT_FOR_DELIVERY -> DELIVERED
        mvc.perform(put("/api/v1/brand/" + brandId + "/shipments/" + shipmentId)
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productNameSku\":\"Vitamin C Glow Kit (SKU-VC01)\",\"courierPartner\":\"Delhivery\","
                                + "\"trackingId\":\"DLV-99887766\",\"trackingUrl\":\"https://delhivery.com/track/DLV-99887766\","
                                + "\"status\":\"SHIPPED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHIPPED"))
                .andExpect(jsonPath("$.deliverableDeadlinePaused").value(true));

        mvc.perform(put("/api/v1/brand/" + brandId + "/shipments/" + shipmentId)
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OUT_FOR_DELIVERY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OUT_FOR_DELIVERY"))
                .andExpect(jsonPath("$.deliverableDeadlinePaused").value(true));

        mvc.perform(put("/api/v1/brand/" + brandId + "/shipments/" + shipmentId)
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DELIVERED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.deliverableDeadlinePaused").value(true));

        // 7. Creator sees delivered package awaiting confirmation and clicks Confirm Product Received
        mvc.perform(get("/api/professional/shipments")
                        .session(proSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(shipmentId))
                .andExpect(jsonPath("$[0].status").value("DELIVERED"))
                .andExpect(jsonPath("$[0].deliverableDeadlinePaused").value(true));

        mvc.perform(post("/api/professional/shipments/" + shipmentId + "/confirm-received")
                        .session(proSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deliverableDeadlinePaused").value(false))
                .andExpect(jsonPath("$.confirmedReceivedAt").isNotEmpty())
                .andExpect(jsonPath("$.countdownStartedAt").isNotEmpty())
                .andExpect(jsonPath("$.countdownTargetAt").isNotEmpty());

        // Verify Creator and Brand both received unread notifications
        mvc.perform(get("/api/platform/notifications/unread-count").session(proSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(greaterThanOrEqualTo(1)));
        mvc.perform(get("/api/platform/notifications/unread-count").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(greaterThanOrEqualTo(1)));

        // 8. Invitation flow: requiresPhysicalShipment hides address until Creator responds ACCEPTED
        MvcResult invRes = mvc.perform(post("/api/v1/brand/" + brandId + "/requests")
                        .session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"talentId\":" + talent.getId()
                                + ",\"message\":\"Seeding invitation\",\"requiresPhysicalShipment\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requiresPhysicalShipment").value(true))
                .andReturn();
        long reqId = objectMapper.readTree(invRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult beforeAccept = mvc.perform(get("/api/v1/brand/" + brandId + "/shipments").session(brandSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andReturn();
        JsonNode invShipmentPre = null;
        for (JsonNode n : objectMapper.readTree(beforeAccept.getResponse().getContentAsString())) {
            if (!n.get("invitationId").isNull() && n.get("invitationId").asLong() == reqId) {
                invShipmentPre = n;
            }
        }
        assertNotNull(invShipmentPre);
        assertFalse(invShipmentPre.get("addressUnlocked").asBoolean());
        assertTrue(invShipmentPre.get("shippingAddress").isNull());

        mvc.perform(post("/api/professional/brand-invitations/" + reqId + "/respond")
                        .session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACCEPTED\"}"))
                .andExpect(status().isOk());

        MvcResult afterAccept = mvc.perform(get("/api/v1/brand/" + brandId + "/shipments").session(brandSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode invShipmentPost = null;
        for (JsonNode n : objectMapper.readTree(afterAccept.getResponse().getContentAsString())) {
            if (!n.get("invitationId").isNull() && n.get("invitationId").asLong() == reqId) {
                invShipmentPost = n;
            }
        }
        assertNotNull(invShipmentPost);
        assertTrue(invShipmentPost.get("addressUnlocked").asBoolean());
        assertEquals("Flat 402, Sea Breeze, Bandra West", invShipmentPost.get("shippingAddress").asString());
        assertEquals("400050", invShipmentPost.get("pinCode").asString());
        assertEquals("+91-9876543210", invShipmentPost.get("contactNumber").asString());
    }
}
