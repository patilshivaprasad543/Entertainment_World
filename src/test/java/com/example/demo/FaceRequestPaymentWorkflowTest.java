package com.example.demo;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.RazorpayGatewayClient;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.service.PasswordService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@TestPropertySource(properties = {
        "razorpay.key.id=rzp_test_RILD5bEKRjyn3h",
        "razorpay.key.secret=Ltg6uo9vI8TiFMVfj2cGm4I8",
        "razorpay.webhook.secret=whsec_test_rzp_fr_unit"
})
@Transactional
class FaceRequestPaymentWorkflowTest {

    private static final String TEST_SECRET = "Ltg6uo9vI8TiFMVfj2cGm4I8";
    private static final String WEBHOOK_SECRET = "whsec_test_rzp_fr_unit";

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userAccountRepository;
    @Autowired private ProductionHouseRepository productionHouseRepository;
    @Autowired private CastingCompanyRepository castingCompanyRepository;
    @Autowired private ArtistProfileRepository artistProfileRepository;
    @Autowired private FaceRequestRepository faceRequestRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private PasswordService passwordService;

    @MockitoBean
    private RazorpayGatewayClient razorpayGatewayClient;

    private static String hmacHex(String payload, String secret) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void fullAgreementPaymentEscrowTaxInvoiceOverdueRefundAndRbacWorkflow() throws Exception {
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        when(razorpayGatewayClient.createOrder(anyString(), anyString(), anyLong(), anyString(), anyString(), anyMap()))
                .thenAnswer(inv -> new RazorpayGatewayClient.RazorpayOrderResult(
                        "order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14),
                        inv.getArgument(2),
                        inv.getArgument(3),
                        inv.getArgument(4),
                        "created"
                ));
        when(razorpayGatewayClient.refundPayment(anyString(), anyString(), anyString(), anyLong(), anyMap(), anyString()))
                .thenAnswer(inv -> new RazorpayGatewayClient.RazorpayRefundResult(
                        "rfnd_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14),
                        inv.getArgument(2),
                        inv.getArgument(3),
                        "INR",
                        "processed"
                ));

        // 1. Admin login + configure Tax Settings & Agreement Template
        UserAccount admin = new UserAccount("Admin Finance " + suffix, "adm-fr-" + suffix + "@example.org", "Secret123!", UserRole.ADMIN);
        admin.setVerificationStatus(VerificationStatus.APPROVED);
        userAccountRepository.save(admin);

        MockHttpSession admSession = (MockHttpSession) mockMvc.perform(post("/api/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + admin.getEmail() + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);

        mockMvc.perform(put("/api/admin/face-request-finance/tax-settings")
                        .session(admSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gstRatePercent\":18.00,\"tdsEnabled\":true,\"tdsRatePercent\":10.00,\"tdsNoPanRatePercent\":20.00,\"tdsThresholdInr\":30000.00,\"actorPayoutDays\":5,\"autoConfirmReceiptOnCapture\":false,\"platformCompanyName\":\"Entertainment World\",\"platformState\":\"Karnataka\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gstRatePercent").value(18.0));

        mockMvc.perform(post("/api/admin/face-request-finance/agreement-templates")
                        .session(admSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"templateName\":\"Standard Casting Escrow v2 (" + suffix + ")\",\"version\":2,\"feeType\":\"PERCENTAGE\",\"feeValue\":10.00,\"paymentDueDays\":7,\"actorPayoutDays\":5,\"beforeBookingAdvanceRefundPercent\":100.00,\"beforeBookingServiceFeeRefundPercent\":100.00,\"afterAcceptActorAdvanceRefundPercent\":0.00,\"afterAcceptBalanceRefundPercent\":100.00,\"active\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.templateName").value("Standard Casting Escrow v2 (" + suffix + ")"));

        // 2. Seed sample dataset via Admin endpoint (1 PH, 1 CC, 3 actors, agreement, paid + invoice, failed, overdue, cancel + refund + credit note)
        mockMvc.perform(post("/api/admin/face-request-finance/seed-sample")
                        .session(admSession)
                        .param("suffix", suffix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alreadySeeded").value(false))
                .andExpect(jsonPath("$.actorIds.length()").value(3))
                .andExpect(jsonPath("$.invoiceNumber", not(emptyOrNullString())))
                .andExpect(jsonPath("$.creditNoteNumber", not(emptyOrNullString())))
                .andExpect(jsonPath("$.overdueActorPaymentId").isNumber());

        // Admin Overview & Accountant Monthly Reports
        mockMvc.perform(get("/api/admin/face-request-finance/overview").session(admSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overdueActorPayments", not(empty())))
                .andExpect(jsonPath("$.invoices", not(empty())))
                .andExpect(jsonPath("$.failedPayments", not(empty())))
                .andExpect(jsonPath("$.creditNotes", not(empty())));

        MvcResult taxCsv = mockMvc.perform(get("/api/admin/face-request-finance/monthly-summary")
                        .session(admSession).param("format", "csv"))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(taxCsv.getResponse().getContentAsString().contains("Total GST INR"));

        MvcResult taxPdf = mockMvc.perform(get("/api/admin/face-request-finance/monthly-summary")
                        .session(admSession).param("format", "pdf"))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(taxPdf.getResponse().getContentAsString().startsWith("%PDF-"));

        // 3. Create cross-state PH (Maharashtra) + CC (Karnataka) -> verifies IGST billing + live Razorpay /verify + webhooks
        String ph2Email = "ph-live-" + suffix + "@example.org";
        UserAccount ph2User = new UserAccount("Deccan Studios " + suffix, ph2Email, "Secret123!", UserRole.PRODUCTION_HOUSE);
        ph2User.setVerificationStatus(VerificationStatus.APPROVED);
        ph2User = userAccountRepository.save(ph2User);

        ProductionHouse ph2 = new ProductionHouse();
        ph2.setUserAccount(ph2User);
        ph2.setCompanyName("Deccan Pictures LLP " + suffix);
        ph2.setCompanyType("LLP");
        ph2.setYearEstablished(2021);
        ph2.setRegisteredOfficeAddress("Juhu Tara Road");
        ph2.setCity("Mumbai");
        ph2.setState("Maharashtra");
        ph2.setOfficialEmail(ph2Email);
        ph2.setPhoneNumber("+91 9820012345");
        ph2.setGstin("27AABCD5678E1Z2");
        ph2.setPanNumber("AABCD5678E");
        ph2.setContactPersonName("Karan Deshmukh");
        ph2.setContactPersonDesignation("Producer");
        ph2.setContactPersonMobile("+91 9820012345");
        ph2.setContactPersonEmail(ph2Email);
        ph2.setTermsAccepted(true);
        ph2.setNoActorFeeDeclared(true);
        ph2.setVerificationStatus("APPROVED");
        ph2.setVerifiedBadge(true);
        ph2 = productionHouseRepository.save(ph2);

        // Unauthorized unrelated PH cannot see seeded sample transactions
        MockHttpSession ph2Session = (MockHttpSession) mockMvc.perform(post("/api/auth/production-house/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + ph2Email + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);

        mockMvc.perform(get("/api/production-house/transactions").session(ph2Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));

        // Login seeded sample CC (Karnataka) & seeded sample PH session too for RBAC checks
        String ccEmail = "fr-" + suffix + "-cc@example.org";
        CastingCompany cc = castingCompanyRepository.findByCompanyEmailIgnoreCase(ccEmail).orElseThrow();
        MockHttpSession ccSession = (MockHttpSession) mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + ccEmail + "\",\"password\":\"Secret123!\",\"portal\":\"COMPANY\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);

        // Login Actor 3 ("fr-" + suffix + "-actor3@example.org")
        String actor3Email = "fr-" + suffix + "-actor3@example.org";
        ArtistProfile actor3 = artistProfileRepository.findByEmailIgnoreCase(actor3Email).orElseThrow();
        MockHttpSession actor3Session = (MockHttpSession) mockMvc.perform(post("/api/auth/actors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + actor3Email + "\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);

        // PH2 creates Face Request -> CC accepts -> shortlists & shares Actor 3 -> PH2 marks SELECTED
        String charsJson = "[{\"name\":\"Major Arjun\",\"roleDescription\":\"Lead officer\",\"gender\":\"Male\",\"ageMin\":25,\"ageMax\":38,\"language\":\"Hindi\",\"lookOrSkills\":\"Action\",\"actorsNeeded\":1,\"budgetPerActor\":40000}]";
        MvcResult frRes = mockMvc.perform(multipart("/api/production-house/face-requests")
                        .session(ph2Session)
                        .param("projectName", "Borderlines " + suffix)
                        .param("projectType", "Film")
                        .param("auditionStartDate", LocalDate.now().plusDays(1).toString())
                        .param("auditionEndDate", LocalDate.now().plusDays(3).toString())
                        .param("shootStartDate", LocalDate.now().plusDays(12).toString())
                        .param("castingCompanyIds", "[" + cc.getId() + "]")
                        .param("charactersJson", charsJson))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode frNode = objectMapper.readTree(frRes.getResponse().getContentAsString()).get(0);
        Long frId = frNode.get("id").asLong();
        Long chId = frNode.get("characters").get(0).get("id").asLong();
        FaceRequest frEntity = faceRequestRepository.findById(frId).orElseThrow();
        frEntity.setPaymentModel("LEGACY_ESCROW");
        faceRequestRepository.save(frEntity);

        mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/respond")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\"}"))
                .andExpect(status().isOk());

        MvcResult auRes = mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/auditions")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterId\":" + chId + ",\"artistId\":" + actor3.getId() + ",\"auditionMode\":\"SELF_TAPE\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long auId = objectMapper.readTree(auRes.getResponse().getContentAsString()).get("id").asLong();
        mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/auditions/" + auId + "/result")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"notes\":\"Audition passed\",\"status\":\"COMPLETED\"}"))
                .andExpect(status().isOk());

        MvcResult slRes = mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/shortlist")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"characterId\":" + chId + ",\"artistId\":" + actor3.getId() + ",\"auditionId\":" + auId + ",\"castingNotes\":\"Ideal fit\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long slId = objectMapper.readTree(slRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/share")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shortlistIds\":[" + slId + "]}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/production-house/shortlisted-profiles/" + slId + "/decision")
                        .session(ph2Session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"SELECT\",\"note\":\"Locked lead\"}"))
                .andExpect(status().isOk());

        // SERVER GATE 1: PH cannot submit Final Selected List before BOTH sides accept Agreement
        mockMvc.perform(post("/api/production-house/face-requests/" + frId + "/final-select")
                        .session(ph2Session).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isConflict());

        // PH accepts Agreement -> readOnlyLocked stays false until BOTH accept; tracker reports PARTIAL
        mockMvc.perform(post("/api/production-house/face-requests/" + frId + "/agreement/accept")
                        .session(ph2Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PH_ACCEPTED"))
                .andExpect(jsonPath("$.readOnlyLocked").value(false));

        mockMvc.perform(get("/api/production-house/face-requests").session(ph2Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].agreementStatus").value("PH_ACCEPTED"))
                .andExpect(jsonPath("$[0].tracking.steps[3].key").value("AGREEMENT"))
                .andExpect(jsonPath("$[0].tracking.steps[3].state").value("PARTIAL"));

        mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/payment-request")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict());

        // CC accepts Agreement -> BOTH_ACCEPTED + readOnlyLocked=true + PDF download works + tracker reports DONE
        mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/agreement/accept")
                        .session(ccSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("BOTH_ACCEPTED"))
                .andExpect(jsonPath("$.readOnlyLocked").value(true));

        mockMvc.perform(get("/api/production-house/face-requests").session(ph2Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].agreementStatus").value("BOTH_ACCEPTED"))
                .andExpect(jsonPath("$[0].tracking.steps[3].state").value("DONE"));

        MvcResult agrPdf = mockMvc.perform(get("/api/production-house/face-requests/" + frId + "/agreement/pdf").session(ph2Session))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(agrPdf.getResponse().getContentAsString().startsWith("%PDF-"));

        // SERVER GATE 2: CC cannot raise Payment Request until PH submits Final Selected List
        mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/payment-request")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/production-house/face-requests/" + frId + "/final-select")
                        .session(ph2Session).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());

        // CC raises Payment Request -> IGST applied because PH is Maharashtra vs CC Karnataka (40,000 + 4,000 fee + 720 IGST = 44,720)
        MvcResult prRes = mockMvc.perform(post("/api/dashboard/face-requests/" + frId + "/payment-request")
                        .session(ccSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"notes\":\"Advance escrow\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gstSupplyType").value("IGST"))
                .andExpect(jsonPath("$.igstAmount").value(720.0))
                .andExpect(jsonPath("$.totalPayableAmount").value(44720.0))
                .andReturn();
        Long prId = objectMapper.readTree(prRes.getResponse().getContentAsString()).get("id").asLong();

        // 4. Razorpay create-order ignores tampered client amount ("amount":1) & enforces server total (4472000 paise)
        MvcResult failOrderRes = mockMvc.perform(post("/api/payments/create-order")
                        .session(ph2Session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"FACE_REQUEST_PAYMENT\",\"paymentRequestId\":" + prId + ",\"faceRequestId\":" + frId + "}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.amount").value(4472000L))
                .andReturn();
        String failedOrderId = objectMapper.readTree(failOrderRes.getResponse().getContentAsString()).get("orderId").asString();

        // Simulate payment.failed webhook -> PaymentRequest status transitions to FAILED (Retry Payment allowed!)
        String failPayload = "{\"event\":\"payment.failed\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_fail_" + suffix
                + "\",\"order_id\":\"" + failedOrderId + "\",\"method\":\"card\",\"error_description\":\"3DS timeout\"}}}}";
        mockMvc.perform(post("/api/payments/webhook")
                        .header("X-Razorpay-Signature", hmacHex(failPayload, WEBHOOK_SECRET))
                        .header("X-Razorpay-Event-Id", "evt_fail_" + suffix)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(failPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.received").value(true));

        mockMvc.perform(get("/api/production-house/face-requests/" + frId + "/finance").session(ph2Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activePaymentRequest.status").value("FAILED"));

        // Retry create-order -> reject tampered verify signature -> accept valid HMAC-SHA256 signature
        MvcResult okOrderRes = mockMvc.perform(post("/api/payments/create-order")
                        .session(ph2Session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":1,\"currency\":\"INR\",\"metadata\":{\"moduleType\":\"FACE_REQUEST_PAYMENT\",\"paymentRequestId\":" + prId + ",\"faceRequestId\":" + frId + ",\"paymentMethod\":\"UPI\"}}"))
                .andExpect(status().isCreated())
                .andReturn();
        String okOrderId = objectMapper.readTree(okOrderRes.getResponse().getContentAsString()).get("orderId").asString();
        String okPayId = "pay_ok_" + suffix;

        mockMvc.perform(post("/api/payments/verify")
                        .session(ph2Session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + okOrderId + "\",\"razorpay_payment_id\":\"" + okPayId + "\",\"razorpay_signature\":\"tampered\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/payments/verify")
                        .session(ph2Session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"razorpay_order_id\":\"" + okOrderId + "\",\"razorpay_payment_id\":\"" + okPayId
                                + "\",\"razorpay_signature\":\"" + hmacHex(okOrderId + "|" + okPayId, TEST_SECRET) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true))
                .andExpect(jsonPath("$.status").value("PAID"));

        // Idempotent webhook test: second payment.captured with same X-Razorpay-Event-Id must NOT duplicate Invoice!
        long invCountBefore = invoiceRepository.count();
        String capPayload = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"" + okPayId
                + "\",\"order_id\":\"" + okOrderId + "\",\"method\":\"upi\"}}}}";
        String capSig = hmacHex(capPayload, WEBHOOK_SECRET);
        mockMvc.perform(post("/api/payments/webhook")
                        .header("X-Razorpay-Signature", capSig)
                        .header("X-Razorpay-Event-Id", "evt_cap_" + suffix)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(capPayload))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/payments/webhook")
                        .header("X-Razorpay-Signature", capSig)
                        .header("X-Razorpay-Event-Id", "evt_cap_" + suffix)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(capPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicate").value(true));
        assertEquals(invCountBefore, invoiceRepository.count());

        // 5. Confirm Receipt on CC -> Actor accepts Booking Offer -> CC records TDS payout w/ encrypted receipt -> Actor confirms Received
        mockMvc.perform(post("/api/dashboard/face-requests/payment-requests/" + prId + "/confirm-receipt")
                        .session(ccSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FUNDS_CONFIRMED"));

        MvcResult finRes = mockMvc.perform(get("/api/dashboard/face-requests/" + frId + "/finance").session(ccSession))
                .andExpect(status().isOk())
                .andReturn();
        Long actorPayId = objectMapper.readTree(finRes.getResponse().getContentAsString()).get("actorPayments").get(0).get("id").asLong();

        mockMvc.perform(post("/api/professionals/workspace/face-request-offers/" + slId + "/respond")
                        .session(actor3Session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"ACCEPT\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bookingStatus").value("OFFER_ACCEPTED"));

        MockMultipartFile encRcpt = new MockMultipartFile("receiptFile", "utr.png", "image/png", "PNGDATA".getBytes());
        mockMvc.perform(multipart("/api/dashboard/face-requests/actor-payments/" + actorPayId + "/pay")
                        .file(encRcpt)
                        .session(ccSession)
                        .param("paymentMethod", "NEFT")
                        .param("referenceId", "UTR-LIVE-" + suffix))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tdsAmount").value(4000.0))
                .andExpect(jsonPath("$.paidAmount").value(36000.0))
                .andExpect(jsonPath("$.status").value("PAID"));

        // Booking becomes CONFIRMED & Actor portal masks PAN/Account while allowing Payment Advice download + Receipt confirm
        MvcResult actorPortal = mockMvc.perform(get("/api/professionals/workspace/face-request-payments").session(actor3Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payoutProfile.maskedPan", containsString("XXXX")))
                .andExpect(jsonPath("$.payoutProfile.panNumberEnc").doesNotExist())
                .andReturn();
        Long adviceId = objectMapper.readTree(actorPortal.getResponse().getContentAsString())
                .get("payments").get(0).get("adviceId").asLong();
        assertTrue(mockMvc.perform(get("/api/professionals/workspace/face-request-payments/advice/" + adviceId + "/pdf")
                .session(actor3Session)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString().startsWith("%PDF-"));

        mockMvc.perform(post("/api/professionals/workspace/face-request-payments/" + actorPayId + "/confirm")
                        .session(actor3Session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"received\":true,\"note\":\"Received clean\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECEIVED_BY_ACTOR"));

        // 6. PH Transaction History, Filters, Invoice PDF, ZIP Export, Ledger CSV/PDF & RBAC protection
        MvcResult txListRes = mockMvc.perform(get("/api/production-house/transactions")
                        .session(ph2Session).param("q", "Borderlines").param("status", "PAID"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()", greaterThanOrEqualTo(1)))
                .andReturn();
        JsonNode paidTx = objectMapper.readTree(txListRes.getResponse().getContentAsString()).get("items").get(0);
        String txKey = paidTx.get("txKey").asString();
        Long invoiceId = paidTx.get("invoiceId").asLong();

        mockMvc.perform(get("/api/production-house/transactions/" + txKey).session(ph2Session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ledgerSummary.receivedFromProductionHouse").value(44720.0))
                .andExpect(jsonPath("$.timeline", not(empty())));

        assertTrue(mockMvc.perform(get("/api/production-house/invoices/" + invoiceId + "/pdf").session(ph2Session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString().startsWith("%PDF-"));

        byte[] zipBytes = mockMvc.perform(get("/api/production-house/invoices/export-zip").session(ph2Session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertTrue(zipBytes.length > 4 && zipBytes[0] == 'P' && zipBytes[1] == 'K');

        assertTrue(mockMvc.perform(get("/api/production-house/face-requests/" + frId + "/ledger/export")
                        .session(ph2Session).param("format", "csv"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString().contains("ACTOR_ADVANCE_PAID"));

        // Cross-tenant RBAC check: PH1 (seeded) cannot download PH2's invoice
        MockHttpSession seededPhSession = (MockHttpSession) mockMvc.perform(post("/api/auth/production-house/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"fr-" + suffix + "-ph@example.org\",\"password\":\"Secret123!\"}"))
                .andExpect(status().isOk())
                .andReturn().getRequest().getSession(false);

        mockMvc.perform(get("/api/production-house/invoices/" + invoiceId + "/pdf").session(seededPhSession))
                .andExpect(status().isNotFound());

        // 7. Dispute creation & Admin resolution + Razorpay partial refund & Credit Note + refund.processed webhook
        MvcResult dispRes = mockMvc.perform(post("/api/production-house/face-requests/" + frId + "/disputes")
                        .session(ph2Session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"PAYMENT_DELAY\",\"subject\":\"Reconcile schedule change\",\"description\":\"Checking spare balance\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        Long dispId = objectMapper.readTree(dispRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/admin/face-request-finance/disputes/" + dispId + "/resolve")
                        .session(admSession).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESOLVED\",\"resolutionNote\":\"Ledger reconciled with Casting Studio.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESOLVED"));

        MvcResult refRes = mockMvc.perform(post("/api/production-house/face-requests/" + frId + "/cancel")
                        .session(ph2Session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Partial balance closure\",\"refundAmount\":2000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refund.refund.channel").value("RAZORPAY"))
                .andReturn();
        JsonNode refundPayload = objectMapper.readTree(refRes.getResponse().getContentAsString()).get("refund");
        String rzpRefundId = refundPayload.get("refund").get("razorpayRefundId").asString();
        Long cnId = refundPayload.get("creditNote").get("id").asLong();

        assertTrue(mockMvc.perform(get("/api/production-house/credit-notes/" + cnId + "/pdf").session(ph2Session))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString().startsWith("%PDF-"));

        String refWebhook = "{\"event\":\"refund.processed\",\"payload\":{\"refund\":{\"entity\":{\"id\":\"" + rzpRefundId
                + "\",\"payment_id\":\"" + okPayId + "\",\"amount\":200000,\"status\":\"processed\"}}}}";
        mockMvc.perform(post("/api/payments/webhook")
                        .header("X-Razorpay-Signature", hmacHex(refWebhook, WEBHOOK_SECRET))
                        .header("X-Razorpay-Event-Id", "evt_ref_" + suffix)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refWebhook))
                .andExpect(status().isOk());
    }
}
