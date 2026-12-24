package com.talentplatform.brand.onsite.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.onsite.service.OnsiteProjectService;
import in.sp.main.service.FileStorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/professional/onsite")
public class OnsiteInfluencerController {

    private final SessionAuthService sessionAuthService;
    private final OnsiteProjectService service;
    private final FileStorageService fileStorage;

    public OnsiteInfluencerController(SessionAuthService sessionAuthService, OnsiteProjectService service, FileStorageService fileStorage) {
        this.sessionAuthService = sessionAuthService;
        this.service = service;
        this.fileStorage = fileStorage;
    }

    private UserAccount requireInfluencer(HttpServletRequest req) {
        return sessionAuthService.requireUser(req, UserRole.ACTOR, UserRole.INFLUENCER);
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> upload(@RequestParam("file") MultipartFile file, HttpServletRequest req) {
        requireInfluencer(req);
        String url = fileStorage.store(file, "onsite");
        return Map.of("url", url != null ? url : "");
    }

    @GetMapping("/invitations")
    public List<Map<String, Object>> invitations(HttpServletRequest req) {
        return service.listInfluencerInvitations(requireInfluencer(req));
    }

    @PostMapping("/invitations/{invitationId}/{action}")
    public Map<String, Object> respond(
            @PathVariable("invitationId") Long invitationId,
            @PathVariable("action") String action,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        return service.respondInvitation(requireInfluencer(req), invitationId, action, body != null ? body : Map.of());
    }

    @GetMapping("/agreements")
    public List<Map<String, Object>> agreements(HttpServletRequest req) {
        return service.listInfluencerAgreements(requireInfluencer(req));
    }

    @PostMapping("/agreements/{agreementId}/accept")
    public Map<String, Object> acceptAgreement(@PathVariable("agreementId") Long agreementId, @RequestBody(required = false) Map<String, Object> body, HttpServletRequest req) {
        UserAccount u = requireInfluencer(req);
        String sigName = body != null && body.get("signatureName") != null ? body.get("signatureName").toString() : u.getFullName();
        String sigData = body != null && body.get("signatureData") != null ? body.get("signatureData").toString() : null;
        return service.acceptAgreement(agreementId, "INFLUENCER", u.getId(), u.getEmail(), sigName, sigData);
    }

    @GetMapping("/submissions")
    public List<Map<String, Object>> submissions(HttpServletRequest req) {
        return service.listInfluencerSubmissions(requireInfluencer(req));
    }

    @PostMapping("/invitations/{invitationId}/submit")
    public Map<String, Object> submitContent(@PathVariable("invitationId") Long invitationId, @RequestBody Map<String, Object> body, HttpServletRequest req) {
        UserAccount u = requireInfluencer(req);
        return service.submitContent(
                u,
                invitationId,
                String.valueOf(body.getOrDefault("deliverableTitle", "Shoot Deliverable")),
                String.valueOf(body.getOrDefault("fileUrl", "")),
                String.valueOf(body.getOrDefault("notes", "")),
                String.valueOf(body.getOrDefault("stage", "DRAFT_SUBMITTED"))
        );
    }

    @GetMapping("/payments")
    public List<Map<String, Object>> payments(HttpServletRequest req) {
        return service.listInfluencerPayments(requireInfluencer(req));
    }

    @GetMapping("/projects/{projectId}/messages")
    public List<Map<String, Object>> messages(@PathVariable("projectId") Long projectId, HttpServletRequest req) {
        requireInfluencer(req);
        return service.listMessages(projectId);
    }

    @PostMapping("/projects/{projectId}/messages")
    public Map<String, Object> sendMessage(@PathVariable("projectId") Long projectId, @RequestBody Map<String, Object> body, HttpServletRequest req) {
        UserAccount u = requireInfluencer(req);
        return service.addMessage(projectId, null, "INFLUENCER", u.getFullName(), String.valueOf(body.getOrDefault("body", "")), false);
    }

    @PostMapping("/projects/{projectId}/review")
    public Map<String, Object> review(@PathVariable("projectId") Long projectId, @RequestBody Map<String, Object> body, HttpServletRequest req) {
        UserAccount u = requireInfluencer(req);
        Long invId = body.get("invitationId") != null ? Long.parseLong(body.get("invitationId").toString()) : null;
        Long brandId = body.get("brandId") != null ? Long.parseLong(body.get("brandId").toString()) : 0L;
        Integer rating = body.get("rating") != null ? Integer.parseInt(body.get("rating").toString()) : 5;
        String comment = body.get("comment") != null ? body.get("comment").toString() : "";
        return service.addReview(projectId, invId, "INFLUENCER", u.getId(), "BRAND", brandId, rating, comment);
    }
}
