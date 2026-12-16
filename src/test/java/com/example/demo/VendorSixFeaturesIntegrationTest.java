package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class VendorSixFeaturesIntegrationTest {

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private EmailOtpVerificationRepository emailOtpVerificationRepository;

    private final ObjectMapper mapper = new ObjectMapper();

    private MockMvc mockMvc() {
        return MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
    }

    private void markOtpVerified(String email, UserRole role) {
        EmailOtpVerification otp = new EmailOtpVerification();
        otp.setEmail(email.toLowerCase());
        otp.setRole(role);
        otp.setOtpHash("test-hash");
        otp.setExpiresAt(LocalDateTime.now().plusMinutes(5));
        otp.setResendAvailableAt(LocalDateTime.now().plusSeconds(60));
        otp.setVerified(true);
        otp.setVerifiedAt(LocalDateTime.now());
        otp.setCreatedAt(LocalDateTime.now());
        emailOtpVerificationRepository.save(otp);
    }

    private MockHttpSession registerAndLoginVendor(MockMvc mvc, String email) throws Exception {
        markOtpVerified(email, UserRole.VENDOR);
        MockMultipartFile docFile = new MockMultipartFile(
                "documentFile", "license.pdf", "application/pdf", "%PDF-1.4\n%%EOF".getBytes(StandardCharsets.UTF_8));
        mvc.perform(multipart("/api/auth/vendors/register")
                        .file(docFile)
                        .param("fullName", "Six Features Vendor")
                        .param("email", email)
                        .param("password", "Pass@1234")
                        .param("organizationName", "Royal Multi Studio")
                        .param("documentType", "Business License")
                        .param("documentNumber", "LIC-" + UUID.randomUUID().toString().substring(0, 8))
                        .param("city", "Hyderabad")
                        .param("area", "Madhapur")
                        .param("address", "Plot 42")
                        .param("aboutUs", "All-in-one vendor")
                        .param("acceptedTerms", "true")
                        .param("acceptedPrivacyPolicy", "true"))
                .andExpect(status().isCreated());

        UserAccount u = userAccountRepository.findByEmailAndRole(email, UserRole.VENDOR).orElseThrow();
        u.setVerificationStatus(VerificationStatus.APPROVED);
        userAccountRepository.save(u);

        MvcResult loginRes = mvc.perform(post("/api/auth/vendors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", "Pass@1234"))))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) loginRes.getRequest().getSession(false);
    }

    private MockHttpSession createAndLoginOrganizer(MockMvc mvc, String email, String encodedPass) throws Exception {
        UserAccount acc = new UserAccount("Organizer Pro", email, encodedPass, UserRole.EVENT_MANAGEMENT);
        acc.setVerificationStatus(VerificationStatus.APPROVED);
        acc.setEmailVerified(true);
        userAccountRepository.save(acc);

        MvcResult res = mvc.perform(post("/api/auth/events/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", "Pass@1234"))))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    @Test
    void allSixVendorFeaturesAndCompleteBookingLifecycleWorkEndToEnd() throws Exception {
        MockMvc mvc = mockMvc();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String vEmail = "vendor.six." + suffix + "@example.com";
        MockHttpSession vendorSession = registerAndLoginVendor(mvc, vEmail);
        UserAccount vendorAcc = userAccountRepository.findByEmailAndRole(vEmail, UserRole.VENDOR).orElseThrow();
        long vendorId = vendorAcc.getId();

        MockHttpSession orgSession = createAndLoginOrganizer(mvc, "org.six." + suffix + "@example.com", vendorAcc.getPassword());

        // 1. Combo Package Builder
        MvcResult comboRes = mvc.perform(post("/api/vendor/multi/combos").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "packageName", "Wedding Platinum Combo " + suffix,
                                "regularTotalPrice", 50000,
                                "comboPrice", 40000,
                                "includedCategories", List.of("Venue & Marriage Hall", "Photography & Videography"),
                                "description", "All-in-one discounted package"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.discountPercent").value(20))
                .andReturn();
        long comboId = mapper.readTree(comboRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(get("/api/organizer/service-vendors/" + vendorId + "/combos").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].packageName").value("Wedding Platinum Combo " + suffix));
        mvc.perform(patch("/api/vendor/multi/combos/" + comboId + "/toggle").session(vendorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(delete("/api/vendor/multi/combos/" + comboId).session(vendorSession))
                .andExpect(status().isOk());

        // 2. Coupons & Seasonal Pricing
        LocalDate eventDate = LocalDate.now().plusDays(15);
        mvc.perform(post("/api/vendor/multi/offers").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "ruleType", "SEASONAL",
                                "title", "Peak Wedding Markup",
                                "priceAdjustmentPercent", 20,
                                "startDate", eventDate.minusDays(2).toString(),
                                "endDate", eventDate.plusDays(2).toString()
                        ))))
                .andExpect(status().isCreated());

        mvc.perform(post("/api/vendor/multi/offers").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "ruleType", "COUPON",
                                "title", "Festival 10% OFF",
                                "code", "FESTIVAL10",
                                "discountPercent", 10
                        ))))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/organizer/service-vendors/" + vendorId + "/offers").session(orgSession)
                        .param("couponCode", "FESTIVAL10")
                        .param("eventDate", eventDate.toString())
                        .param("baseAmount", "10000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seasonalAdjustmentPercent").value(20))
                .andExpect(jsonPath("$.appliedCoupon").value("FESTIVAL10"))
                .andExpect(jsonPath("$.finalAmount").value(10800.0));

        // 3. Service Profile + Service Item + Inventory Auto-Reserve & Stock Alert
        mvc.perform(put("/api/category-vendors/profile").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "businessName", "Royal Multi Studio",
                                "vendorCategory", "PHOTOGRAPHY",
                                "city", "Hyderabad",
                                "profileVisible", true
                        ))))
                .andExpect(status().isOk());

        MvcResult svcRes = mvc.perform(post("/api/category-vendors/services").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "serviceName", "Cinema Cam Unit " + suffix,
                                "vendorCategory", "PHOTOGRAPHY",
                                "price", 20000,
                                "quantity", 2,
                                "location", "Hyderabad"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long serviceItemId = mapper.readTree(svcRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/vendor/multi/inventory").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "categoryKey", "PHOTOGRAPHY",
                                "itemName", "Sony FX6 Kit",
                                "totalQuantity", 2,
                                "reservedQuantity", 0,
                                "purchaseCost", 350000
                        ))))
                .andExpect(status().isCreated());

        MvcResult enqRes = mvc.perform(post("/api/organizer/service-vendors/" + vendorId + "/enquiries").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "serviceItemId", serviceItemId,
                                "eventDate", eventDate.toString(),
                                "requiredQuantity", 2,
                                "requirements", "Need 2 Sony FX6 units"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long bookingId = mapper.readTree(enqRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult qtRes = mvc.perform(post("/api/category-vendors/quotations").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "bookingId", bookingId,
                                "serviceName", "Cinema Cam Unit " + suffix,
                                "unitPrice", 20000,
                                "advanceAmount", 5000,
                                "status", "SENT"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long quotationId = mapper.readTree(qtRes.getResponse().getContentAsString()).get("id").asLong();

        // Accept without paying advance -> quotation ACCEPTED, booking still ACCEPTED (NOT CONFIRMED)
        mvc.perform(post("/api/organizer/service-vendors/quotations/" + quotationId + "/respond").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("action", "ACCEPT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingStatus").value("ACCEPTED"));

        // Pay advance -> booking CONFIRMED & inventory auto-reserved (triggers stock alert since 2/2 used)
        mvc.perform(post("/api/organizer/service-vendors/bookings/" + bookingId + "/pay-advance").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("advancePaidAmount", 5000, "paymentMethod", "UPI"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.paymentStatus").value("PARTIALLY_PAID"));

        MvcResult alertRes = mvc.perform(get("/api/vendor/multi/inventory/alerts").session(vendorSession))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(alertRes.getResponse().getContentAsString().contains("Sony FX6 Kit"));

        // 4. Staff Assignment & Event-Day Checklist
        MvcResult tmRes = mvc.perform(post("/api/vendor/team").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "fullName", "Raju Cameraman",
                                "email", "raju." + suffix + "@example.com",
                                "role", "STAFF"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long memberId = mapper.readTree(tmRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/vendor/multi/bookings/CATEGORY_BOOKING/" + bookingId + "/execution").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "assignedStaffIds", List.of(memberId),
                                "checklist", List.of(Map.of("step", "Equipment & Resources Packed", "done", true)),
                                "notes", "Reach venue 1 hour early"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedStaffIds[0]").value(memberId));

        // 5. Digital Agreement + E-Sign (Vendor & Client) + PDF
        MvcResult agrRes = mvc.perform(post("/api/vendor/multi/agreements/generate").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("bookingSource", "CATEGORY_BOOKING", "bookingId", bookingId))))
                .andExpect(status().isCreated())
                .andReturn();
        long agreementId = mapper.readTree(agrRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/vendor/multi/agreements/" + agreementId + "/sign").session(vendorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VENDOR_SIGNED"));

        mvc.perform(post("/api/organizer/vendor-agreements/" + agreementId + "/sign").session(orgSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FULLY_EXECUTED"));

        mvc.perform(get("/api/vendor/multi/agreements/" + agreementId + "/pdf").session(vendorSession))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));

        // 6. Raise Balance -> Pay Balance -> COMPLETED + Review & Vendor Reply
        mvc.perform(post("/api/vendor/multi/bookings/CATEGORY_BOOKING/" + bookingId + "/raise-balance").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("BALANCE_REQUESTED"));

        mvc.perform(post("/api/organizer/service-vendors/bookings/" + bookingId + "/pay-balance").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("amount", 15000, "paymentMethod", "UPI"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.paymentStatus").value("PAID"));

        MvcResult revRes = mvc.perform(post("/api/organizer/service-vendors/bookings/" + bookingId + "/review").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("rating", 5, "title", "Superb Team", "description", "On time and clean setup"))))
                .andExpect(status().isCreated())
                .andReturn();
        long reviewId = mapper.readTree(revRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/vendor/multi/reviews/" + reviewId + "/reply").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("reply", "Thank you so much for trusting Royal Multi Studio!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vendorReply").value("Thank you so much for trusting Royal Multi Studio!"));

        MvcResult listRevRes = mvc.perform(get("/api/vendor/multi/reviews").session(vendorSession))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode revArr = mapper.readTree(listRevRes.getResponse().getContentAsString());
        assertEquals("Thank you so much for trusting Royal Multi Studio!", revArr.get(0).get("vendorReply").asText());
    }
}
