package com.example.demo;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MainPhAccessControlIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private ProductionHouseRepository phRepo;
    @Autowired private ProductionProjectRepository projectRepo;
    @Autowired private InvestorProfileRepository investorProfileRepo;
    @Autowired private MainProductionHouseService mainPhService;

    private UserAccount adminUser;
    private ProductionHouse mainPh;
    private UserAccount otherPhUser;
    private ProductionHouse otherPh;
    private UserAccount investorUser;
    private UserAccount castingUser;

    @BeforeEach
    void setup() {
        adminUser = saveUser("Platform Admin", "admin-mph-test@ew.test", UserRole.ADMIN);
        mainPh = mainPhService.ensureMainProductionHouse(adminUser);

        ProductionProject mainProj = new ProductionProject();
        mainProj.setProductionHouse(mainPh);
        mainProj.setProjectTitle("Main PH Flagship Film");
        mainProj.setGenre("Drama");
        mainProj.setProductionStage("Pre-production");
        mainProj.setTotalEstimatedBudget(new BigDecimal("50000000"));
        mainProj.setOpenForInvestment(true);
        mainProj.setFundraisingApprovalStatus("APPROVED");
        mainProj.setStatus("ACTIVE");
        projectRepo.save(mainProj);

        otherPhUser = saveUser("Other Studio Owner", "other-ph-test@ew.test", UserRole.PRODUCTION_HOUSE);
        otherPh = new ProductionHouse();
        otherPh.setUserAccount(otherPhUser);
        otherPh.setCompanyName("Third Party Pictures");
        otherPh.setCompanyType("Private Limited");
        otherPh.setRegisteredOfficeAddress("Film City");
        otherPh.setCity("Mumbai");
        otherPh.setState("Maharashtra");
        otherPh.setOfficialEmail("other-ph-test@ew.test");
        otherPh.setPhoneNumber("9999999999");
        otherPh.setContactPersonName("Owner");
        otherPh.setContactPersonDesignation("Producer");
        otherPh.setContactPersonMobile("9999999999");
        otherPh.setContactPersonEmail("other-ph-test@ew.test");
        otherPh.setVerificationStatus("APPROVED");
        otherPh.setVerifiedBadge(true);
        otherPh.setTermsAccepted(true);
        otherPh.setNoActorFeeDeclared(true);
        otherPh.setMainProductionHouse(false);
        otherPh = phRepo.save(otherPh);

        ProductionProject otherProj = new ProductionProject();
        otherProj.setProductionHouse(otherPh);
        otherProj.setProjectTitle("Other PH Secret Film");
        otherProj.setGenre("Thriller");
        otherProj.setStatus("ACTIVE");
        projectRepo.save(otherProj);

        investorUser = saveUser("Test Investor", "investor-mph-test@ew.test", UserRole.INVESTOR);
        InvestorProfile ip = new InvestorProfile();
        ip.setUserAccount(investorUser);
        ip.setInvestorName("Test Investor");
        ip.setFirmName("Test Ventures");
        ip.setCity("Hyderabad");
        ip.setPreferredGenres("Drama");
        ip.setVerified(true);
        ip.setUpdatedAt(LocalDateTime.now());
        investorProfileRepo.save(ip);

        castingUser = saveUser("Test Casting", "casting-mph-test@ew.test", UserRole.CASTING);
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
    void adminCanUseMainPhDashboardAndInvestorFlows() throws Exception {
        MockHttpSession adminSession = sessionFor(adminUser);

        mockMvc.perform(get("/api/admin/main-ph/overview").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mainProductionHouse.mainProductionHouse").value(true));

        mockMvc.perform(get("/api/admin/main-ph/projects").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].projectTitle", hasItem("Main PH Flagship Film")))
                .andExpect(jsonPath("$[*].projectTitle", not(hasItem("Other PH Secret Film"))));

        mockMvc.perform(post("/api/admin/main-ph/agreements")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"investorUserId\":" + investorUser.getId() + ",\"termSheetTitle\":\"Main Agreement\",\"committedAmount\":1000000,\"equityOrSharePercent\":5}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.termSheetTitle").value("Main Agreement"));

        mockMvc.perform(get("/dashboards/admin.html").session(adminSession))
                .andExpect(status().isOk());
    }

    @Test
    void otherProductionHouseBlockedFromAllInvestorAndMainPhRoutes() throws Exception {
        MockHttpSession phSession = sessionFor(otherPhUser);

        // Allowed: own projects
        mockMvc.perform(get("/api/production-house/projects").session(phSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].projectTitle", hasItem("Other PH Secret Film")))
                .andExpect(jsonPath("$[*].projectTitle", not(hasItem("Main PH Flagship Film"))));

        // Blocked with 403
        mockMvc.perform(get("/api/admin/main-ph/overview").session(phSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/production-house/investor-connections/investors").session(phSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/production-house/investor-connections").session(phSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/production-house/investments/investors").session(phSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/dashboards/admin.html").session(phSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/dashboards/investor.html").session(phSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void investorCanConnectOnlyWithMainProductionHouse() throws Exception {
        MockHttpSession invSession = sessionFor(investorUser);

        // Directory lists ONLY Main PH
        mockMvc.perform(get("/api/investor/connections/production-houses").session(invSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].productionHouseId", everyItem(equalTo(mainPh.getId().intValue()))))
                .andExpect(jsonPath("$[*].companyName", not(hasItem("Third Party Pictures"))));

        // Connecting to Main PH succeeds
        mockMvc.perform(post("/api/investor/connections")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productionHouseId\":" + mainPh.getId() + ",\"message\":\"Interested\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productionHouseId").value(mainPh.getId().intValue()));

        // Connecting to Other PH returns 403
        mockMvc.perform(post("/api/investor/connections")
                        .session(invSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productionHouseId\":" + otherPh.getId() + ",\"message\":\"Blocked\"}"))
                .andExpect(status().isForbidden());

        // Admin & PH dashboards return 403
        mockMvc.perform(get("/api/admin/main-ph/overview").session(invSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/dashboards/admin.html").session(invSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/dashboards/production-house.html").session(invSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void castingCompanyBlockedFromInvestorAndMainPhRoutes() throws Exception {
        MockHttpSession castingSession = sessionFor(castingUser);

        mockMvc.perform(get("/api/dashboard/investments/investors").session(castingSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/main-ph/overview").session(castingSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/production-house/investor-connections").session(castingSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/dashboards/investor.html").session(castingSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/dashboards/admin.html").session(castingSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/dashboards/production-house.html").session(castingSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedBlockedFromMainPhApi() throws Exception {
        mockMvc.perform(get("/api/admin/main-ph/overview"))
                .andExpect(status().isUnauthorized());
    }
}
