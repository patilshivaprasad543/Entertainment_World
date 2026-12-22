package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.service.NotificationService;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class FaceRequestMessagingService {

    public static final Path CHAT_ATTACHMENTS_DIR = Paths.get("uploads", "face-request-chat").toAbsolutePath().normalize();
    private static final Set<String> ALLOWED_EXT = Set.of("pdf", "jpg", "jpeg", "png", "mp4", "webm", "mov");
    private static final long MAX_ATTACHMENT_BYTES = 25L * 1024L * 1024L;

    private final FaceRequestRepository faceRequestRepo;
    private final MessageThreadRepository threadRepo;
    private final MessageRepository messageRepo;
    private final CastingCharacterRepository charRepo;
    private final PaymentRequestRepository paymentRequestRepo;
    private final ArtistProfileRepository artistRepo;
    private final AuditionRepository auditionRepo;
    private final AuditionInviteRepository inviteRepo;
    private final CastingCallApplicationRepository applicationRepo;
    private final BookingOfferRepository offerRepo;
    private final ProductionHouseVerificationService phVerificationService;
    private final NotificationService companyNotifService;

    public FaceRequestMessagingService(
            FaceRequestRepository faceRequestRepo,
            MessageThreadRepository threadRepo,
            MessageRepository messageRepo,
            CastingCharacterRepository charRepo,
            PaymentRequestRepository paymentRequestRepo,
            ArtistProfileRepository artistRepo,
            AuditionRepository auditionRepo,
            AuditionInviteRepository inviteRepo,
            CastingCallApplicationRepository applicationRepo,
            BookingOfferRepository offerRepo,
            ProductionHouseVerificationService phVerificationService,
            NotificationService companyNotifService
    ) {
        this.faceRequestRepo = faceRequestRepo;
        this.threadRepo = threadRepo;
        this.messageRepo = messageRepo;
        this.charRepo = charRepo;
        this.paymentRequestRepo = paymentRequestRepo;
        this.artistRepo = artistRepo;
        this.auditionRepo = auditionRepo;
        this.inviteRepo = inviteRepo;
        this.applicationRepo = applicationRepo;
        this.offerRepo = offerRepo;
        this.phVerificationService = phVerificationService;
        this.companyNotifService = companyNotifService;
    }

    // ==================== THREAD LIFECYCLE ====================

    @Transactional
    public MessageThread ensurePcCcThread(FaceRequest fr) {
        MessageThread thread = threadRepo.findFirstByFaceRequestIdAndThreadType(fr.getId(), "PC_CC")
                .orElseGet(() -> {
                    MessageThread nt = new MessageThread();
                    nt.setFaceRequest(fr);
                    nt.setThreadType("PC_CC");
                    nt.setSubject(fr.getProjectName() + " (" + fr.getRequestCode() + ")");
                    nt.setReadOnly(isTerminalStatus(fr.getStatus()));
                    nt.setLastMessageAt(LocalDateTime.now());
                    return threadRepo.save(nt);
                });
        boolean terminal = isTerminalStatus(fr.getStatus());
        if (thread.isReadOnly() != terminal) {
            thread.setReadOnly(terminal);
            thread = threadRepo.save(thread);
        }
        return thread;
    }

    @Transactional
    public MessageThread ensureCcActorThread(FaceRequest fr, ArtistProfile artist) {
        MessageThread thread = threadRepo.findFirstByFaceRequestIdAndThreadTypeAndArtistId(fr.getId(), "CC_ACTOR", artist.getId())
                .orElseGet(() -> {
                    MessageThread nt = new MessageThread();
                    nt.setFaceRequest(fr);
                    nt.setThreadType("CC_ACTOR");
                    nt.setArtistId(artist.getId());
                    nt.setSubject(fr.getProjectName() + " — " + artist.getFullName());
                    nt.setReadOnly(isTerminalStatus(fr.getStatus()));
                    nt.setLastMessageAt(LocalDateTime.now());
                    return threadRepo.save(nt);
                });
        boolean terminal = isTerminalStatus(fr.getStatus());
        if (thread.isReadOnly() != terminal) {
            thread.setReadOnly(terminal);
            thread = threadRepo.save(thread);
        }
        return thread;
    }

    @Transactional
    public Message postSystemMessage(FaceRequest fr, String bodyText) {
        if (fr == null || bodyText == null || bodyText.isBlank()) return null;
        MessageThread thread = ensurePcCcThread(fr);
        LocalDateTime now = LocalDateTime.now();

        Message m = new Message();
        m.setFaceRequest(fr);
        m.setThreadId(thread.getId());
        m.setSenderRole("SYSTEM");
        m.setRecipientRole("ALL");
        m.setSenderName("Workflow System");
        m.setBody(bodyText.trim());
        m.setSystemMessage(true);
        m.setReadByRecipient(false);
        m.setSentAt(now);
        m = messageRepo.save(m);

        thread.setLastMessageAt(now);
        thread.setLastMessagePreview(truncate(bodyText.trim(), 160));
        thread.setReadOnly(isTerminalStatus(fr.getStatus()));
        thread.setPcUnreadCount(thread.getPcUnreadCount() + 1);
        thread.setCcUnreadCount(thread.getCcUnreadCount() + 1);
        threadRepo.save(thread);
        return m;
    }

    // ==================== INBOX VIEWS ====================

    @Transactional(readOnly = true)
    public Map<String, Object> listInboxForProductionHouse(UserAccount phUser, String q, String statusFilter) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        List<FaceRequest> reqs = faceRequestRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId());
        List<Map<String, Object>> items = new ArrayList<>();
        int totalUnread = 0;

        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        String stFilter = statusFilter == null ? "ALL" : statusFilter.trim().toUpperCase(Locale.ROOT);

        for (FaceRequest fr : reqs) {
            if (!"ALL".equals(stFilter) && !stFilter.equalsIgnoreCase(fr.getStatus())) continue;
            if (!needle.isEmpty() && !fr.getProjectName().toLowerCase(Locale.ROOT).contains(needle)
                    && !fr.getRequestCode().toLowerCase(Locale.ROOT).contains(needle)
                    && !fr.getCastingCompany().getCompanyName().toLowerCase(Locale.ROOT).contains(needle)) {
                continue;
            }
            MessageThread t = threadRepo.findFirstByFaceRequestIdAndThreadType(fr.getId(), "PC_CC").orElse(null);
            int unread = t != null ? t.getPcUnreadCount() : countLegacyUnread(fr.getId(), "PRODUCTION_HOUSE");
            totalUnread += unread;
            items.add(toInboxRow(fr, t, "PC_CC", unread, fr.getCastingCompany().getCompanyName(),
                    fr.getCastingCompany().getCity(), null, null));
        }
        return Map.of("threads", items, "unreadTotal", totalUnread);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listInboxForCastingCompany(CastingCompany cc, String q, String statusFilter, String threadTypeFilter) {
        List<FaceRequest> reqs = faceRequestRepo.findByCastingCompanyIdOrderByCreatedAtDescIdDesc(cc.getId());
        List<Map<String, Object>> items = new ArrayList<>();
        int totalUnread = 0;

        String needle = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        String stFilter = statusFilter == null ? "ALL" : statusFilter.trim().toUpperCase(Locale.ROOT);
        String typeFilter = threadTypeFilter == null ? "ALL" : threadTypeFilter.trim().toUpperCase(Locale.ROOT);

        for (FaceRequest fr : reqs) {
            if (!"ALL".equals(stFilter) && !stFilter.equalsIgnoreCase(fr.getStatus())) continue;
            if ("ALL".equals(typeFilter) || "PC_CC".equals(typeFilter)) {
                if (needle.isEmpty() || fr.getProjectName().toLowerCase(Locale.ROOT).contains(needle)
                        || fr.getRequestCode().toLowerCase(Locale.ROOT).contains(needle)
                        || fr.getProductionHouse().getCompanyName().toLowerCase(Locale.ROOT).contains(needle)) {
                    MessageThread t = threadRepo.findFirstByFaceRequestIdAndThreadType(fr.getId(), "PC_CC").orElse(null);
                    int unread = t != null ? t.getCcUnreadCount() : countLegacyUnread(fr.getId(), "CASTING_COMPANY");
                    totalUnread += unread;
                    items.add(toInboxRow(fr, t, "PC_CC", unread, fr.getProductionHouse().getCompanyName(),
                            fr.getProductionHouse().getCity(), null, null));
                }
            }
            if ("ALL".equals(typeFilter) || "CC_ACTOR".equals(typeFilter)) {
                Set<Long> involvedArtists = collectInvolvedArtistIds(fr.getId());
                for (Long artistId : involvedArtists) {
                    ArtistProfile a = artistRepo.findById(artistId).orElse(null);
                    if (a == null) continue;
                    if (!needle.isEmpty() && !a.getFullName().toLowerCase(Locale.ROOT).contains(needle)
                            && !fr.getProjectName().toLowerCase(Locale.ROOT).contains(needle)) continue;
                    MessageThread t = threadRepo.findFirstByFaceRequestIdAndThreadTypeAndArtistId(fr.getId(), "CC_ACTOR", artistId).orElse(null);
                    int unread = t != null ? t.getCcUnreadCount() : 0;
                    totalUnread += unread;
                    items.add(toInboxRow(fr, t, "CC_ACTOR", unread, a.getFullName(), a.getCity(), a.getId(), a.getFullName()));
                }
            }
        }
        return Map.of("threads", items, "unreadTotal", totalUnread);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listInboxForActor(UserAccount actorUser) {
        List<Long> artistIds = findArtistIds(actorUser);
        if (artistIds.isEmpty()) {
            return Map.of("threads", List.of(), "unreadTotal", 0);
        }
        Set<Long> faceRequestIds = new LinkedHashSet<>();
        auditionRepo.findByArtistIdInOrderByCreatedAtDescIdDesc(artistIds).forEach(a -> faceRequestIds.add(a.getFaceRequest().getId()));
        inviteRepo.findByArtistIdInOrderByCreatedAtDescIdDesc(artistIds).forEach(i -> faceRequestIds.add(i.getFaceRequest().getId()));
        applicationRepo.findByArtistIdInOrderByAppliedAtDescIdDesc(artistIds).forEach(ap -> faceRequestIds.add(ap.getFaceRequest().getId()));
        offerRepo.findByArtistIdInOrderBySentAtDescIdDesc(artistIds).forEach(o -> faceRequestIds.add(o.getFaceRequest().getId()));

        Long primaryArtistId = artistIds.get(0);
        List<Map<String, Object>> items = new ArrayList<>();
        int totalUnread = 0;

        for (Long reqId : faceRequestIds) {
            FaceRequest fr = faceRequestRepo.findById(reqId).orElse(null);
            if (fr == null) continue;
            MessageThread t = null;
            Long matchedArtist = primaryArtistId;
            for (Long aid : artistIds) {
                Optional<MessageThread> opt = threadRepo.findFirstByFaceRequestIdAndThreadTypeAndArtistId(reqId, "CC_ACTOR", aid);
                if (opt.isPresent()) {
                    t = opt.get();
                    matchedArtist = aid;
                    break;
                }
            }
            int unread = t != null ? t.getActorUnreadCount() : 0;
            totalUnread += unread;
            items.add(toInboxRow(fr, t, "CC_ACTOR", unread, fr.getCastingCompany().getCompanyName(),
                    fr.getCastingCompany().getCity(), matchedArtist, null));
        }
        return Map.of("threads", items, "unreadTotal", totalUnread);
    }

    // ==================== THREAD MESSAGES & MARK READ ====================

    @Transactional
    public List<Map<String, Object>> listMessagesForProductionHouse(UserAccount phUser, Long requestId) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        FaceRequest fr = faceRequestRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        MessageThread thread = ensurePcCcThread(fr);

        List<Message> msgs = messageRepo.findByFaceRequestIdAndArtistIdIsNullOrderBySentAtAscIdAsc(fr.getId());
        markMessagesRead(msgs, "PRODUCTION_HOUSE", thread);
        return msgs.stream().map(this::toMessageMap).toList();
    }

    private static final java.util.regex.Pattern EMAIL_PATTERN = java.util.regex.Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final java.util.regex.Pattern PHONE_PATTERN = java.util.regex.Pattern.compile("(\\+?\\d[\\d\\s\\-().]{7,}\\d)");

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ShortlistedProfileRepository shortlistRepo;

    private void enforceNoContactLeakBeforeRelease(FaceRequest fr, Map<String, Object> payload) {
        if (fr == null || payload == null) return;
        String body = payload.get("body") != null ? String.valueOf(payload.get("body")) : "";
        if (body.isBlank()) return;
        boolean hasEmail = EMAIL_PATTERN.matcher(body).find();
        boolean hasPhone = PHONE_PATTERN.matcher(body).find();
        if (!hasEmail && !hasPhone) return;
        // Allow contact sharing in PC-CC chat only if at least one candidate has already been released on this Face Request
        boolean anyReleased = shortlistRepo != null && shortlistRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(fr.getId()).stream()
                .anyMatch(ShortlistedProfile::isContactReleased);
        if (!anyReleased) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Sharing phone numbers or email addresses in messages is blocked before contact release is approved (actor consent + verified Contact Release Fee payment).");
        }
    }

    @Transactional
    public Map<String, Object> postMessageFromProductionHouse(
            UserAccount phUser, Long requestId, Map<String, Object> payload, MultipartFile attachmentFile
    ) {
        ProductionHouse ph = phVerificationService.requireForUser(phUser);
        FaceRequest fr = faceRequestRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        enforceNotReadOnly(fr);
        enforceNoContactLeakBeforeRelease(fr, payload);

        MessageThread thread = ensurePcCcThread(fr);
        Message saved = createAndSaveMessage(fr, thread, "PRODUCTION_HOUSE", "CASTING_COMPANY", null,
                ph.getCompanyName(), payload, attachmentFile);

        thread.setLastMessageAt(saved.getSentAt());
        thread.setLastMessagePreview(buildPreview(saved));
        thread.setCcUnreadCount(thread.getCcUnreadCount() + 1);
        threadRepo.save(thread);

        companyNotifService.notifyCompany(
                fr.getCastingCompany().getId(),
                fr.getCastingCompany().getCompanyEmail(),
                "New Message on " + fr.getProjectName(),
                ph.getCompanyName() + ": " + buildPreview(saved)
        );
        return toMessageMap(saved);
    }

    @Transactional
    public List<Map<String, Object>> listMessagesForCastingCompany(CastingCompany cc, Long requestId, Long artistId) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        if (artistId != null) {
            ArtistProfile artist = artistRepo.findById(artistId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Actor not found."));
            MessageThread thread = ensureCcActorThread(fr, artist);
            List<Message> msgs = messageRepo.findByFaceRequestIdAndArtistIdOrderBySentAtAscIdAsc(fr.getId(), artistId);
            markMessagesRead(msgs, "CASTING_COMPANY", thread);
            return msgs.stream().map(this::toMessageMap).toList();
        }
        MessageThread thread = ensurePcCcThread(fr);
        List<Message> msgs = messageRepo.findByFaceRequestIdAndArtistIdIsNullOrderBySentAtAscIdAsc(fr.getId());
        markMessagesRead(msgs, "CASTING_COMPANY", thread);
        return msgs.stream().map(this::toMessageMap).toList();
    }

    @Transactional
    public Map<String, Object> postMessageFromCastingCompany(
            CastingCompany cc, Long requestId, Long artistId, Map<String, Object> payload, MultipartFile attachmentFile
    ) {
        FaceRequest fr = faceRequestRepo.findByIdAndCastingCompanyId(requestId, cc.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        enforceNotReadOnly(fr);

        if (artistId != null) {
            ArtistProfile artist = artistRepo.findById(artistId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Actor not found."));
            MessageThread thread = ensureCcActorThread(fr, artist);
            Message saved = createAndSaveMessage(fr, thread, "CASTING_COMPANY", "ACTOR", artist.getId(),
                    cc.getCompanyName(), payload, attachmentFile);
            thread.setLastMessageAt(saved.getSentAt());
            thread.setLastMessagePreview(buildPreview(saved));
            thread.setActorUnreadCount(thread.getActorUnreadCount() + 1);
            threadRepo.save(thread);

            companyNotifService.notifyActor(
                    artist,
                    "Message from " + cc.getCompanyName() + " (" + fr.getProjectName() + ")",
                    buildPreview(saved),
                    "CASTING_MESSAGE",
                    fr.getId()
            );
            return toMessageMap(saved);
        }

        MessageThread thread = ensurePcCcThread(fr);
        enforceNoContactLeakBeforeRelease(fr, payload);
        Message saved = createAndSaveMessage(fr, thread, "CASTING_COMPANY", "PRODUCTION_HOUSE", null,
                cc.getCompanyName(), payload, attachmentFile);
        thread.setLastMessageAt(saved.getSentAt());
        thread.setLastMessagePreview(buildPreview(saved));
        thread.setPcUnreadCount(thread.getPcUnreadCount() + 1);
        threadRepo.save(thread);

        phVerificationService.notifyProductionHouse(
                fr.getProductionHouse(),
                "Message from " + cc.getCompanyName(),
                fr.getProjectName() + ": " + buildPreview(saved),
                "FACE_REQUEST_MESSAGE",
                fr.getId()
        );
        return toMessageMap(saved);
    }

    @Transactional
    public List<Map<String, Object>> listMessagesForActor(UserAccount actorUser, Long requestId) {
        List<Long> artistIds = findArtistIds(actorUser);
        if (artistIds.isEmpty()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Actor profile not found.");
        FaceRequest fr = faceRequestRepo.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        ArtistProfile artist = resolveActorParticipation(fr.getId(), artistIds);

        MessageThread thread = ensureCcActorThread(fr, artist);
        List<Message> msgs = messageRepo.findByFaceRequestIdAndArtistIdOrderBySentAtAscIdAsc(fr.getId(), artist.getId());
        markMessagesRead(msgs, "ACTOR", thread);
        return msgs.stream().map(this::toMessageMap).toList();
    }

    @Transactional
    public Map<String, Object> postMessageFromActor(
            UserAccount actorUser, Long requestId, Map<String, Object> payload, MultipartFile attachmentFile
    ) {
        List<Long> artistIds = findArtistIds(actorUser);
        if (artistIds.isEmpty()) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Actor profile not found.");
        FaceRequest fr = faceRequestRepo.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        enforceNotReadOnly(fr);
        ArtistProfile artist = resolveActorParticipation(fr.getId(), artistIds);

        // Professionals ONLY message Casting Company (never Production House directly!)
        MessageThread thread = ensureCcActorThread(fr, artist);
        Message saved = createAndSaveMessage(fr, thread, "ACTOR", "CASTING_COMPANY", artist.getId(),
                artist.getFullName(), payload, attachmentFile);
        thread.setLastMessageAt(saved.getSentAt());
        thread.setLastMessagePreview(buildPreview(saved));
        thread.setCcUnreadCount(thread.getCcUnreadCount() + 1);
        threadRepo.save(thread);

        companyNotifService.notifyCompany(
                fr.getCastingCompany().getId(),
                fr.getCastingCompany().getCompanyEmail(),
                "Actor Message (" + fr.getProjectName() + ")",
                artist.getFullName() + ": " + buildPreview(saved)
        );
        return toMessageMap(saved);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listAllThreadsForAdminDispute(Long requestId) {
        FaceRequest fr = faceRequestRepo.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Face Request not found."));
        return messageRepo.findByFaceRequestIdOrderBySentAtAscIdAsc(fr.getId()).stream()
                .map(this::toMessageMap)
                .toList();
    }

    public Resource loadChatAttachment(String fileName) {
        if (fileName == null || fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file name.");
        }
        try {
            Path p = CHAT_ATTACHMENTS_DIR.resolve(fileName).normalize();
            if (!p.startsWith(CHAT_ATTACHMENTS_DIR) || !Files.exists(p)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Attachment not found.");
            }
            return new UrlResource(p.toUri());
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read attachment.");
        }
    }

    // ==================== INTERNAL HELPERS ====================

    private Message createAndSaveMessage(
            FaceRequest fr,
            MessageThread thread,
            String senderRole,
            String recipientRole,
            Long artistId,
            String senderName,
            Map<String, Object> payload,
            MultipartFile attachmentFile
    ) {
        String bodyText = payload != null && payload.get("body") != null ? String.valueOf(payload.get("body")).trim() : "";
        String videoLink = payload != null && payload.get("videoLink") != null ? String.valueOf(payload.get("videoLink")).trim() : "";
        String attachmentUrl = null;
        String attachmentName = null;
        String attachmentType = null;

        if (attachmentFile != null && !attachmentFile.isEmpty()) {
            String[] stored = storeChatAttachment(attachmentFile);
            attachmentUrl = stored[0];
            attachmentName = stored[1];
            attachmentType = stored[2];
        } else if (!videoLink.isBlank()) {
            attachmentUrl = videoLink;
            attachmentName = "Video Link";
            attachmentType = "VIDEO_LINK";
        }

        if (bodyText.isBlank() && attachmentUrl == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message text, attachment, or video link is required.");
        }

        Long linkedCharId = parseLongOrNull(payload != null ? payload.get("characterId") : null);
        String linkedCharName = null;
        if (linkedCharId != null) {
            linkedCharName = charRepo.findByIdAndFaceRequestId(linkedCharId, fr.getId())
                    .map(CastingCharacter::getName).orElse(null);
        }
        Long linkedPrId = parseLongOrNull(payload != null ? payload.get("paymentRequestId") : null);
        String linkedPrCode = null;
        if (linkedPrId != null) {
            linkedPrCode = paymentRequestRepo.findById(linkedPrId)
                    .filter(pr -> Objects.equals(pr.getFaceRequestId(), fr.getId()))
                    .map(PaymentRequest::getPaymentRequestCode).orElse(null);
        }

        Message m = new Message();
        m.setFaceRequest(fr);
        m.setThreadId(thread.getId());
        m.setSenderRole(senderRole);
        m.setRecipientRole(recipientRole);
        m.setArtistId(artistId);
        m.setSenderName(senderName);
        m.setBody(bodyText.isBlank() ? (attachmentType != null ? "Shared " + attachmentType + ": " + attachmentName : "") : bodyText);
        m.setSystemMessage(false);
        m.setAttachmentUrl(attachmentUrl);
        m.setAttachmentName(attachmentName);
        m.setAttachmentType(attachmentType);
        m.setVideoLink(videoLink.isBlank() ? null : videoLink);
        m.setLinkedCharacterId(linkedCharName != null ? linkedCharId : null);
        m.setLinkedCharacterName(linkedCharName);
        m.setLinkedPaymentRequestId(linkedPrCode != null ? linkedPrId : null);
        m.setLinkedPaymentCode(linkedPrCode);
        m.setReadByRecipient(false);
        m.setSentAt(LocalDateTime.now());
        return messageRepo.save(m);
    }

    private void markMessagesRead(List<Message> msgs, String readerRole, MessageThread thread) {
        LocalDateTime now = LocalDateTime.now();
        boolean changed = false;
        for (Message m : msgs) {
            if (!m.isReadByRecipient() && !readerRole.equalsIgnoreCase(m.getSenderRole())) {
                m.setReadByRecipient(true);
                m.setReadAt(now);
                messageRepo.save(m);
                changed = true;
            }
        }
        if (thread != null) {
            if ("PRODUCTION_HOUSE".equalsIgnoreCase(readerRole) && (thread.getPcUnreadCount() > 0 || changed)) {
                thread.setPcUnreadCount(0);
                threadRepo.save(thread);
            } else if ("CASTING_COMPANY".equalsIgnoreCase(readerRole) && (thread.getCcUnreadCount() > 0 || changed)) {
                thread.setCcUnreadCount(0);
                threadRepo.save(thread);
            } else if ("ACTOR".equalsIgnoreCase(readerRole) && (thread.getActorUnreadCount() > 0 || changed)) {
                thread.setActorUnreadCount(0);
                threadRepo.save(thread);
            }
        }
    }

    private void enforceNotReadOnly(FaceRequest fr) {
        if (isTerminalStatus(fr.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This message thread is read-only because the Face Request is " + fr.getStatus() + ".");
        }
    }

    private boolean isTerminalStatus(String status) {
        String s = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        return "COMPLETED".equals(s) || "CANCELLED".equals(s);
    }

    private int countLegacyUnread(Long reqId, String readerRole) {
        return (int) messageRepo.findByFaceRequestIdAndArtistIdIsNullOrderBySentAtAscIdAsc(reqId).stream()
                .filter(m -> !m.isReadByRecipient() && !readerRole.equalsIgnoreCase(m.getSenderRole()))
                .count();
    }

    private Set<Long> collectInvolvedArtistIds(Long faceRequestId) {
        Set<Long> ids = new LinkedHashSet<>();
        auditionRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(faceRequestId).forEach(a -> ids.add(a.getArtist().getId()));
        inviteRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(faceRequestId).forEach(i -> ids.add(i.getArtist().getId()));
        applicationRepo.findByFaceRequestIdOrderByAppliedAtDescIdDesc(faceRequestId).forEach(ap -> ids.add(ap.getArtist().getId()));
        offerRepo.findByFaceRequestIdOrderBySentAtDescIdDesc(faceRequestId).forEach(o -> ids.add(o.getArtist().getId()));
        return ids;
    }

    private ArtistProfile resolveActorParticipation(Long faceRequestId, List<Long> artistIds) {
        for (Long aid : artistIds) {
            boolean participating = auditionRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(faceRequestId).stream()
                    .anyMatch(a -> Objects.equals(a.getArtist().getId(), aid))
                    || inviteRepo.findByFaceRequestIdOrderByCreatedAtDescIdDesc(faceRequestId).stream()
                    .anyMatch(i -> Objects.equals(i.getArtist().getId(), aid))
                    || applicationRepo.findByFaceRequestIdOrderByAppliedAtDescIdDesc(faceRequestId).stream()
                    .anyMatch(ap -> Objects.equals(ap.getArtist().getId(), aid))
                    || offerRepo.findByFaceRequestIdOrderBySentAtDescIdDesc(faceRequestId).stream()
                    .anyMatch(o -> Objects.equals(o.getArtist().getId(), aid));
            if (participating) {
                return artistRepo.findById(aid).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Actor not found."));
            }
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only message Casting Companies for your own auditions or bookings.");
    }

    private List<Long> findArtistIds(UserAccount actorUser) {
        if (actorUser == null || actorUser.getEmail() == null) return List.of();
        return artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(actorUser.getEmail().trim())
                .stream().map(ArtistProfile::getId).toList();
    }

    private String[] storeChatAttachment(MultipartFile file) {
        if (file.getSize() > MAX_ATTACHMENT_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chat attachment exceeds 25 MB limit.");
        }
        String orig = file.getOriginalFilename() == null ? "attachment" : Path.of(file.getOriginalFilename()).getFileName().toString();
        String ext = orig.contains(".") ? orig.substring(orig.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
        if (!ALLOWED_EXT.contains(ext)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supported chat attachments: PDF, JPG, PNG, MP4, WEBM, MOV.");
        }
        String safe = UUID.randomUUID() + "_" + orig.replaceAll("[^a-zA-Z0-9._-]", "_");
        try {
            Files.createDirectories(CHAT_ATTACHMENTS_DIR);
            Files.copy(file.getInputStream(), CHAT_ATTACHMENTS_DIR.resolve(safe).normalize(), StandardCopyOption.REPLACE_EXISTING);
            String type = "pdf".equals(ext) ? "PDF" : (Set.of("mp4", "webm", "mov").contains(ext) ? "VIDEO" : "IMAGE");
            return new String[]{"/api/face-requests/chat-files/" + safe, orig, type};
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to save chat attachment.");
        }
    }

    private Map<String, Object> toInboxRow(
            FaceRequest fr, MessageThread t, String threadType, int unreadCount,
            String counterpartyName, String counterpartyCity, Long artistId, String artistName
    ) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("threadId", t != null ? t.getId() : null);
        m.put("faceRequestId", fr.getId());
        m.put("requestCode", fr.getRequestCode());
        m.put("projectName", fr.getProjectName());
        m.put("projectType", fr.getProjectType());
        m.put("requestStatus", fr.getStatus());
        m.put("threadType", threadType);
        m.put("counterpartyName", counterpartyName);
        m.put("counterpartyCity", counterpartyCity);
        m.put("artistId", artistId);
        m.put("artistName", artistName);
        m.put("readOnly", isTerminalStatus(fr.getStatus()));
        m.put("unreadCount", unreadCount);
        m.put("lastMessageAt", t != null && t.getLastMessageAt() != null ? t.getLastMessageAt().toString()
                : (fr.getUpdatedAt() != null ? fr.getUpdatedAt().toString() : ""));
        m.put("lastMessagePreview", t != null && t.getLastMessagePreview() != null ? t.getLastMessagePreview()
                : "Conversation opened for " + fr.getProjectName());
        return m;
    }

    public Map<String, Object> toMessageMap(Message msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", msg.getId());
        m.put("threadId", msg.getThreadId());
        m.put("faceRequestId", msg.getFaceRequest().getId());
        m.put("senderRole", msg.getSenderRole());
        m.put("recipientRole", msg.getRecipientRole());
        m.put("artistId", msg.getArtistId());
        m.put("senderName", msg.getSenderName());
        m.put("body", msg.getBody());
        m.put("systemMessage", msg.isSystemMessage());
        m.put("attachmentUrl", msg.getAttachmentUrl());
        m.put("attachmentName", msg.getAttachmentName());
        m.put("attachmentType", msg.getAttachmentType());
        m.put("videoLink", msg.getVideoLink());
        m.put("linkedCharacterId", msg.getLinkedCharacterId());
        m.put("linkedCharacterName", msg.getLinkedCharacterName());
        m.put("linkedPaymentRequestId", msg.getLinkedPaymentRequestId());
        m.put("linkedPaymentCode", msg.getLinkedPaymentCode());
        m.put("readByRecipient", msg.isReadByRecipient());
        m.put("readAt", msg.getReadAt() != null ? msg.getReadAt().toString() : null);
        m.put("sentAt", msg.getSentAt() != null ? msg.getSentAt().toString() : "");
        return m;
    }

    private String buildPreview(Message m) {
        if (m.getBody() != null && !m.getBody().isBlank()) return truncate(m.getBody(), 140);
        if (m.getAttachmentName() != null) return "[" + m.getAttachmentType() + "] " + m.getAttachmentName();
        return "Attachment shared";
    }

    private String truncate(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }

    private Long parseLongOrNull(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return Long.parseLong(String.valueOf(o).trim()); } catch (NumberFormatException e) { return null; }
    }
}
