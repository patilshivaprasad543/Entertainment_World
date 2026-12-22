package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.FaceRequestExtendedService;
import com.example.demo.service.FaceRequestMessagingService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.util.*;

@RestController
public class PublicAndActorCastingCallController {

    private final SessionAuthService sessionAuthService;
    private final FaceRequestExtendedService extendedService;
    private final FaceRequestMessagingService messagingService;

    public PublicAndActorCastingCallController(
            SessionAuthService sessionAuthService,
            FaceRequestExtendedService extendedService,
            FaceRequestMessagingService messagingService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.extendedService = extendedService;
        this.messagingService = messagingService;
    }

    // ==================== PUBLIC CASTING CALLS (NO CONFIDENTIAL DETAILS) ====================

    @GetMapping("/api/public/casting-calls")
    public List<Map<String, Object>> listPublicCastingCalls(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String workType,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String q
    ) {
        return extendedService.listPublicCastingCalls(companyId, workType, language, q);
    }

    @GetMapping("/api/public/casting-calls/{postId}")
    public Map<String, Object> getPublicCastingCall(@PathVariable("postId") Long postId) {
        return extendedService.getPublicCastingCallDetail(postId);
    }

    // ==================== PROFESSIONAL (ACTOR) WORKSPACE ====================

    @GetMapping("/api/professionals/workspace/casting-calls")
    public List<Map<String, Object>> actorCastingCalls(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String workType,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) String q,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return extendedService.listPublicCastingCalls(companyId, workType, language, q);
    }

    @GetMapping("/api/professionals/workspace/face-requests")
    public Map<String, Object> actorFaceWorkspace(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return extendedService.getActorFaceWorkspace(user);
    }

    @PostMapping("/api/professionals/workspace/casting-calls/{postId}/apply")
    public ResponseEntity<Map<String, Object>> applyToCastingCall(
            @PathVariable("postId") Long postId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        Long charId = body != null && body.get("characterId") != null && !String.valueOf(body.get("characterId")).isBlank()
                ? Long.parseLong(String.valueOf(body.get("characterId"))) : null;
        String cover = body != null && body.get("coverMessage") != null ? String.valueOf(body.get("coverMessage")) : null;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(extendedService.applyToCastingCall(user, postId, charId, cover));
    }

    @PostMapping(value = "/api/professionals/workspace/audition-invites/{inviteId}/respond", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> respondToInviteJson(
            @PathVariable("inviteId") Long inviteId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        String action = body != null && body.get("action") != null ? String.valueOf(body.get("action")) : "";
        String reason = body != null && body.get("reason") != null ? String.valueOf(body.get("reason")) : null;
        String tapeUrl = body != null && body.get("selfTapeVideoUrl") != null ? String.valueOf(body.get("selfTapeVideoUrl")) : null;
        return extendedService.respondToAuditionInvite(user, inviteId, action, reason, tapeUrl, null);
    }

    @PostMapping(value = "/api/professionals/workspace/audition-invites/{inviteId}/respond", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> respondToInviteMultipart(
            @PathVariable("inviteId") Long inviteId,
            @RequestParam Map<String, String> params,
            @RequestParam(value = "selfTapeFile", required = false) MultipartFile selfTapeFile,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return extendedService.respondToAuditionInvite(
                user, inviteId, params.get("action"), params.get("reason"), params.get("selfTapeVideoUrl"), selfTapeFile);
    }

    @PostMapping("/api/professionals/workspace/booking-offers/{offerId}/respond")
    public Map<String, Object> respondToBookingOffer(
            @PathVariable("offerId") Long offerId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        String action = body != null && body.get("action") != null ? String.valueOf(body.get("action")) : "";
        String note = body != null && body.get("note") != null ? String.valueOf(body.get("note")) : null;
        return extendedService.respondToBookingOffer(user, offerId, action, note);
    }

    // ==================== PROFESSIONAL <-> CASTING COMPANY MESSAGES ====================

    @GetMapping("/api/professionals/workspace/messages/inbox")
    public Map<String, Object> actorMessageInbox(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return messagingService.listInboxForActor(user);
    }

    @GetMapping("/api/professionals/workspace/face-requests/{id}/messages")
    public List<Map<String, Object>> actorMessages(@PathVariable("id") Long id, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return messagingService.listMessagesForActor(user, id);
    }

    @PostMapping(value = "/api/professionals/workspace/face-requests/{id}/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> actorPostMessageJson(
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messagingService.postMessageFromActor(user, id, body, null));
    }

    @PostMapping(value = "/api/professionals/workspace/face-requests/{id}/messages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> actorPostMessageMultipart(
            @PathVariable("id") Long id,
            @RequestParam Map<String, String> params,
            @RequestParam(value = "attachmentFile", required = false) MultipartFile attachmentFile,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messagingService.postMessageFromActor(user, id, new LinkedHashMap<>(params), attachmentFile));
    }

    // ==================== CHAT ATTACHMENTS ====================

    @GetMapping("/api/face-requests/chat-files/{fileName}")
    public ResponseEntity<Resource> viewChatAttachment(@PathVariable("fileName") String fileName, HttpServletRequest request) {
        if (request.getSession(false) == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        Resource res = messagingService.loadChatAttachment(fileName);
        MediaType mt = MediaType.APPLICATION_OCTET_STREAM;
        try {
            String ct = Files.probeContentType(res.getFile().toPath());
            if (ct != null) mt = MediaType.parseMediaType(ct);
        } catch (Exception ignored) {}
        return ResponseEntity.ok().contentType(mt).body(res);
    }
}
