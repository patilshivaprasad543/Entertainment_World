package com.example.demo.controller;

import com.example.demo.service.FaceRequestExtendedService;
import com.example.demo.service.FaceRequestMessagingService;
import com.example.demo.service.FaceRequestWorkflowService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

@RestController
@RequestMapping("/api/dashboard")
public class CastingFaceRequestController {

    private final SessionAuthHelper authHelper;
    private final FaceRequestWorkflowService workflowService;
    private final FaceRequestExtendedService extendedService;
    private final FaceRequestMessagingService messagingService;

    public CastingFaceRequestController(
            SessionAuthHelper authHelper,
            FaceRequestWorkflowService workflowService,
            FaceRequestExtendedService extendedService,
            FaceRequestMessagingService messagingService
    ) {
        this.authHelper = authHelper;
        this.workflowService = workflowService;
        this.extendedService = extendedService;
        this.messagingService = messagingService;
    }

    @GetMapping("/face-requests")
    public List<Map<String, Object>> listIncoming(
            @RequestParam(required = false) String status,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return workflowService.listRequestsForCastingCompany(company, status);
    }

    @PostMapping("/face-requests/{id}/respond")
    public Map<String, Object> respond(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return workflowService.acceptOrRejectRequest(
                company, id, body != null ? body.get("action") : "", body != null ? body.get("reason") : null);
    }

    @PostMapping("/face-requests/{id}/viewed")
    public Map<String, Object> markViewed(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return workflowService.markViewedByCastingCompany(company, id);
    }

    @GetMapping("/face-requests/{id}/actors/search")
    public List<Map<String, Object>> searchActors(
            @PathVariable("id") Long id,
            @RequestParam(required = false) Long characterId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String gender,
            @RequestParam(required = false) Integer ageMin,
            @RequestParam(required = false) Integer ageMax,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String skills,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return workflowService.searchActorsForCharacter(
                company, id, characterId, q, gender, ageMin, ageMax, language, city, skills);
    }

    @PostMapping("/face-requests/{id}/casting-call")
    public Map<String, Object> upsertCastingCall(
            @PathVariable("id") Long id,
            @RequestBody(required = false) Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return extendedService.createOrUpdateCastingCallPost(company, id, body);
    }

    @PatchMapping("/face-requests/{id}/casting-call/status")
    public Map<String, Object> updateCastingCallStatus(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return extendedService.changeCastingCallStatus(company, id, body != null ? body.get("status") : "");
    }

    @PostMapping("/face-requests/{id}/auditions")
    public ResponseEntity<Map<String, Object>> inviteAudition(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        if (body != null && body.get("artistIds") instanceof Collection<?> col && !col.isEmpty()) {
            List<Map<String, Object>> items = extendedService.inviteMultipleActors(company, id, body);
            return ResponseEntity.status(HttpStatus.CREATED).body(items.isEmpty() ? Map.of() : items.get(0));
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workflowService.inviteActorToAudition(company, id, body));
    }

    @PostMapping("/face-requests/{id}/auditions/invite-batch")
    public ResponseEntity<List<Map<String, Object>>> inviteAuditionBatch(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(extendedService.inviteMultipleActors(company, id, body));
    }

    @GetMapping("/face-requests/{id}/invites")
    public List<Map<String, Object>> listInvites(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return extendedService.listInvitesForRequest(company, id);
    }

    @GetMapping("/face-requests/{id}/applications")
    public List<Map<String, Object>> listApplications(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return extendedService.listApplicationsForRequest(company, id);
    }

    @PostMapping("/face-requests/{id}/applications/{appId}/review")
    public Map<String, Object> reviewApplication(
            @PathVariable("id") Long id,
            @PathVariable("appId") Long appId,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return extendedService.reviewApplication(company, id, appId, body);
    }

    @PostMapping(value = "/face-requests/{id}/auditions/{auditionId}/result", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> recordAuditionResultJson(
            @PathVariable("id") Long id,
            @PathVariable("auditionId") Long auditionId,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return workflowService.recordAuditionResult(company, id, auditionId, body, null);
    }

    @PostMapping(value = "/face-requests/{id}/auditions/{auditionId}/result", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> recordAuditionResultMultipart(
            @PathVariable("id") Long id,
            @PathVariable("auditionId") Long auditionId,
            @RequestParam Map<String, String> params,
            @RequestParam(value = "selfTapeFile", required = false) MultipartFile selfTapeFile,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return workflowService.recordAuditionResult(company, id, auditionId, new LinkedHashMap<>(params), selfTapeFile);
    }

    @PostMapping("/face-requests/{id}/shortlist")
    public ResponseEntity<Map<String, Object>> shortlistActor(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workflowService.shortlistActor(company, id, body));
    }

    @PostMapping("/face-requests/{id}/share")
    public Map<String, Object> shareProfiles(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        List<Long> ids = new ArrayList<>();
        Object raw = body != null ? body.get("shortlistIds") : null;
        if (raw instanceof Collection<?> col) {
            for (Object o : col) {
                if (o != null) ids.add(Long.parseLong(String.valueOf(o)));
            }
        }
        return workflowService.shareShortlistedProfiles(company, id, ids);
    }

    @GetMapping("/face-requests/{id}/confirmations")
    public List<Map<String, Object>> listConfirmations(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return extendedService.listConfirmationsForRequest(company, id);
    }

    @PostMapping("/face-requests/{id}/booking-offers")
    public ResponseEntity<Map<String, Object>> sendBookingOffer(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(extendedService.sendBookingOffer(company, id, body));
    }

    @PostMapping("/face-requests/{id}/complete")
    public Map<String, Object> markCompleted(@PathVariable("id") Long id, HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return workflowService.markCompletedByCastingCompany(company, id);
    }

    @GetMapping("/messages/inbox")
    public Map<String, Object> messageInbox(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String threadType,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return messagingService.listInboxForCastingCompany(company, q, status, threadType);
    }

    @GetMapping("/face-requests/{id}/messages")
    public List<Map<String, Object>> listMessages(
            @PathVariable("id") Long id,
            @RequestParam(required = false) Long artistId,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        return messagingService.listMessagesForCastingCompany(company, id, artistId);
    }

    @PostMapping(value = "/face-requests/{id}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> postMessage(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        Long artistId = body != null && body.get("artistId") != null && !String.valueOf(body.get("artistId")).isBlank()
                ? Long.parseLong(String.valueOf(body.get("artistId"))) : null;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messagingService.postMessageFromCastingCompany(company, id, artistId, body, null));
    }

    @PostMapping(value = "/face-requests/{id}/messages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> postMessageMultipart(
            @PathVariable("id") Long id,
            @RequestParam Map<String, String> params,
            @RequestParam(value = "attachmentFile", required = false) MultipartFile attachmentFile,
            HttpSession session
    ) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        Long artistId = params.get("artistId") != null && !params.get("artistId").isBlank()
                ? Long.parseLong(params.get("artistId").trim()) : null;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messagingService.postMessageFromCastingCompany(company, id, artistId, new LinkedHashMap<>(params), attachmentFile));
    }
}
