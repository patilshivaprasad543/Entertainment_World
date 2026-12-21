package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.Campaign;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.CampaignRepository;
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
class VendorDashboardAllButtonsTest {

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private EmailOtpVerificationRepository emailOtpVerificationRepository;
    @Autowired private BrandProfileRepository brandProfileRepository;
    @Autowired private CampaignRepository campaignRepository;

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
                        .param("fullName", "Vendor Smoke Test")
                        .param("email", email)
                        .param("password", "Pass@1234")
                        .param("organizationName", "Smoke Test Studio")
                        .param("documentType", "Business License")
                        .param("documentNumber", "LIC-" + UUID.randomUUID().toString().substring(0, 8))
                        .param("city", "Hyderabad")
                        .param("area", "Madhapur")
                        .param("address", "Plot 42")
                        .param("aboutUs", "Multi-service event vendor")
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

    @Test
    void allVendorDashboardLoadAndButtonsWorkWithoutOpenInView() throws Exception {
        MockMvc mvc = mockMvc();
        String vendorEmail = "vendor.buttons." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        MockHttpSession session = registerAndLoginVendor(mvc, vendorEmail);
        assertNotNull(session);

        // 1. All initial dashboard GET endpoints called on vendors.html load
        mvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/dashboard").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/multi/overview").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendors/profile").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/category-profile").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/venues").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/multi/listings").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/subscriptions").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/enquiries").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/bookings").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/multi/bookings").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/quotations").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/multi/quotations").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/locations").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/team").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/notifications").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/reviews").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/multi/reviews").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/analytics").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/multi/analytics").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/vendor/tours-360").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/category-vendors/services").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/workflow/brand-campaigns").session(session)).andExpect(status().isOk());

        // 2. Save Venue
        MvcResult venueRes = mvc.perform(post("/api/vendor/venues").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.ofEntries(
                                Map.entry("venueName", "Grand Smoke Hall"),
                                Map.entry("venueType", "BANQUET_HALL"),
                                Map.entry("description", "Spacious luxury banquet hall for film & corporate events"),
                                Map.entry("country", "India"),
                                Map.entry("state", "Telangana"),
                                Map.entry("city", "Hyderabad"),
                                Map.entry("areaLocality", "Madhapur"),
                                Map.entry("address", "Plot 42, Jubilee Hills"),
                                Map.entry("pincode", "500033"),
                                Map.entry("mapLink", "https://maps.google.com/?q=17.44,78.39"),
                                Map.entry("contactCountryCode", "+91"),
                                Map.entry("contactNumber", "9876543210"),
                                Map.entry("venueCategory", "Indoor"),
                                Map.entry("pricePerDay", 50000),
                                Map.entry("seatingCapacity", 300)
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long venueId = mapper.readTree(venueRes.getResponse().getContentAsString()).get("id").asLong();

        // 3. Create Booking + Update Status + Invoice
        LocalDate d1 = LocalDate.now().plusDays(15);
        MvcResult bkRes = mvc.perform(post("/api/vendor/bookings").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "venueId", venueId,
                                "customerName", "Test Client",
                                "customerEmail", "client@example.com",
                                "eventDate", d1.toString(),
                                "totalAmount", 50000
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long bookingId = mapper.readTree(bkRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(patch("/api/vendor/bookings/" + bookingId).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("status", "CONFIRMED"))))
                .andExpect(status().isOk());

        mvc.perform(post("/api/vendor/bookings/" + bookingId + "/invoice").session(session))
                .andExpect(status().isOk());

        // 4. Unified Hub booking status update (including ENQUIRY)
        mvc.perform(patch("/api/vendor/multi/bookings/VENUE_BOOKING/" + bookingId + "/status").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("status", "COMPLETED"))))
                .andExpect(status().isOk());

        // 5. Team member add + toggle + delete
        MvcResult tmRes = mvc.perform(post("/api/vendor/team").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("fullName", "Alex Crew", "role", "Manager"))))
                .andExpect(status().isCreated())
                .andReturn();
        long teamId = mapper.readTree(tmRes.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(patch("/api/vendor/team/" + teamId + "/toggle").session(session)).andExpect(status().isOk());
        mvc.perform(delete("/api/vendor/team/" + teamId).session(session)).andExpect(status().isOk());

        // 6. Location add & CSV export gated on Free plan (403 Forbidden)
        mvc.perform(post("/api/vendor/locations").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("locationName", "Banjara Branch", "city", "Hyderabad"))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/vendor/multi/analytics/export").session(session))
                .andExpect(status().isForbidden());

        // 7. Multi-category management + Private Inventory CRUD + Unauthorized access check
        mvc.perform(get("/api/vendor/dashboard")).andExpect(status().isUnauthorized());
        MvcResult catRes = mvc.perform(post("/api/vendor/multi/categories").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("categoryKey", "PHOTOGRAPHY", "customDisplayName", "Cinema Lens Wing"))))
                .andExpect(status().isCreated())
                .andReturn();
        long catId = mapper.readTree(catRes.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(patch("/api/vendor/multi/categories/" + catId + "/toggle").session(session)).andExpect(status().isOk());

        MvcResult invRes = mvc.perform(post("/api/vendor/multi/inventory").session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "categoryKey", "PHOTOGRAPHY",
                                "itemName", "RED Komodo 6K",
                                "totalQuantity", 3,
                                "reservedQuantity", 1,
                                "purchaseCost", 450000
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long invId = mapper.readTree(invRes.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(put("/api/vendor/multi/inventory/" + invId).session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "categoryKey", "PHOTOGRAPHY",
                                "itemName", "RED Komodo 6K Pro",
                                "totalQuantity", 4,
                                "reservedQuantity", 1,
                                "purchaseCost", 480000
                        ))))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/vendor/multi/inventory/" + invId).session(session)).andExpect(status().isOk());
    }

    private MockHttpSession createAndLoginRole(MockMvc mvc, UserRole role, String loginUrl, String email, String fullName, String encodedPass) throws Exception {
        UserAccount acc = new UserAccount(fullName, email, encodedPass, role);
        acc.setVerificationStatus(VerificationStatus.APPROVED);
        acc.setEmailVerified(true);
        userAccountRepository.save(acc);

        MvcResult res = mvc.perform(post(loginUrl)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("email", email, "password", "Pass@1234"))))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) res.getRequest().getSession(false);
    }

    @Test
    void fullCrossModuleVendorWorkflowWorksEndToEnd() throws Exception {
        MockMvc mvc = mockMvc();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        MockHttpSession vendorSession = registerAndLoginVendor(mvc, "vendor.xmod." + suffix + "@example.com");
        UserAccount vendorAcc = userAccountRepository.findByEmailAndRole("vendor.xmod." + suffix + "@example.com", UserRole.VENDOR).orElseThrow();
        long vendorId = vendorAcc.getId();
        String encodedPass = vendorAcc.getPassword();

        // 1. Vendor creates a Venue + a Service Item + updates Category Profile to visible
        MvcResult venueRes = mvc.perform(post("/api/vendor/venues").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.ofEntries(
                                Map.entry("venueName", "CrossMod Arena " + suffix),
                                Map.entry("venueType", "BANQUET_HALL"),
                                Map.entry("description", "Full stack cross-module test venue"),
                                Map.entry("country", "India"),
                                Map.entry("state", "Telangana"),
                                Map.entry("city", "Hyderabad"),
                                Map.entry("areaLocality", "Gachibowli"),
                                Map.entry("address", "Plot 10, Financial District"),
                                Map.entry("pincode", "500032"),
                                Map.entry("mapLink", "https://maps.google.com/?q=17.44,78.34"),
                                Map.entry("contactCountryCode", "+91"),
                                Map.entry("contactNumber", "9876543211"),
                                Map.entry("venueCategory", "Indoor"),
                                Map.entry("pricePerDay", 40000),
                                Map.entry("seatingCapacity", 250)
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long venueId = mapper.readTree(venueRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(put("/api/category-vendors/profile").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "businessName", "CrossMod Services " + suffix,
                                "city", "Hyderabad",
                                "profileVisible", true
                        ))))
                .andExpect(status().isOk());

        MvcResult svcRes = mvc.perform(post("/api/category-vendors/services").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "serviceName", "Cinema Camera Package " + suffix,
                                "vendorCategory", "PHOTOGRAPHY",
                                "price", 15000,
                                "quantity", 2,
                                "location", "Hyderabad"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long serviceItemId = mapper.readTree(svcRes.getResponse().getContentAsString()).get("id").asLong();

        // 2. EVENTS DASHBOARD <-> VENDOR DASHBOARD
        MockHttpSession orgSession = createAndLoginRole(mvc, UserRole.EVENT_MANAGEMENT, "/api/auth/events/login",
                "org.xmod." + suffix + "@example.com", "Event Organizer X", encodedPass);

        mvc.perform(get("/api/organizer/venues/search").session(orgSession).param("city", "Hyderabad"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/organizer/service-vendors/search").session(orgSession).param("city", "Hyderabad"))
                .andExpect(status().isOk());

        LocalDate eventDate = LocalDate.now().plusDays(20);
        MvcResult vEnqRes = mvc.perform(post("/api/organizer/venues/" + venueId + "/enquiries").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "eventDate", eventDate.toString(),
                                "guestCount", 150,
                                "message", "Need venue for launch"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long vEnquiryId = mapper.readTree(vEnqRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult vQtRes = mvc.perform(post("/api/vendor/quotations").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "venueId", venueId,
                                "enquiryId", vEnquiryId,
                                "venueRentalPrice", 40000,
                                "advanceAmount", 10000,
                                "status", "SENT"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long vQuotationId = mapper.readTree(vQtRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/organizer/venues/quotations/" + vQuotationId + "/respond").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "action", "CONFIRM_AND_PAY",
                                "advancePaidAmount", 10000,
                                "paymentMethod", "UPI",
                                "note", "Confirmed from Events"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.booking.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.booking.paymentStatus").value("PARTIALLY_PAID"));

        // Service Vendor Enquiry -> Quotation -> Accept & Pay -> Chat -> Review
        MvcResult sEnqRes = mvc.perform(post("/api/organizer/service-vendors/" + vendorId + "/enquiries").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "serviceItemId", serviceItemId,
                                "eventDate", eventDate.plusDays(1).toString(),
                                "requirements", "Need camera package"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long orgSvcBookingId = mapper.readTree(sEnqRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult sQtRes = mvc.perform(post("/api/category-vendors/quotations").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "bookingId", orgSvcBookingId,
                                "serviceName", "Cinema Camera Package " + suffix,
                                "unitPrice", 15000,
                                "advanceAmount", 5000,
                                "status", "SENT"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long orgSvcQtId = mapper.readTree(sQtRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/organizer/service-vendors/quotations/" + orgSvcQtId + "/respond").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "action", "CONFIRM_AND_PAY",
                                "advancePaidAmount", 5000,
                                "paymentMethod", "UPI"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        mvc.perform(post("/api/organizer/service-vendors/bookings/" + orgSvcBookingId + "/messages").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("message", "See you on set!"))))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/category-vendors/bookings/" + orgSvcBookingId + "/messages").session(vendorSession))
                .andExpect(status().isOk());
        mvc.perform(get("/api/category-vendors/invoices").session(vendorSession))
                .andExpect(status().isOk());
        mvc.perform(get("/api/vendor/quotations/" + vQuotationId + "/pdf").session(vendorSession))
                .andExpect(status().isOk());

        // Unauthorized role access check (Organizer cannot access Vendor dashboard)
        mvc.perform(get("/api/vendor/dashboard").session(orgSession))
                .andExpect(status().isForbidden());

        // 3. PROFESSIONALS DASHBOARD <-> VENDOR DASHBOARD
        MockHttpSession proSession = createAndLoginRole(mvc, UserRole.ACTOR, "/api/auth/actors/login",
                "pro.xmod." + suffix + "@example.com", "Actor X", encodedPass);
        mvc.perform(get("/api/professional/vendors/search").session(proSession).param("city", "Hyderabad"))
                .andExpect(status().isOk());
        MvcResult proEnqRes = mvc.perform(post("/api/professional/vendors/" + vendorId + "/enquiry").session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "serviceItemId", serviceItemId,
                                "eventDate", eventDate.plusDays(3).toString(),
                                "requirements", "Reel shoot"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long proBookingId = mapper.readTree(proEnqRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult proQtRes = mvc.perform(post("/api/category-vendors/quotations").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "bookingId", proBookingId,
                                "serviceName", "Cinema Camera Package " + suffix,
                                "unitPrice", 15000,
                                "advanceAmount", 5000,
                                "status", "SENT"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long proQtId = mapper.readTree(proQtRes.getResponse().getContentAsString()).get("id").asLong();

        mvc.perform(post("/api/professional/vendors/quotations/" + proQtId + "/respond").session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "action", "CONFIRM_AND_PAY",
                                "advancePaidAmount", 5000,
                                "paymentMethod", "UPI"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
        mvc.perform(post("/api/professional/vendors/bookings/" + proBookingId + "/messages").session(proSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("message", "Ready for reel shoot"))))
                .andExpect(status().isCreated());

        // 4. CASTING DASHBOARD <-> VENDOR DASHBOARD
        MockHttpSession castSession = createAndLoginRole(mvc, UserRole.CASTING, "/api/auth/casting/login",
                "cast.xmod." + suffix + "@example.com", "Casting X", encodedPass);
        MvcResult castEnqRes = mvc.perform(post("/api/casting/portal/vendors/" + vendorId + "/enquiry").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "serviceItemId", serviceItemId,
                                "eventDate", eventDate.plusDays(5).toString(),
                                "requirements", "Audition lighting"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long castBookingId = mapper.readTree(castEnqRes.getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(post("/api/casting/portal/vendors/bookings/" + castBookingId + "/messages").session(castSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("message", "Audition schedule attached"))))
                .andExpect(status().isCreated());

        // 5. BRANDS DASHBOARD <-> VENDOR DASHBOARD
        MockHttpSession brandSession = createAndLoginRole(mvc, UserRole.BRAND, "/api/auth/brands/login",
                "brand.xmod." + suffix + "@example.com", "Brand X", encodedPass);
        UserAccount brandAcc = userAccountRepository.findByEmailAndRole("brand.xmod." + suffix + "@example.com", UserRole.BRAND).orElseThrow();
        BrandProfile bp = brandProfileRepository.findAll().stream()
                .filter(b -> brandAcc.getEmail().equalsIgnoreCase(b.getAccountEmail()))
                .findFirst()
                .orElseGet(() -> {
            BrandProfile created = new BrandProfile();
            created.setAccountEmail(brandAcc.getEmail());
            created.setBrandName("Brand X " + suffix);
            return brandProfileRepository.save(created);
        });

        Campaign camp = new Campaign();
        camp.setBrandId(bp.getId());
        camp.setTitle("Brand Launch " + suffix);
        camp.setStatus("ACTIVE");
        camp = campaignRepository.save(camp);

        MvcResult pitchRes = mvc.perform(post("/api/workflow/brand-campaigns/" + camp.getId() + "/pitch").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "quoteInr", 25000,
                                "pitchMessage", "We can provide stage and AV"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        long pitchId = mapper.readTree(pitchRes.getResponse().getContentAsString()).get("pitchId").asLong();

        // Duplicate pitch blocked with 409 Conflict + My Submitted Pitches endpoint
        mvc.perform(post("/api/workflow/brand-campaigns/" + camp.getId() + "/pitch").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("quoteInr", 25000, "pitchMessage", "Dup"))))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/workflow/brand-campaigns/my-pitches").session(vendorSession))
                .andExpect(status().isOk());

        // Shared Platform Hub connection + chat check
        mvc.perform(get("/api/platform/directory").session(vendorSession))
                .andExpect(status().isOk());
        mvc.perform(post("/api/platform/network/connect/" + brandAcc.getId()).session(vendorSession))
                .andExpect(status().isOk());
        MvcResult netRes = mvc.perform(get("/api/platform/network").session(brandSession))
                .andExpect(status().isOk())
                .andReturn();
        var incoming = mapper.readTree(netRes.getResponse().getContentAsString()).get("incomingRequests");
        assertTrue(incoming != null && incoming.size() > 0, "Expected incoming connection request on Brand");
        long connReqId = incoming.get(0).has("requestId")
                ? incoming.get(0).get("requestId").asLong()
                : incoming.get(0).get("id").asLong();
        mvc.perform(post("/api/platform/network/requests/" + connReqId + "/accept").session(brandSession))
                .andExpect(status().isOk());
        mvc.perform(post("/api/platform/chat").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("recipientId", brandAcc.getId(), "messageText", "Hello Brand Partner!"))))
                .andExpect(status().isOk());
        mvc.perform(get("/api/platform/chat/" + brandAcc.getId()).session(vendorSession))
                .andExpect(status().isOk());

        // Brand shortlists pitch -> Vendor receives notification
        mvc.perform(patch("/api/v1/brand/" + bp.getId() + "/pitches/" + pitchId + "/status").session(brandSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("status", "SHORTLISTED"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SHORTLISTED"));

        // 6. ADMIN DASHBOARD <-> VENDOR DASHBOARD
        MockHttpSession adminSession = createAndLoginRole(mvc, UserRole.ADMIN, "/api/auth/admin/login",
                "admin.xmod." + suffix + "@example.com", "Admin X", encodedPass);
        mvc.perform(post("/api/admin/vendors/venues/" + venueId + "/flag").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.flagged").value(true));
        mvc.perform(post("/api/admin/vendors/venues/" + venueId + "/unflag").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.flagged").value(false));

        mvc.perform(post("/api/admin/vendors/" + vendorId + "/suspend").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suspended").value(true));
        mvc.perform(post("/api/organizer/service-vendors/" + vendorId + "/enquiries").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "serviceItemId", serviceItemId,
                                "eventDate", eventDate.plusDays(8).toString()
                        ))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/admin/vendors/" + vendorId + "/reactivate").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suspended").value(false));

        // Verify Vendor Notifications include brand shortlist & admin moderation
        MvcResult notifRes = mvc.perform(get("/api/vendor/notifications").session(vendorSession))
                .andExpect(status().isOk())
                .andReturn();
        String notifBody = notifRes.getResponse().getContentAsString();
        assertTrue(notifBody.contains("BRAND_PITCH_SHORTLISTED") || notifBody.contains("Brand Pitch SHORTLISTED"),
                "Expected Brand shortlist notification in vendor notifications: " + notifBody);
        assertTrue(notifBody.contains("ACCOUNT_REACTIVATED") || notifBody.contains("Account Reactivated"),
                "Expected Admin reactivation notification in vendor notifications: " + notifBody);
    }

    @Test
    void vendorCounterofferRespondAcceptsAndDeclinesQuotations() throws Exception {
        MockMvc mvc = mockMvc();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        MockHttpSession vendorSession = registerAndLoginVendor(mvc, "vendor.co." + suffix + "@example.com");
        UserAccount vendorAcc = userAccountRepository.findByEmailAndRole("vendor.co." + suffix + "@example.com", UserRole.VENDOR).orElseThrow();
        MockHttpSession orgSession = createAndLoginRole(mvc, UserRole.EVENT_MANAGEMENT, "/api/auth/events/login",
                "org.co." + suffix + "@example.com", "Organizer Counteroffer", vendorAcc.getPassword());

        MvcResult venueRes = mvc.perform(post("/api/vendor/venues").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.ofEntries(
                                Map.entry("venueName", "Counteroffer Arena " + suffix),
                                Map.entry("venueType", "BANQUET_HALL"),
                                Map.entry("description", "Counteroffer test venue"),
                                Map.entry("country", "India"),
                                Map.entry("state", "Telangana"),
                                Map.entry("city", "Hyderabad"),
                                Map.entry("areaLocality", "Madhapur"),
                                Map.entry("address", "Plot 9"),
                                Map.entry("pincode", "500081"),
                                Map.entry("mapLink", "https://maps.google.com/?q=17.44,78.39"),
                                Map.entry("contactCountryCode", "+91"),
                                Map.entry("contactNumber", "9876543299"),
                                Map.entry("venueCategory", "Indoor"),
                                Map.entry("pricePerDay", 50000),
                                Map.entry("seatingCapacity", 200)
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long venueId = mapper.readTree(venueRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult enqRes = mvc.perform(post("/api/organizer/venues/" + venueId + "/enquiries").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "eventDate", LocalDate.now().plusDays(15).toString(),
                                "guestCount", 120,
                                "message", "Counteroffer enquiry"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long enquiryId = mapper.readTree(enqRes.getResponse().getContentAsString()).get("id").asLong();

        MvcResult qtRes = mvc.perform(post("/api/vendor/quotations").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "venueId", venueId,
                                "enquiryId", enquiryId,
                                "venueRentalPrice", 50000,
                                "advanceAmount", 10000,
                                "status", "SENT"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long quotationId = mapper.readTree(qtRes.getResponse().getContentAsString()).get("id").asLong();

        // Organizer sends counteroffer, Vendor declines -> original amount preserved & counteroffer cleared
        mvc.perform(post("/api/organizer/venues/quotations/" + quotationId + "/respond").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "action", "COUNTEROFFER",
                                "counterOfferAmount", 35000,
                                "note", "Can you do 35k?"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quotation.counterOfferAmount").value(35000));

        mvc.perform(post("/api/vendor/quotations/" + quotationId + "/counteroffer-respond").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("decision", "REJECT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(50000))
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.counterOfferAmount").value(org.hamcrest.Matchers.nullValue()));

        // Organizer sends new counteroffer, Vendor accepts -> agreed amount updates total & remaining
        mvc.perform(post("/api/organizer/venues/quotations/" + quotationId + "/respond").session(orgSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "action", "COUNTEROFFER",
                                "counterOfferAmount", 42000,
                                "note", "How about 42k?"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quotation.counterOfferAmount").value(42000));

        mvc.perform(get("/api/vendor/multi/quotations").session(vendorSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].counterOfferAmount").value(42000));

        mvc.perform(post("/api/vendor/quotations/" + quotationId + "/counteroffer-respond").session(vendorSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("decision", "ACCEPT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAmount").value(42000))
                .andExpect(jsonPath("$.advanceAmount").value(10000))
                .andExpect(jsonPath("$.remainingAmount").value(32000))
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.counterOfferAmount").value(org.hamcrest.Matchers.nullValue()));
    }
}
