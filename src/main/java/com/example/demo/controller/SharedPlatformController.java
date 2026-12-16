package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.example.demo.service.SharedPlatformService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/platform")
public class SharedPlatformController {

    private final SessionAuthService sessionAuthService;
    private final SharedPlatformService sharedService;

    public SharedPlatformController(SessionAuthService sessionAuthService, SharedPlatformService sharedService) {
        this.sessionAuthService = sessionAuthService;
        this.sharedService = sharedService;
    }

    // ==================== NOTIFICATIONS ====================

    @GetMapping("/notifications")
    public Map<String, Object> listNotifications(
            HttpServletRequest request,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "unreadOnly", required = false) Boolean unreadOnly,
            @RequestParam(value = "fromDate", required = false) String fromDate,
            @RequestParam(value = "toDate", required = false) String toDate,
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "30") int size) {
        UserAccount user = sessionAuthService.requireUser(request);
        LocalDate from = (fromDate != null && !fromDate.isBlank()) ? LocalDate.parse(fromDate.trim()) : null;
        LocalDate to = (toDate != null && !toDate.isBlank()) ? LocalDate.parse(toDate.trim()) : null;
        return sharedService.listNotifications(user, category, unreadOnly, from, to, page, size);
    }

    @GetMapping("/notifications/unread-count")
    public Map<String, Object> unreadNotificationCount(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.getUnreadNotificationCount(user);
    }

    @PostMapping("/notifications/{id}/read")
    public Map<String, Object> markNotificationRead(HttpServletRequest request, @PathVariable("id") Long id) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.markNotificationRead(user, id);
    }

    @PostMapping("/notifications/read-all")
    public Map<String, Object> markAllNotificationsRead(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.markAllNotificationsRead(user);
    }

    // ==================== MESSAGING ====================

    @GetMapping("/messages/contacts")
    public List<Map<String, Object>> listContacts(
            HttpServletRequest request,
            @RequestParam(value = "role", required = false) String role,
            @RequestParam(value = "q", required = false) String q) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.listMessagingContacts(user, role, q);
    }

    @GetMapping("/messages/unread-count")
    public Map<String, Object> unreadMessageCount(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.getUnreadMessageCount(user);
    }

    @GetMapping("/messages/conversations")
    public List<Map<String, Object>> listConversations(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.listConversations(user);
    }

    @GetMapping("/messages/with/{partnerId}")
    public List<Map<String, Object>> getConversation(HttpServletRequest request, @PathVariable("partnerId") Long partnerId) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.getConversationWith(user, partnerId);
    }

    @PostMapping("/messages/with/{partnerId}")
    public Map<String, Object> sendMessage(
            HttpServletRequest request,
            @PathVariable("partnerId") Long partnerId,
            @RequestBody Map<String, Object> body) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.sendMessageTo(user, partnerId, body);
    }

    @PostMapping(value = "/messages/with/{partnerId}/attachment", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, Object> sendAttachment(
            HttpServletRequest request,
            @PathVariable("partnerId") Long partnerId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "messageText", required = false, defaultValue = "") String messageText) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.sendAttachmentMessageTo(user, partnerId, messageText, file);
    }

    @GetMapping("/messages/attachment/{messageId}")
    public ResponseEntity<Resource> getAttachment(HttpServletRequest request, @PathVariable("messageId") Long messageId) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.loadChatAttachment(user, messageId);
    }

    // ==================== REVIEWS & RATINGS ====================

    @GetMapping("/reviews")
    public Map<String, Object> listReviews(
            HttpServletRequest request,
            @RequestParam("targetType") String targetType,
            @RequestParam("targetId") Long targetId) {
        sessionAuthService.requireUser(request);
        return sharedService.listReviews(targetType, targetId);
    }

    @GetMapping("/reviews/my")
    public List<Map<String, Object>> listMyReviews(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.listMyReviews(user);
    }

    @PostMapping("/reviews")
    public Map<String, Object> submitReview(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.submitReview(user, body);
    }

    // ==================== SUPPORT TICKETS ====================

    @GetMapping("/support/tickets")
    public List<Map<String, Object>> listTickets(
            HttpServletRequest request,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "category", required = false) String category) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.listSupportTickets(user, status, category);
    }

    @PostMapping("/support/tickets")
    public Map<String, Object> createTicket(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.createSupportTicket(user, body);
    }

    @GetMapping("/support/tickets/{id}")
    public Map<String, Object> getTicket(HttpServletRequest request, @PathVariable("id") Long id) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.getSupportTicket(user, id);
    }

    @PostMapping("/support/tickets/{id}/reply")
    public Map<String, Object> replyToTicket(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.replyToTicket(user, id, body);
    }

    @PatchMapping("/support/tickets/{id}/status")
    public Map<String, Object> updateTicketStatus(
            HttpServletRequest request,
            @PathVariable("id") Long id,
            @RequestBody Map<String, Object> body) {
        UserAccount admin = sessionAuthService.requireUser(request, UserRole.ADMIN);
        return sharedService.updateTicketStatus(admin, id, body);
    }

    // ==================== PROFILE & ACCOUNT PREFERENCES ====================

    @GetMapping("/profile")
    public Map<String, Object> getOwnProfile(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.getOwnProfile(user);
    }

    @PutMapping("/profile")
    public Map<String, Object> updateOwnProfile(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.updateOwnProfile(user, body);
    }

    @PostMapping("/profile/change-password")
    public Map<String, Object> changePassword(HttpServletRequest request, @RequestBody Map<String, Object> body) {
        UserAccount user = sessionAuthService.requireUser(request);
        return sharedService.changeOwnPassword(user, body);
    }
}
