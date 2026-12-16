package com.example.demo.controller;

import com.example.demo.dto.AIChatRequest;
import com.example.demo.dto.AIChatResponse;
import com.example.demo.model.UserAccount;
import com.example.demo.service.AIService;
import com.example.demo.service.SessionAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@CrossOrigin(origins = "*")
public class AIController {

    private final AIService aiService;
    private final SessionAuthService sessionAuthService;

    @Autowired
    public AIController(AIService aiService, SessionAuthService sessionAuthService) {
        this.aiService = aiService;
        this.sessionAuthService = sessionAuthService;
    }

    public AIController(AIService aiService) {
        this(aiService, null);
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return Map.of(
                "configured", aiService.isConfigured(),
                "model", aiService.getModel(),
                "status", "online"
        );
    }

    @GetMapping("/welcome")
    public Map<String, Object> welcome(@RequestParam(name = "pageContext", required = false) String pageContext,
                                       HttpServletRequest httpRequest) {
        UserAccount user = sessionAuthService != null
                ? sessionAuthService.getCurrentUser(httpRequest).orElse(null)
                : null;
        return aiService.buildWelcomeSummary(pageContext, user);
    }

    @PostMapping("/chat")
    public ResponseEntity<AIChatResponse> chat(@RequestBody AIChatRequest request,
                                               HttpServletRequest httpRequest) {
        UserAccount user = sessionAuthService != null
                ? sessionAuthService.getCurrentUser(httpRequest).orElse(null)
                : null;
        return ResponseEntity.ok(aiService.chat(request, user));
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleStatusException(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) status = HttpStatus.INTERNAL_SERVER_ERROR;
        return ResponseEntity.status(status).body(Map.of(
                "error", status.getReasonPhrase(),
                "message", ex.getReason() != null ? ex.getReason() : "Request failed",
                "timestamp", Instant.now().toString()
        ));
    }
}
