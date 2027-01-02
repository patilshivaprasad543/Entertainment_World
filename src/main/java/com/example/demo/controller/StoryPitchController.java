package com.example.demo.controller;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.ProductionHouseVerificationService;
import com.example.demo.service.SessionAuthService;
import com.example.demo.service.StoryPitchService;
import in.sp.main.service.FileStorageService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
public class StoryPitchController {

    private final SessionAuthService sessionAuthService;
    private final ProductionHouseVerificationService verificationService;
    private final StoryPitchService storyPitchService;
    private final FileStorageService fileStorageService;

    public StoryPitchController(
            SessionAuthService sessionAuthService,
            ProductionHouseVerificationService verificationService,
            StoryPitchService storyPitchService,
            FileStorageService fileStorageService
    ) {
        this.sessionAuthService = sessionAuthService;
        this.verificationService = verificationService;
        this.storyPitchService = storyPitchService;
        this.fileStorageService = fileStorageService;
    }

    // ==================== WRITER SIDE ====================

    @GetMapping("/api/writer/story-pitches/production-houses")
    public List<Map<String, Object>> browseProductionHouses(
            @RequestParam(required = false) String q,
            HttpServletRequest request
    ) {
        sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return storyPitchService.browseVerifiedProductionHouses(q);
    }

    @GetMapping("/api/writer/story-pitches")
    public List<Map<String, Object>> listMyPitches(HttpServletRequest request) {
        UserAccount writer = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return storyPitchService.listForWriter(writer);
    }

    @PostMapping(value = "/api/writer/story-pitches", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> submitPitchMultipart(
            @RequestParam("productionHouseId") Long productionHouseId,
            @RequestParam("workingTitle") String workingTitle,
            @RequestParam("genre") String genre,
            @RequestParam("language") String language,
            @RequestParam("logline") String logline,
            @RequestParam(value = "shortSynopsis", required = false) String shortSynopsis,
            @RequestParam(value = "pitchDeckFile", required = false) MultipartFile pitchDeckFile,
            HttpServletRequest request
    ) {
        UserAccount writer = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        String url = null;
        String fileName = null;
        if (pitchDeckFile != null && !pitchDeckFile.isEmpty()) {
            url = fileStorageService.store(pitchDeckFile, "story-pitches");
            fileName = pitchDeckFile.getOriginalFilename();
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(storyPitchService.submitPitch(writer, productionHouseId, workingTitle, genre, language, logline, shortSynopsis, url, fileName));
    }

    @PostMapping(value = "/api/writer/story-pitches", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> submitPitchJson(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount writer = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        Long phId = body.get("productionHouseId") != null ? Long.parseLong(String.valueOf(body.get("productionHouseId"))) : null;
        return ResponseEntity.status(HttpStatus.CREATED).body(storyPitchService.submitPitch(
                writer,
                phId,
                body.get("workingTitle") != null ? String.valueOf(body.get("workingTitle")) : null,
                body.get("genre") != null ? String.valueOf(body.get("genre")) : null,
                body.get("language") != null ? String.valueOf(body.get("language")) : null,
                body.get("logline") != null ? String.valueOf(body.get("logline")) : null,
                body.get("shortSynopsis") != null ? String.valueOf(body.get("shortSynopsis")) : null,
                body.get("pitchDeckUrl") != null ? String.valueOf(body.get("pitchDeckUrl")) : null,
                body.get("pitchDeckFileName") != null ? String.valueOf(body.get("pitchDeckFileName")) : null
        ));
    }

    @GetMapping("/api/writer/story-pitches/{id}/messages")
    public List<Map<String, Object>> listWriterMessages(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        UserAccount writer = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        return storyPitchService.listMessagesForWriter(writer, id);
    }

    @PostMapping("/api/writer/story-pitches/{id}/messages")
    public ResponseEntity<Map<String, Object>> postWriterMessage(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount writer = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        String text = body != null ? body.getOrDefault("messageText", body.get("body")) : "";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(storyPitchService.postMessageAsWriter(writer, id, text));
    }

    // ==================== PRODUCTION HOUSE SIDE ====================

    @GetMapping("/api/production-house/story-pitches")
    public List<Map<String, Object>> listPhPitches(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        return storyPitchService.listForProductionHouse(ph);
    }

    @PostMapping("/api/production-house/story-pitches/{id}/respond")
    public Map<String, Object> respondToPitch(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        return storyPitchService.respondAsProductionHouse(
                ph, id, body != null ? body.get("action") : "", body != null ? body.get("declineNote") : "");
    }

    @GetMapping("/api/production-house/story-pitches/{id}/messages")
    public List<Map<String, Object>> listPhMessages(
            @PathVariable("id") Long id,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        return storyPitchService.listMessagesForPh(ph, id);
    }

    @PostMapping("/api/production-house/story-pitches/{id}/messages")
    public ResponseEntity<Map<String, Object>> postPhMessage(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE, UserRole.ADMIN);
        ProductionHouse ph = verificationService.requireForUser(user);
        String text = body != null ? body.getOrDefault("messageText", body.get("body")) : "";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(storyPitchService.postMessageAsPh(ph, user, id, text));
    }
}
