package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.PortalBridgeService;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.ChatMessage;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.ChatMessageRepository;
import com.talentplatform.brand.repository.HireRequestRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@RestController
@RequestMapping("/api/professional/brand-chat")
public class ProfessionalBrandChatController {

    private final SessionAuthService sessionAuthService;
    private final PortalBridgeService portalBridgeService;
    private final TalentProfileRepository talentRepo;
    private final BrandProfileRepository brandRepo;
    private final HireRequestRepository hireRequestRepo;
    private final ChatMessageRepository brandChatRepo;

    public ProfessionalBrandChatController(SessionAuthService sessionAuthService,
                                           PortalBridgeService portalBridgeService,
                                           TalentProfileRepository talentRepo,
                                           BrandProfileRepository brandRepo,
                                           HireRequestRepository hireRequestRepo,
                                           @Qualifier("brandChatMessageRepository") ChatMessageRepository brandChatRepo) {
        this.sessionAuthService = sessionAuthService;
        this.portalBridgeService = portalBridgeService;
        this.talentRepo = talentRepo;
        this.brandRepo = brandRepo;
        this.hireRequestRepo = hireRequestRepo;
        this.brandChatRepo = brandChatRepo;
    }

    @GetMapping("/threads")
    public List<Map<String, Object>> listBrandThreads(HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        TalentProfile talent = resolveTalent(me);

        Map<Long, List<ChatMessage>> msgsByBrand = new LinkedHashMap<>();
        for (ChatMessage m : brandChatRepo.findByTalentIdOrderBySentAtDesc(talent.getId())) {
            msgsByBrand.computeIfAbsent(m.getBrandId(), k -> new ArrayList<>()).add(m);
        }

        Set<Long> invitedBrandIds = new LinkedHashSet<>();
        hireRequestRepo.findByTalentIdOrderBySentAtDesc(talent.getId())
                .forEach(r -> invitedBrandIds.add(r.getBrandId()));

        List<Map<String, Object>> result = new ArrayList<>();
        for (BrandProfile b : brandRepo.findAll()) {
            List<ChatMessage> msgs = msgsByBrand.getOrDefault(b.getId(), List.of());
            String brandName = (b.getBrandName() != null && !b.getBrandName().isBlank()) ? b.getBrandName() : "Brand Partner #" + b.getId();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("brandId", b.getId());
            row.put("brandName", brandName);
            row.put("industryCategory", b.getIndustryCategory() == null ? "" : b.getIndustryCategory());
            row.put("invited", invitedBrandIds.contains(b.getId()));
            row.put("messageCount", msgs.size());
            row.put("lastMessage", msgs.isEmpty() ? "" : msgs.get(0).getMessage());
            row.put("lastSentAt", msgs.isEmpty() || msgs.get(0).getSentAt() == null ? "" : msgs.get(0).getSentAt().toString());
            result.add(row);
        }

        result.sort((a, b) -> {
            int c1 = Integer.compare((Integer) b.get("messageCount"), (Integer) a.get("messageCount"));
            if (c1 != 0) return c1;
            return Boolean.compare((Boolean) b.get("invited"), (Boolean) a.get("invited"));
        });
        return result;
    }

    @GetMapping("/{brandId}")
    public List<ChatMessage> getMessages(@PathVariable("brandId") Long brandId, HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        TalentProfile talent = resolveTalent(me);
        return brandChatRepo.findByBrandIdAndTalentIdOrderBySentAtAsc(brandId, talent.getId());
    }

    @PostMapping("/{brandId}")
    @ResponseStatus(HttpStatus.CREATED)
    public ChatMessage sendMessage(@PathVariable("brandId") Long brandId,
                                   @RequestBody Map<String, String> body,
                                   HttpServletRequest request) {
        UserAccount me = sessionAuthService.requireUser(request, UserRole.ACTOR, UserRole.INFLUENCER, UserRole.USER);
        TalentProfile talent = resolveTalent(me);
        if (!brandRepo.existsById(brandId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand not found.");
        }
        String text = body == null ? "" : body.getOrDefault("message", "").trim();
        if (text.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message text is required.");
        }
        ChatMessage msg = new ChatMessage();
        msg.setBrandId(brandId);
        msg.setTalentId(talent.getId());
        msg.setSenderType("TALENT");
        msg.setMessage(text);
        return brandChatRepo.save(msg);
    }

    private TalentProfile resolveTalent(UserAccount me) {
        return talentRepo.findByAccountEmailIgnoreCase(me.getEmail())
                .orElseGet(() -> {
                    TalentProfile tp = new TalentProfile();
                    tp.setAccountEmail(me.getEmail());
                    tp.setFullName(me.getFullName() != null ? me.getFullName() : "Creator");
                    tp.setCategory(me.getProfessionalCategory() != null ? me.getProfessionalCategory() : "Actor");
                    tp.setCity(me.getCity() != null ? me.getCity() : "India");
                    return talentRepo.save(tp);
                });
    }
}
