package com.example.demo.service;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.StoryPitchMessage;
import com.example.demo.model.StoryPitchRequest;
import com.example.demo.model.UserAccount;
import com.example.demo.repository.ProductionHouseRepository;
import com.example.demo.repository.StoryPitchMessageRepository;
import com.example.demo.repository.StoryPitchRequestRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class StoryPitchService {

    private final StoryPitchRequestRepository reqRepo;
    private final StoryPitchMessageRepository msgRepo;
    private final ProductionHouseRepository phRepo;

    public StoryPitchService(
            StoryPitchRequestRepository reqRepo,
            StoryPitchMessageRepository msgRepo,
            ProductionHouseRepository phRepo
    ) {
        this.reqRepo = reqRepo;
        this.msgRepo = msgRepo;
        this.phRepo = phRepo;
    }

    public List<Map<String, Object>> browseVerifiedProductionHouses(String q) {
        String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        return phRepo.findAllByOrderBySubmittedAtDescIdDesc().stream()
                .filter(ph -> "APPROVED".equalsIgnoreCase(ph.getVerificationStatus()) && !ph.isSuspended())
                .filter(ph -> query.isEmpty() || (ph.getCompanyName() + " " + safe(ph.getCity()) + " " + safe(ph.getDescription())).toLowerCase(Locale.ROOT).contains(query))
                .sorted((a, b) -> Boolean.compare(b.isMainProductionHouse(), a.isMainProductionHouse()))
                .map(ph -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", ph.getId());
                    m.put("companyName", ph.getCompanyName());
                    m.put("companyType", ph.getCompanyType());
                    m.put("city", ph.getCity());
                    m.put("state", ph.getState());
                    m.put("description", ph.getDescription());
                    m.put("logoUrl", ph.getLogoUrl());
                    m.put("verified", true);
                    m.put("mainProductionHouse", ph.isMainProductionHouse());
                    return m;
                })
                .toList();
    }

    @Transactional
    public Map<String, Object> submitPitch(
            UserAccount writer,
            Long productionHouseId,
            String workingTitle,
            String genre,
            String language,
            String logline,
            String shortSynopsis,
            String pitchDeckUrl,
            String pitchDeckFileName
    ) {
        if (productionHouseId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "productionHouseId is required");
        }
        ProductionHouse ph = phRepo.findById(productionHouseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production house not found"));
        if (!"APPROVED".equalsIgnoreCase(ph.getVerificationStatus()) || ph.isSuspended()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can only pitch to verified production houses");
        }
        String title = requireNonBlank(workingTitle, "workingTitle", 220);
        String g = requireNonBlank(genre, "genre", 80);
        String lang = requireNonBlank(language, "language", 80);
        String ll = requireNonBlank(logline, "logline", 500);

        StoryPitchRequest req = new StoryPitchRequest();
        req.setWriterUserId(writer.getId());
        req.setWriterName(writer.getFullName());
        req.setWriterEmail(writer.getEmail());
        req.setProductionHouseId(ph.getId());
        req.setWorkingTitle(title);
        req.setGenre(g);
        req.setLanguage(lang);
        req.setLogline(ll);
        req.setShortSynopsis(trimTo(shortSynopsis, 5000));
        req.setPitchDeckUrl(trimTo(pitchDeckUrl, 500));
        req.setPitchDeckFileName(trimTo(pitchDeckFileName, 260));
        req.setStatus("SUBMITTED");
        LocalDateTime now = LocalDateTime.now();
        req.setSubmittedAt(now);
        req.setUpdatedAt(now);
        return toMap(reqRepo.save(req));
    }

    public List<Map<String, Object>> listForWriter(UserAccount writer) {
        return reqRepo.findByWriterUserIdOrderBySubmittedAtDescIdDesc(writer.getId()).stream()
                .map(this::toMap)
                .toList();
    }

    public List<Map<String, Object>> listForProductionHouse(ProductionHouse ph) {
        return reqRepo.findByProductionHouseIdOrderBySubmittedAtDescIdDesc(ph.getId()).stream()
                .map(this::toMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> respondAsProductionHouse(ProductionHouse ph, Long id, String action, String declineNote) {
        StoryPitchRequest req = reqRepo.findByIdAndProductionHouseId(id, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Story pitch request not found"));
        String act = action == null ? "" : action.trim().toUpperCase(Locale.ROOT);
        if ("ACCEPT".equals(act) || "ACCEPTED".equals(act)) {
            req.setStatus("ACCEPTED");
        } else if ("DECLINE".equals(act) || "DECLINED".equals(act)) {
            req.setStatus("DECLINED");
            req.setDeclineNote(trimTo(declineNote, 1000));
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be ACCEPT or DECLINE");
        }
        req.setUpdatedAt(LocalDateTime.now());
        return toMap(reqRepo.save(req));
    }

    public List<Map<String, Object>> listMessagesForWriter(UserAccount writer, Long pitchId) {
        StoryPitchRequest req = reqRepo.findByIdAndWriterUserId(pitchId, writer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Story pitch request not found"));
        requireAccepted(req);
        return msgRepo.findByPitchRequestIdOrderByCreatedAtAscIdAsc(req.getId()).stream()
                .map(this::toMsgMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> postMessageAsWriter(UserAccount writer, Long pitchId, String text) {
        StoryPitchRequest req = reqRepo.findByIdAndWriterUserId(pitchId, writer.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Story pitch request not found"));
        requireAccepted(req);
        return saveMessage(req.getId(), writer.getId(), "WRITER", writer.getFullName(), text);
    }

    public List<Map<String, Object>> listMessagesForPh(ProductionHouse ph, Long pitchId) {
        StoryPitchRequest req = reqRepo.findByIdAndProductionHouseId(pitchId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Story pitch request not found"));
        requireAccepted(req);
        return msgRepo.findByPitchRequestIdOrderByCreatedAtAscIdAsc(req.getId()).stream()
                .map(this::toMsgMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> postMessageAsPh(ProductionHouse ph, UserAccount phUser, Long pitchId, String text) {
        StoryPitchRequest req = reqRepo.findByIdAndProductionHouseId(pitchId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Story pitch request not found"));
        requireAccepted(req);
        return saveMessage(req.getId(), phUser.getId(), "PRODUCTION_HOUSE", ph.getCompanyName(), text);
    }

    private void requireAccepted(StoryPitchRequest req) {
        if (!"ACCEPTED".equalsIgnoreCase(req.getStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chat unlocks once the production house accepts this story pitch");
        }
    }

    private Map<String, Object> saveMessage(Long pitchId, Long senderId, String senderRole, String senderName, String text) {
        String clean = requireNonBlank(text, "messageText", 3000);
        StoryPitchMessage msg = new StoryPitchMessage();
        msg.setPitchRequestId(pitchId);
        msg.setSenderUserId(senderId);
        msg.setSenderRole(senderRole);
        msg.setSenderName(senderName);
        msg.setMessageText(clean);
        msg.setCreatedAt(LocalDateTime.now());
        return toMsgMap(msgRepo.save(msg));
    }

    private Map<String, Object> toMap(StoryPitchRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("writerUserId", r.getWriterUserId());
        m.put("writerName", r.getWriterName());
        m.put("writerEmail", r.getWriterEmail());
        m.put("productionHouseId", r.getProductionHouseId());
        m.put("workingTitle", r.getWorkingTitle());
        m.put("genre", r.getGenre());
        m.put("language", r.getLanguage());
        m.put("logline", r.getLogline());
        m.put("shortSynopsis", r.getShortSynopsis());
        m.put("pitchDeckUrl", r.getPitchDeckUrl());
        m.put("pitchDeckFileName", r.getPitchDeckFileName());
        m.put("status", r.getStatus());
        m.put("declineNote", r.getDeclineNote());
        m.put("submittedAt", r.getSubmittedAt());
        m.put("updatedAt", r.getUpdatedAt());
        phRepo.findById(r.getProductionHouseId()).ifPresent(ph -> {
            m.put("productionHouseName", ph.getCompanyName());
            m.put("productionHouseCity", ph.getCity());
        });
        return m;
    }

    private Map<String, Object> toMsgMap(StoryPitchMessage msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", msg.getId());
        m.put("pitchRequestId", msg.getPitchRequestId());
        m.put("senderUserId", msg.getSenderUserId());
        m.put("senderRole", msg.getSenderRole());
        m.put("senderName", msg.getSenderName());
        m.put("messageText", msg.getMessageText());
        m.put("createdAt", msg.getCreatedAt());
        return m;
    }

    private static String safe(String s) { return s == null ? "" : s; }
    private static String trimTo(String s, int max) {
        if (s == null) return null;
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }
    private static String requireNonBlank(String s, String field, int max) {
        if (s == null || s.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " is required");
        }
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }
}
