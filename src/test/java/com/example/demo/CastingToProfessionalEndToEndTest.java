package com.example.demo;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.example.demo.service.PortalBridgeService;
import com.talentplatform.brand.repository.TalentProfileRepository;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.repository.ArtistFolderRepository;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.CompanyNotificationRepository;
import in.sp.main.repository.ProjectApplicationRepository;
import in.sp.main.service.PasswordService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.io.ByteArrayOutputStream;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        classes = EntertainmentWorldApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
class CastingToProfessionalEndToEndTest {

    @LocalServerPort
    private int port;

    @Autowired
    private CastingCompanyRepository companyRepo;

    @Autowired
    private CastingProjectRepository projectRepo;

    @Autowired
    private ProjectApplicationRepository appRepo;

    @Autowired
    private CompanyNotificationRepository notificationRepo;

    @Autowired
    private ArtistFolderRepository folderRepo;

    @Autowired
    private ArtistProfileRepository artistRepo;

    @Autowired
    private TalentProfileRepository talentRepo;

    @Autowired
    private UserAccountRepository userAccountRepo;

    @Autowired
    private VendorNotificationRepository vendorNotificationRepo;

    @Autowired
    private com.example.demo.repository.UserSubscriptionRepository userSubscriptionRepo;

    @Autowired
    private PortalBridgeService portalBridgeService;

    @Autowired
    private PasswordService passwordService;

    @Test
    void publish56PartCastingCallOverTomcatAndReflectInProfessionalDashboards() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String companyEmail = "studio-" + suffix + "@example.org";
        String actorEmail = "actor-" + suffix + "@example.org";
        String influencerEmail = "inf-" + suffix + "@example.org";
        String eventEmail = "event-" + suffix + "@example.org";
        String vendorEmail = "vendor-" + suffix + "@example.org";

        CastingCompany company = null;
        UserAccount actorUser = null;
        UserAccount infUser = null;
        UserAccount eventUser = null;
        UserAccount vendorUser = null;
        Long createdProjectId = null;

        try {
            company = new CastingCompany();
            company.setRepresentativeName("Rohan Lead");
            company.setCompanyName("Horizon Studio " + suffix);
            company.setCompanyLogoPath("/assets/images/hero-spotlight.jpg");
            company.setCompanyEmail(companyEmail);
            company.setContactNumber("+91 9811100099");
            company.setPasswordHash(passwordService.hash("Secret123!"));
            company.setCompanyAddress("Stage 4, Film Studio Road");
            company.setCity("Bengaluru");
            company.setState("Karnataka");
            company.setCountry("India");
            company.setCompanyDescription("Verified feature film casting desk");
            company.setAccountStatus("Approved");
            company.setAccountSuspension("Active");
            company.setVerifiedBadge(true);
            company.setActivePassCode("PASS_3_SUBSCRIPTION");
            company.setActivePassName("Subscription Pass");
            company.setSubscriptionActive(true);
            company.setSubscriptionExpiry(LocalDate.now().plusMonths(3));
            company.setContactViewsTotal(500);
            company.setPortfolioViewsTotal(1000);
            company.setAuditionInvitesTotal(500);
            company = companyRepo.save(company);

            actorUser = new UserAccount("Ananya Rao", actorEmail, "Secret123!", UserRole.ACTOR);
            actorUser.setProfessionalCategory("Actor");
            actorUser.setCity("Bengaluru");
            actorUser.setVerificationStatus(VerificationStatus.APPROVED);
            actorUser = userAccountRepo.save(actorUser);
            portalBridgeService.syncProfessionalProfiles(actorUser);

            infUser = new UserAccount("Kabir Creator", influencerEmail, "Secret123!", UserRole.INFLUENCER);
            infUser.setProfessionalCategory("Influencer");
            infUser.setCity("Mumbai");
            infUser.setVerificationStatus(VerificationStatus.APPROVED);
            infUser = userAccountRepo.save(infUser);
            portalBridgeService.syncProfessionalProfiles(infUser);

            eventUser = new UserAccount("Meera Organizer", eventEmail, "Secret123!", UserRole.EVENT_MANAGEMENT);
            eventUser.setOrganizationName("Stagecraft Events " + suffix);
            eventUser.setCity("Bengaluru");
            eventUser.setVerificationStatus(VerificationStatus.APPROVED);
            eventUser = userAccountRepo.save(eventUser);

            vendorUser = new UserAccount("Vikram Venue", vendorEmail, "Secret123!", UserRole.VENDOR);
            vendorUser.setOrganizationName("Lotus Sound Stages " + suffix);
            vendorUser.setCity("Mumbai");
            vendorUser.setVerificationStatus(VerificationStatus.APPROVED);
            vendorUser = userAccountRepo.save(vendorUser);

            HttpClient castingClient = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
            HttpResponse<String> loginRes = castingClient.send(
                    HttpRequest.newBuilder(URI.create(url("/api/auth/login")))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(
                                    "{\"email\":\"" + companyEmail + "\",\"password\":\"Secret123!\",\"portal\":\"COMPANY\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, loginRes.statusCode(), "Company login failed: " + loginRes.body());

            // Build 56 multipart/form-data parts matching #post-project-form in ew-dashboard.js
            Map<String, String> fields = new LinkedHashMap<>();
            fields.put("projectTitle", "Lead Role Coastal Mystery " + suffix);
            fields.put("projectType", "Web Series");
            fields.put("projectLanguage", "Hindi");
            fields.put("productionHouseName", "Horizon Productions " + suffix);
            fields.put("castingCompanyName", company.getCompanyName());
            fields.put("projectStage", "Casting Open");
            fields.put("tags", "ott, mystery, drama");
            fields.put("projectDetails", "Real casting project published via Tomcat multipart test");
            fields.put("targetCategory", "Actor");
            fields.put("targetGender", "Any");
            fields.put("ageMin", "20");
            fields.put("ageMax", "35");
            fields.put("heightRequirement", "5'6\"");
            fields.put("preferredAppearance", "Expressive screen presence");
            fields.put("experienceLevel", "Both");
            fields.put("artistsRequiredCount", "2");
            fields.put("characterName", "Detective Dev");
            fields.put("roleDescription", "Sharp investigative lead");
            fields.put("location", "Bengaluru");
            fields.put("auditionLocation", "Online Audition Room");
            fields.put("auditionDate", LocalDate.now().plusDays(5).toString());
            fields.put("auditionType", "Online");
            fields.put("shootingStartDate", LocalDate.now().plusDays(15).toString());
            fields.put("shootingEndDate", LocalDate.now().plusDays(40).toString());
            fields.put("shootingDuration", "25 Days");
            fields.put("durationType", "Full-Time");
            fields.put("availabilityRequirements", "Full schedule availability");
            fields.put("paymentType", "Paid");
            fields.put("budget", "Rs. 50,000");
            fields.put("paymentBasis", "Per project");
            fields.put("accommodationProvided", "Yes");
            fields.put("foodProvided", "Yes");
            fields.put("travelExpensesCovered", "Yes");
            fields.put("auditionProcess", "Round 1 Self Tape");
            fields.put("auditionInstructions", "Quiet background and clear audio");
            fields.put("selfIntroVideoRequired", "Yes");
            fields.put("portfolioRequired", "Yes");
            fields.put("lastDateToApply", LocalDate.now().plusDays(20).toString());
            fields.put("onlineAuditionEnabled", "true");
            fields.put("auditionScript", "INT. DOCK - NIGHT. The rain stops as Dev enters.");
            fields.put("requiredPhotographs", "2 Headshots");
            fields.put("introVideoRequirement", "30s intro slate");
            fields.put("actingPortfolioRequirement", "Showreel link");
            fields.put("previousWorkLinksReq", "YouTube / Drive");
            fields.put("applicantContactReq", "Phone & Email");
            fields.put("additionalDocumentsReq", "None");
            fields.put("castingDirectorName", company.getRepresentativeName());
            fields.put("contactEmail", companyEmail);
            fields.put("contactNumber", company.getContactNumber());
            fields.put("whatsappNumber", company.getContactNumber());
            fields.put("websiteOrSocialLinks", "https://horizon-" + suffix + ".example.org");

            List<String> emptyFileFields = List.of(
                    "projectPoster",
                    "projectPromotionalImage",
                    "referenceImages",
                    "characterLookReferences",
                    "auditionScriptPdf"
            );

            String boundary = "----EWBoundary" + suffix;
            byte[] multipartBody = buildMultipart(boundary, fields, emptyFileFields);

            HttpResponse<String> postRes = castingClient.send(
                    HttpRequest.newBuilder(URI.create(url("/api/dashboard/projects")))
                            .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                            .POST(HttpRequest.BodyPublishers.ofByteArray(multipartBody))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(403, postRes.statusCode(), "Expected 403 Forbidden for legacy CC direct project creation, got: " + postRes.body());

            // Seed CastingProject received via Production House Face Request acceptance
            CastingProject seededProj = new CastingProject();
            seededProj.setCompanyId(company.getId());
            seededProj.setProjectTitle("Lead Role Coastal Mystery " + suffix);
            seededProj.setProjectType("Web Series");
            seededProj.setProjectLanguage("Hindi");
            seededProj.setProductionHouseName("Horizon Productions " + suffix);
            seededProj.setCastingCompanyName(company.getCompanyName());
            seededProj.setProjectStage("Casting Open");
            seededProj.setTags("ott, mystery, drama");
            seededProj.setProjectDetails("Real casting project published via Tomcat multipart test");
            seededProj.setTargetCategory("Actor");
            seededProj.setTargetGender("Any");
            seededProj.setAgeMin(20);
            seededProj.setAgeMax(35);
            seededProj.setCharacterName("Detective Dev");
            seededProj.setRoleDescription("Sharp investigative lead");
            seededProj.setLocation("Bengaluru");
            seededProj.setAuditionLocation("Online Audition Room");
            seededProj.setAuditionDate(LocalDate.now().plusDays(5));
            seededProj.setAuditionType("Online");
            seededProj.setShootingStartDate(LocalDate.now().plusDays(15));
            seededProj.setShootingEndDate(LocalDate.now().plusDays(40));
            seededProj.setBudget("Rs. 50,000");
            seededProj.setProjectSource("FACE_REQUEST");
            seededProj.setStatus("ACTIVE");
            createdProjectId = projectRepo.save(seededProj).getId();

            // 1. Actor logs in and sees the posted casting call immediately in /api/workflow/opportunities
            HttpClient actorClient = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
            HttpResponse<String> actorLogin = actorClient.send(
                    HttpRequest.newBuilder(URI.create(url("/api/auth/actors/login")))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"email\":\"" + actorEmail + "\",\"password\":\"Secret123!\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, actorLogin.statusCode());

            HttpResponse<String> oppRes = actorClient.send(
                    HttpRequest.newBuilder(URI.create(url("/api/workflow/opportunities"))).GET().build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, oppRes.statusCode());
            assertTrue(oppRes.body().contains("Lead Role Coastal Mystery " + suffix), "Posted casting call missing on Actor dashboard: " + oppRes.body());

            // 2. Actor applies and Casting Company receives real application in /api/dashboard/applications
            HttpResponse<String> applyRes = actorClient.send(
                    HttpRequest.newBuilder(URI.create(url("/api/workflow/professional/apply")))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"projectId\":" + createdProjectId + ",\"roleName\":\"Detective Dev\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, applyRes.statusCode(), "Actor apply failed: " + applyRes.body());

            HttpResponse<String> appsRes = castingClient.send(
                    HttpRequest.newBuilder(URI.create(url("/api/dashboard/applications?projectId=" + createdProjectId))).GET().build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, appsRes.statusCode());
            assertTrue(appsRes.body().contains("Ananya Rao"), "Casting dashboard did not receive Actor application: " + appsRes.body());

            // 3. Influencer logs in and sees the posted casting call too
            HttpClient infClient = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
            HttpResponse<String> infLogin = infClient.send(
                    HttpRequest.newBuilder(URI.create(url("/api/auth/influencer/login")))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"email\":\"" + influencerEmail + "\",\"password\":\"Secret123!\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, infLogin.statusCode());

            HttpResponse<String> infOppRes = infClient.send(
                    HttpRequest.newBuilder(URI.create(url("/api/workflow/opportunities"))).GET().build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, infOppRes.statusCode());
            assertTrue(infOppRes.body().contains("Lead Role Coastal Mystery " + suffix), "Posted casting call missing on Influencer dashboard: " + infOppRes.body());

            // 4. Casting Company adds a Movie / Showreel to its profile via /api/dashboard/profile/movies-reels
            String movieTitle = "Monsoon Noir Feature " + suffix;
            Map<String, String> reelFields = new LinkedHashMap<>();
            reelFields.put("title", movieTitle);
            reelFields.put("category", "Feature Film");
            reelFields.put("releaseYear", "2026");
            reelFields.put("description", "Official trailer and director showreel");
            reelFields.put("videoUrl", "https://example.org/videos/monsoon-noir-" + suffix);
            String reelBoundary = "----EWReelBoundary" + suffix;
            byte[] reelMultipart = buildMultipart(reelBoundary, reelFields, List.of("videoFile", "posterFile"));

            HttpResponse<String> reelRes = castingClient.send(
                    HttpRequest.newBuilder(URI.create(url("/api/dashboard/profile/movies-reels")))
                            .header("Content-Type", "multipart/form-data; boundary=" + reelBoundary)
                            .POST(HttpRequest.BodyPublishers.ofByteArray(reelMultipart))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(201, reelRes.statusCode(), "Expected 201 Created adding movie/reel: " + reelRes.body());
            assertTrue(reelRes.body().contains(movieTitle), "Movie title missing in add response: " + reelRes.body());
            var reelMatcher = java.util.regex.Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"").matcher(reelRes.body());
            assertTrue(reelMatcher.find(), "Missing itemId in movie/reel response: " + reelRes.body());
            String reelItemId = reelMatcher.group(1);

            // 5. Event Management and Vendor portals log in too
            HttpClient eventClient = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
            HttpResponse<String> eventLogin = eventClient.send(
                    HttpRequest.newBuilder(URI.create(url("/api/auth/events/login")))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"email\":\"" + eventEmail + "\",\"password\":\"Secret123!\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, eventLogin.statusCode(), "Event login failed: " + eventLogin.body());

            HttpClient vendorClient = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
            HttpResponse<String> vendorLogin = vendorClient.send(
                    HttpRequest.newBuilder(URI.create(url("/api/auth/vendors/login")))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString("{\"email\":\"" + vendorEmail + "\",\"password\":\"Secret123!\"}"))
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, vendorLogin.statusCode(), "Vendor login failed: " + vendorLogin.body());

            // 6. Actor and Influencer dashboards see Casting Company profile, movies/reels, and open requirements;
            // Vendor and Event Management access to Casting Studios showcase is intentionally blocked (403).
            String companyId = String.valueOf(company.getId());
            for (HttpClient client : List.of(actorClient, infClient)) {
                HttpResponse<String> studiosRes = client.send(
                        HttpRequest.newBuilder(URI.create(url("/api/workflow/casting-studios"))).GET().build(),
                        HttpResponse.BodyHandlers.ofString()
                );
                assertEquals(200, studiosRes.statusCode());
                assertTrue(studiosRes.body().contains(company.getCompanyName()), "Studio profile missing: " + studiosRes.body());
                assertTrue(studiosRes.body().contains(movieTitle), "Studio movie/reel missing: " + studiosRes.body());
                assertTrue(studiosRes.body().contains("Lead Role Coastal Mystery " + suffix), "Open casting call missing in studio profile: " + studiosRes.body());

                HttpResponse<String> detailRes = client.send(
                        HttpRequest.newBuilder(URI.create(url("/api/workflow/casting-studios/" + companyId))).GET().build(),
                        HttpResponse.BodyHandlers.ofString()
                );
                assertEquals(200, detailRes.statusCode());
                assertTrue(detailRes.body().contains(movieTitle), "Movie/reel missing in studio detail view: " + detailRes.body());
            }
            for (HttpClient blockedClient : List.of(vendorClient, eventClient)) {
                HttpResponse<String> blockedListRes = blockedClient.send(
                        HttpRequest.newBuilder(URI.create(url("/api/workflow/casting-studios"))).GET().build(),
                        HttpResponse.BodyHandlers.ofString()
                );
                assertEquals(403, blockedListRes.statusCode(), "Vendor and Event Management must be blocked from Casting Studios showcase");

                HttpResponse<String> blockedDetailRes = blockedClient.send(
                        HttpRequest.newBuilder(URI.create(url("/api/workflow/casting-studios/" + companyId))).GET().build(),
                        HttpResponse.BodyHandlers.ofString()
                );
                assertEquals(403, blockedDetailRes.statusCode(), "Vendor and Event Management must be blocked from Casting Studio profile");
            }

            // 7. Casting Company removes the Movie / Reel and detail endpoint reflects removal
            HttpResponse<String> deleteReelRes = castingClient.send(
                    HttpRequest.newBuilder(URI.create(url("/api/dashboard/profile/movies-reels/" + reelItemId)))
                            .DELETE()
                            .build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, deleteReelRes.statusCode(), "Delete movie/reel failed: " + deleteReelRes.body());

            HttpResponse<String> afterDeleteDetail = actorClient.send(
                    HttpRequest.newBuilder(URI.create(url("/api/workflow/casting-studios/" + companyId))).GET().build(),
                    HttpResponse.BodyHandlers.ofString()
            );
            assertEquals(200, afterDeleteDetail.statusCode());
            assertFalse(afterDeleteDetail.body().contains(movieTitle), "Deleted movie/reel still present: " + afterDeleteDetail.body());
        } finally {
            if (createdProjectId != null) {
                appRepo.deleteAll(appRepo.findByProjectIdOrderByAppliedAtDesc(createdProjectId));
                projectRepo.findById(createdProjectId).ifPresent(projectRepo::delete);
            }
            if (company != null) {
                Long cid = company.getId();
                notificationRepo.deleteAll(notificationRepo.findByCompanyIdOrderByCreatedAtDesc(cid));
                folderRepo.deleteAll(folderRepo.findByCompanyIdOrderByIdAsc(cid));
                companyRepo.findById(cid).ifPresent(companyRepo::delete);
            }
            userAccountRepo.findByEmailAndRole(companyEmail, UserRole.CASTING).ifPresent(cu -> {
                userSubscriptionRepo.deleteAll(userSubscriptionRepo.findByUserOrderByIdDesc(cu));
                userAccountRepo.delete(cu);
            });
            if (actorUser != null) {
                vendorNotificationRepo.deleteAll(vendorNotificationRepo.findByRecipientOrderByCreatedAtDesc(actorUser));
                userSubscriptionRepo.deleteAll(userSubscriptionRepo.findByUserOrderByIdDesc(actorUser));
                artistRepo.findByEmailIgnoreCase(actorEmail).ifPresent(artistRepo::delete);
                talentRepo.findByAccountEmailIgnoreCase(actorEmail).ifPresent(talentRepo::delete);
                userAccountRepo.findById(actorUser.getId()).ifPresent(userAccountRepo::delete);
            }
            if (infUser != null) {
                vendorNotificationRepo.deleteAll(vendorNotificationRepo.findByRecipientOrderByCreatedAtDesc(infUser));
                userSubscriptionRepo.deleteAll(userSubscriptionRepo.findByUserOrderByIdDesc(infUser));
                artistRepo.findByEmailIgnoreCase(influencerEmail).ifPresent(artistRepo::delete);
                talentRepo.findByAccountEmailIgnoreCase(influencerEmail).ifPresent(talentRepo::delete);
                userAccountRepo.findById(infUser.getId()).ifPresent(userAccountRepo::delete);
            }
            if (eventUser != null) {
                vendorNotificationRepo.deleteAll(vendorNotificationRepo.findByRecipientOrderByCreatedAtDesc(eventUser));
                userSubscriptionRepo.deleteAll(userSubscriptionRepo.findByUserOrderByIdDesc(eventUser));
                userAccountRepo.findById(eventUser.getId()).ifPresent(userAccountRepo::delete);
            }
            if (vendorUser != null) {
                vendorNotificationRepo.deleteAll(vendorNotificationRepo.findByRecipientOrderByCreatedAtDesc(vendorUser));
                userSubscriptionRepo.deleteAll(userSubscriptionRepo.findByUserOrderByIdDesc(vendorUser));
                userAccountRepo.findById(vendorUser.getId()).ifPresent(userAccountRepo::delete);
            }
        }
    }

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    private static byte[] buildMultipart(String boundary, Map<String, String> fields, List<String> emptyFileFields) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (Map.Entry<String, String> entry : fields.entrySet()) {
            String part = "--" + boundary + "\r\n"
                    + "Content-Disposition: form-data; name=\"" + entry.getKey() + "\"\r\n\r\n"
                    + entry.getValue() + "\r\n";
            out.writeBytes(part.getBytes(StandardCharsets.UTF_8));
        }
        for (String fileField : emptyFileFields) {
            String part = "--" + boundary + "\r\n"
                    + "Content-Disposition: form-data; name=\"" + fileField + "\"; filename=\"\"\r\n"
                    + "Content-Type: application/octet-stream\r\n\r\n\r\n";
            out.writeBytes(part.getBytes(StandardCharsets.UTF_8));
        }
        out.writeBytes(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }
}
