package com.example.demo;

import com.example.demo.model.Event;
import com.example.demo.model.EventProfessionalBooking;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.EventProfessionalBookingRepository;
import com.example.demo.repository.EventRepository;
import com.example.demo.repository.ProfessionalAvailabilityRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.service.PortalBridgeService;
import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.model.BrandProfessionalContract;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.repository.BrandProfessionalContractRepository;
import com.talentplatform.brand.repository.BrandProfileRepository;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.AuditionSchedule;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.ProductionScheduleItem;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.AuditionScheduleRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.ProductionScheduleItemRepository;
import org.junit.jupiter.api.BeforeEach;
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
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = EntertainmentWorldApplication.class)
@Transactional
class ProfessionalScheduleModifyDateTest {

    @Autowired private WebApplicationContext wac;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserAccountRepository userRepo;
    @Autowired private PortalBridgeService portalBridgeService;
    @Autowired private CastingCompanyRepository castingCompanyRepo;
    @Autowired private CastingProjectRepository castingProjectRepo;
    @Autowired private ArtistProfileRepository artistRepo;
    @Autowired private AuditionScheduleRepository auditionRepo;
    @Autowired private ProductionScheduleItemRepository shootScheduleRepo;
    @Autowired private EventRepository eventRepo;
    @Autowired private EventProfessionalBookingRepository eventBookingRepo;
    @Autowired private BrandProfileRepository brandRepo;
    @Autowired private BrandProfessionalContractRepository brandContractRepo;
    @Autowired private ProfessionalAvailabilityRepository availabilityRepo;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(wac).build();
    }

    private MockHttpSession loginPro(String email, String password) throws Exception {
        MvcResult res = mvc.perform(post("/api/auth/actors/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = (MockHttpSession) res.getRequest().getSession(false);
        assertNotNull(session);
        return session;
    }

    @Test
    void modifyScheduleDateSupportsUpcomingAndCurrentAndRejectsPastDates() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String proEmail = ("pro-mod-" + suffix + "@talent.test").toLowerCase();
        String studioEmail = ("studio-mod-" + suffix + "@studio.test").toLowerCase();
        String orgEmail = ("org-mod-" + suffix + "@events.test").toLowerCase();
        String brandEmail = ("brand-mod-" + suffix + "@brand.test").toLowerCase();

        UserAccount pro = new UserAccount("Ananya Rao", proEmail, "Pass@123", UserRole.ACTOR);
        pro.setProfessionalCategory("Actor");
        pro.setCity("Mumbai");
        pro.setVerificationStatus(VerificationStatus.APPROVED);
        pro.setEmailVerified(true);
        pro = userRepo.save(pro);

        ArtistProfile artist = new ArtistProfile();
        artist.setFullName("Ananya Rao");
        artist.setCategory("Actor");
        artist.setGender("Female");
        artist.setAge(25);
        artist.setCity("Mumbai");
        artist.setAgencyName("Independent");
        artist.setExpertise("Lead");
        artist.setLanguages("Hindi, English");
        artist.setEmail(proEmail);
        artist.setPhone("+91 9822222222");
        artist.setAvatarUrl("");
        artist = artistRepo.save(artist);

        UserAccount studioUser = new UserAccount("Prime Casting", studioEmail, "Pass@123", UserRole.CASTING);
        studioUser.setOrganizationName("Prime Casting " + suffix);
        studioUser.setVerificationStatus(VerificationStatus.APPROVED);
        studioUser.setEmailVerified(true);
        studioUser = userRepo.save(studioUser);
        CastingCompany company = portalBridgeService.ensureCastingCompanyForUser(studioUser, "Pass@123");

        CastingProject project = new CastingProject();
        project.setCompanyId(company.getId());
        project.setProjectTitle("Monsoon Tales " + suffix);
        project.setProjectType("Feature Film");
        project.setProductionHouseName(company.getCompanyName());
        project.setCastingCompanyName(company.getCompanyName());
        project.setProjectDetails("Lead shoot");
        project.setProjectLanguage("Hindi");
        project.setProjectStage("Shooting");
        project.setTargetCategory("Actor");
        project.setStatus("ACTIVE");
        project = castingProjectRepo.save(project);

        UserAccount org = new UserAccount("Gala Events", orgEmail, "Pass@123", UserRole.EVENT_MANAGEMENT);
        org.setVerificationStatus(VerificationStatus.APPROVED);
        org.setEmailVerified(true);
        org = userRepo.save(org);

        BrandProfile brand = new BrandProfile();
        brand.setBrandName("Aura Luxe " + suffix);
        brand.setAccountEmail(brandEmail);
        brand.setPlanType(PlanType.BRAND_GROWTH);
        brand.setSubscriptionTier(PlanType.BRAND_GROWTH);
        brand = brandRepo.save(brand);

        LocalDate today = LocalDate.now();
        LocalDate yesterday = today.minusDays(1);
        LocalDate d1 = today.plusDays(5);
        LocalDate d2 = today.plusDays(9);
        LocalDate d3 = today.plusDays(12);
        LocalDate d4 = today.plusDays(16);
        LocalDate d5 = today.plusDays(20);

        MockHttpSession session = loginPro(proEmail, "Pass@123");

        // 1. Past newDate & past oldDate rejected
        mvc.perform(post("/api/professional/schedule/modify-date")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceType", "CAL_BLOCK",
                                "oldDate", today.toString(),
                                "newDate", yesterday.toString()))))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/professional/schedule/modify-date")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceType", "CAL_BLOCK",
                                "oldDate", yesterday.toString(),
                                "newDate", d1.toString()))))
                .andExpect(status().isBadRequest());

        // 2. Manual calendar block move (today -> d1)
        mvc.perform(put("/api/professional/availability")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "date", today.toString(),
                                "status", "BLOCKED",
                                "note", "Personal travel"))))
                .andExpect(status().isOk());

        mvc.perform(post("/api/professional/schedule/modify-date")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceType", "CAL_BLOCK",
                                "oldDate", today.toString(),
                                "newDate", d1.toString(),
                                "reason", "Moved trip"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newDate").value(d1.toString()));

        assertTrue(availabilityRepo.findByUserAndAvailableDate(pro, today).isEmpty());
        assertEquals("Moved trip", availabilityRepo.findByUserAndAvailableDate(pro, d1).orElseThrow().getNote());

        // 3. Audition reschedule updates auditionDate + status RESCHEDULED
        AuditionSchedule au = new AuditionSchedule();
        au.setCompanyId(company.getId());
        au.setProjectId(project.getId());
        au.setArtistId(artist.getId());
        au.setRoleName("Maya");
        au.setAuditionMode("Online");
        au.setAuditionDate(d2);
        au.setAuditionTime("10:00 AM");
        au.setStatus("SCHEDULED");
        au = auditionRepo.save(au);

        mvc.perform(post("/api/professional/schedule/modify-date")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceType", "AUDITION",
                                "sourceId", au.getId(),
                                "oldDate", d2.toString(),
                                "newDate", d2.plusDays(2).toString(),
                                "startTime", "03:00 PM",
                                "reason", "Flight delay"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newDate").value(d2.plusDays(2).toString()));

        AuditionSchedule reloadedAu = auditionRepo.findById(au.getId()).orElseThrow();
        assertEquals(d2.plusDays(2), reloadedAu.getAuditionDate());
        assertEquals("03:00 PM", reloadedAu.getAuditionTime());
        assertEquals("RESCHEDULED", reloadedAu.getStatus());
        assertEquals("Flight delay", reloadedAu.getRescheduleReason());

        // 4. Shoot call sheet move updates scheduleDate and syncs availability
        ProductionScheduleItem shoot = new ProductionScheduleItem();
        shoot.setProject(project);
        shoot.setCompanyId(company.getId());
        shoot.setScheduleDate(d3);
        shoot.setCallTime("07:00 AM");
        shoot.setWrapTime("06:00 PM");
        shoot.setLocationName("Film City");
        shoot.setSceneTitle("Scene 12");
        shoot.setAssignedArtists(List.of(artist));
        shoot = shootScheduleRepo.save(shoot);

        mvc.perform(post("/api/professional/schedule/modify-date")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceType", "SHOOT",
                                "sourceId", shoot.getId(),
                                "oldDate", d3.toString(),
                                "newDate", d3.plusDays(1).toString(),
                                "startTime", "08:30 AM",
                                "reason", "Studio conflict"))))
                .andExpect(status().isOk());

        ProductionScheduleItem reloadedShoot = shootScheduleRepo.findById(shoot.getId()).orElseThrow();
        assertEquals(d3.plusDays(1), reloadedShoot.getScheduleDate());
        assertEquals("08:30 AM", reloadedShoot.getCallTime());
        assertTrue(availabilityRepo.findByUserAndAvailableDate(pro, d3).isEmpty());
        assertTrue(availabilityRepo.findByUserAndAvailableDate(pro, d3.plusDays(1)).isPresent());

        // 5. Event booking move updates eventDate and syncs availability
        Event ev = new Event();
        ev.setOrganizer(org);
        ev.setEventName("Awards Night " + suffix);
        ev.setEventType("Gala");
        ev.setCity("Mumbai");
        ev.setEventDate(d4);
        ev = eventRepo.save(ev);

        EventProfessionalBooking bk = new EventProfessionalBooking();
        bk.setBookingCode("PBK-" + suffix.toUpperCase());
        bk.setOrganizer(org);
        bk.setEvent(ev);
        bk.setProfessional(pro);
        bk.setRequiredCategory("Host");
        bk.setEventDate(d4);
        bk.setOfferedFee(new BigDecimal("25000"));
        bk.setStatus("CONFIRMED");
        bk = eventBookingRepo.save(bk);

        mvc.perform(post("/api/professional/schedule/modify-date")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceKey", "EVENT_BK:" + bk.getId(),
                                "category", "EVENT",
                                "oldDate", d4.toString(),
                                "newDate", d4.plusDays(2).toString()))))
                .andExpect(status().isOk());

        assertEquals(d4.plusDays(2), eventBookingRepo.findById(bk.getId()).orElseThrow().getEventDate());

        // 6. Brand contract date move via sourceKey and availability exposes sourceKey
        BrandProfessionalContract bc = new BrandProfessionalContract();
        bc.setBrandId(brand.getId());
        bc.setContractCode("EW-TST-" + suffix.toUpperCase());
        bc.setBrandName(brand.getBrandName());
        bc.setTalentId(1L);
        bc.setProfessionalName("Ananya Rao");
        bc.setProfessionalEmail(proEmail);
        bc.setProfessionalUserId(pro.getId());
        bc.setTitle("Festive Reel Shoot");
        bc.setStartDate(d5);
        bc.setEndDate(d5);
        bc.setStatus("ACTIVE");
        bc = brandContractRepo.save(bc);

        mvc.perform(get("/api/professional/availability").session(session))
                .andExpect(status().isOk())
                .andExpect(content()
                        .string(containsString("BRAND_CT:" + bc.getId())));

        mvc.perform(post("/api/professional/schedule/modify-date")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "sourceKey", "BRAND_CT:" + bc.getId(),
                                "category", "BRAND",
                                "oldDate", d5.toString(),
                                "newDate", d5.plusDays(3).toString(),
                                "reason", "Brand shoot rescheduled"))))
                .andExpect(status().isOk());

        BrandProfessionalContract reloadedBc = brandContractRepo.findById(bc.getId()).orElseThrow();
        assertEquals(d5.plusDays(3), reloadedBc.getStartDate());
        assertEquals(d5.plusDays(3), reloadedBc.getEndDate());

        // 7. Three programs on ONE date: cancel 1 -> other 2 stay; move 1 -> last 1 stays!
        LocalDate sameDay = today.plusDays(14);
        Event evA = new Event();
        evA.setOrganizer(org);
        evA.setEventName("Morning Launch " + suffix);
        evA.setEventType("Launch");
        evA.setCity("Mumbai");
        evA.setEventDate(sameDay);
        evA = eventRepo.save(evA);

        Event evB = new Event();
        evB.setOrganizer(org);
        evB.setEventName("Evening Gala " + suffix);
        evB.setEventType("Gala");
        evB.setCity("Mumbai");
        evB.setEventDate(sameDay);
        evB = eventRepo.save(evB);

        EventProfessionalBooking bkA = new EventProfessionalBooking();
        bkA.setBookingCode("PBKA-" + suffix.toUpperCase());
        bkA.setOrganizer(org);
        bkA.setEvent(evA);
        bkA.setProfessional(pro);
        bkA.setRequiredCategory("Host");
        bkA.setEventDate(sameDay);
        bkA.setOfferedFee(new BigDecimal("15000"));
        bkA.setStatus("CONFIRMED");
        bkA = eventBookingRepo.save(bkA);

        EventProfessionalBooking bkB = new EventProfessionalBooking();
        bkB.setBookingCode("PBKB-" + suffix.toUpperCase());
        bkB.setOrganizer(org);
        bkB.setEvent(evB);
        bkB.setProfessional(pro);
        bkB.setRequiredCategory("Host");
        bkB.setEventDate(sameDay);
        bkB.setOfferedFee(new BigDecimal("20000"));
        bkB.setStatus("CONFIRMED");
        bkB = eventBookingRepo.save(bkB);

        BrandProfessionalContract bc3 = new BrandProfessionalContract();
        bc3.setBrandId(brand.getId());
        bc3.setContractCode("EW-M3-" + suffix.toUpperCase());
        bc3.setBrandName(brand.getBrandName());
        bc3.setTalentId(1L);
        bc3.setProfessionalName("Ananya Rao");
        bc3.setProfessionalEmail(proEmail);
        bc3.setProfessionalUserId(pro.getId());
        bc3.setTitle("Skincare Shoot " + suffix);
        bc3.setStartDate(sameDay);
        bc3.setEndDate(sameDay);
        bc3.setStatus("ACTIVE");
        bc3 = brandContractRepo.save(bc3);

        // Verify all 3 appear in sourceItems on sameDay
        MvcResult availRes = mvc.perform(get("/api/professional/availability").session(session))
                .andExpect(status().isOk())
                .andReturn();
        String availBody = availRes.getResponse().getContentAsString();
        assertTrue(availBody.contains("EVENT_BK:" + bkA.getId()));
        assertTrue(availBody.contains("EVENT_BK:" + bkB.getId()));
        assertTrue(availBody.contains("BRAND_CT:" + bc3.getId()));

        // Cancel ONLY bkA -> bkB and bc3 remain on sameDay
        mvc.perform(post("/api/professional/schedule/modify-date")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "action", "CANCEL",
                                "sourceKey", "EVENT_BK:" + bkA.getId(),
                                "category", "EVENT",
                                "oldDate", sameDay.toString(),
                                "reason", "Morning launch cancelled"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.action").value("CANCEL"));

        assertEquals("CANCELLED", eventBookingRepo.findById(bkA.getId()).orElseThrow().getStatus());
        assertEquals("CONFIRMED", eventBookingRepo.findById(bkB.getId()).orElseThrow().getStatus());
        assertEquals(sameDay, brandContractRepo.findById(bc3.getId()).orElseThrow().getStartDate());
        String afterCancelNote = availabilityRepo.findByUserAndAvailableDate(pro, sameDay).orElseThrow().getNote();
        assertFalse(afterCancelNote.contains("Morning Launch"));
        assertTrue(afterCancelNote.contains("Evening Gala"));
        assertTrue(afterCancelNote.contains("Skincare Shoot"));

        // Move ONLY bkB -> bc3 stays on sameDay
        mvc.perform(post("/api/professional/schedule/modify-date")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "action", "MODIFY_DATE",
                                "sourceKey", "EVENT_BK:" + bkB.getId(),
                                "category", "EVENT",
                                "oldDate", sameDay.toString(),
                                "newDate", sameDay.plusDays(3).toString()))))
                .andExpect(status().isOk());

        assertEquals(sameDay.plusDays(3), eventBookingRepo.findById(bkB.getId()).orElseThrow().getEventDate());
        assertEquals(sameDay, brandContractRepo.findById(bc3.getId()).orElseThrow().getStartDate());
        String afterMoveNote = availabilityRepo.findByUserAndAvailableDate(pro, sameDay).orElseThrow().getNote();
        assertFalse(afterMoveNote.contains("Evening Gala"));
        assertTrue(afterMoveNote.contains("Skincare Shoot"));
    }
}
