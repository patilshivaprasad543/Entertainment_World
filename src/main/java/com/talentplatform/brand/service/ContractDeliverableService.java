package com.talentplatform.brand.service;

import com.example.demo.model.UserAccount;
import com.example.demo.model.VendorNotification;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.talentplatform.brand.model.BrandProfessionalContract;
import com.talentplatform.brand.model.Campaign;
import com.talentplatform.brand.model.ContractDeliverable;
import com.talentplatform.brand.model.Notification;
import com.talentplatform.brand.repository.BrandProfessionalContractRepository;
import com.talentplatform.brand.repository.CampaignRepository;
import com.talentplatform.brand.repository.ContractDeliverableRepository;
import com.talentplatform.brand.repository.NotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ContractDeliverableService {

    public static final String STATUS_PENDING_UPLOAD = "PENDING_UPLOAD";
    public static final String STATUS_PARTIAL_UPLOAD = "PARTIAL_UPLOAD";
    public static final String STATUS_IN_REVIEW = "IN_REVIEW";
    public static final String STATUS_REVISION_REQUESTED = "REVISION_REQUESTED";
    public static final String STATUS_APPROVED = "APPROVED";

    private static final java.util.regex.Pattern CAMPAIGN_ID_PATTERN =
            java.util.regex.Pattern.compile("Campaign\\s*#(\\d+)", java.util.regex.Pattern.CASE_INSENSITIVE);
    private static final java.util.regex.Pattern LEADING_COUNT_PATTERN =
            java.util.regex.Pattern.compile("^\\s*(\\d{1,2})\\s*(?:x\\s*)?(?=[A-Za-z])");

    private static final TypeReference<List<Map<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {};

    private final ContractDeliverableRepository deliverableRepo;
    private final BrandProfessionalContractRepository contractRepo;
    private final NotificationRepository brandNotifRepo;
    private final VendorNotificationRepository userNotifRepo;
    private final UserAccountRepository userRepo;
    private final ObjectMapper objectMapper;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    @org.springframework.context.annotation.Lazy
    private ProductSeedingShipmentService shipmentService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private CampaignRepository campaignRepo;

    public ContractDeliverableService(
            ContractDeliverableRepository deliverableRepo,
            BrandProfessionalContractRepository contractRepo,
            NotificationRepository brandNotifRepo,
            VendorNotificationRepository userNotifRepo,
            UserAccountRepository userRepo,
            ObjectMapper objectMapper
    ) {
        this.deliverableRepo = deliverableRepo;
        this.contractRepo = contractRepo;
        this.brandNotifRepo = brandNotifRepo;
        this.userNotifRepo = userNotifRepo;
        this.userRepo = userRepo;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public Map<String, Object> listForContract(BrandProfessionalContract contract) {
        List<ContractDeliverable> items = deliverableRepo.findByContractIdOrderByIdAsc(contract.getId());
        if (items.isEmpty()) {
            items = seedDefaultDeliverables(contract);
        } else {
            // Backfill requiredCount for legacy rows created before multi-count tracking existed.
            for (ContractDeliverable item : items) {
                int inferred = parseRequiredCount(item.getTitle());
                if (item.getRequiredCount() < inferred) {
                    item.setRequiredCount(inferred);
                    deliverableRepo.save(item);
                }
            }
        }
        long approvedCount = items.stream().filter(d -> STATUS_APPROVED.equals(d.getStatus())).count();
        boolean allApproved = !items.isEmpty() && approvedCount == items.size();

        Campaign linkedCampaign = resolveCampaignForContract(contract);
        boolean offline = isOfflineCampaign(linkedCampaign);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("contractId", contract.getId());
        out.put("total", items.size());
        out.put("approvedCount", approvedCount);
        out.put("allApproved", allApproved);
        out.put("completionUnlocked", allApproved);
        out.put("executionMode", linkedCampaign != null && linkedCampaign.getExecutionMode() != null ? linkedCampaign.getExecutionMode() : "");
        out.put("isOfflineCampaign", offline);
        out.put("draftSubmissionDisabled", offline);
        if (shipmentService != null) {
            Map<String, Object> ship = shipmentService.getContractShipmentDto(contract.getId());
            if (ship != null) {
                out.put("shipment", ship);
                out.put("deliverableDeadlinePaused", Boolean.TRUE.equals(ship.get("deliverableDeadlinePaused")));
            }
        }
        out.put("deliverables", items.stream().map(this::toDto).toList());
        return out;
    }

    @Transactional
    public Map<String, Object> addDeliverable(Long brandId, Long contractId, Map<String, Object> body) {
        BrandProfessionalContract contract = contractRepo.findByIdAndBrandId(contractId, brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found."));
        String title = str(body.get("title"));
        if (title == null || title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Deliverable title is required.");
        }
        ContractDeliverable d = new ContractDeliverable();
        d.setContractId(contract.getId());
        d.setBrandId(brandId);
        d.setTalentId(contract.getTalentId());
        d.setTitle(title.trim());
        String type = str(body.get("deliverableType"));
        d.setDeliverableType(type != null && !type.isBlank() ? type.trim().toUpperCase() : inferType(title));
        int reqCount = parseRequiredCount(title);
        if (body.get("requiredCount") != null && !String.valueOf(body.get("requiredCount")).isBlank()) {
            try {
                reqCount = Math.max(1, Math.min(20, Integer.parseInt(String.valueOf(body.get("requiredCount")).trim())));
            } catch (NumberFormatException ignored) {}
        }
        d.setRequiredCount(reqCount);
        d.setDueDate(parseDate(body.get("dueDate"), contract.getEndDate()));
        if (body.get("maxRevisions") != null && !String.valueOf(body.get("maxRevisions")).isBlank()) {
            d.setMaxRevisions(Math.max(1, Integer.parseInt(String.valueOf(body.get("maxRevisions")).trim())));
        }
        return toDto(deliverableRepo.save(d));
    }

    @Transactional
    public Map<String, Object> submitDraft(
            UserAccount user, Long contractId, Long delivId,
            String draftUrl, String captionText, String creatorNotes, MultipartFile file
    ) {
        List<String> urls = (draftUrl == null || draftUrl.isBlank()) ? List.of() : parseUrlLines(draftUrl);
        MultipartFile[] files = (file != null && !file.isEmpty()) ? new MultipartFile[]{file} : new MultipartFile[0];
        return submitDraftItems(user, contractId, delivId, urls, captionText, creatorNotes, files, false);
    }

    @Transactional
    public Map<String, Object> submitDraftItems(
            UserAccount user, Long contractId, Long delivId,
            List<String> draftUrls, String captionText, String creatorNotes, MultipartFile[] files, boolean replaceAll
    ) {
        BrandProfessionalContract contract = requireProfessionalContract(user, contractId);
        Campaign linkedCampaign = resolveCampaignForContract(contract);
        if (isOfflineCampaign(linkedCampaign)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Draft link/file submission is disabled for offline / on-site campaigns ("
                            + linkedCampaign.getExecutionMode() + ").");
        }
        ContractDeliverable d = deliverableRepo.findByIdAndContractId(delivId, contractId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deliverable not found."));
        if (STATUS_APPROVED.equalsIgnoreCase(d.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This deliverable is already approved.");
        }

        int reqCount = Math.max(1, Math.max(d.getRequiredCount(), parseRequiredCount(d.getTitle())));
        d.setRequiredCount(reqCount);

        List<Map<String, Object>> currentItems = replaceAll ? new ArrayList<>() : getNormalizedSubmittedItems(d);
        int addedCount = 0;

        if (files != null) {
            for (MultipartFile f : files) {
                if (f == null || f.isEmpty()) continue;
                if (currentItems.size() >= reqCount && !replaceAll) break;
                String storedUrl = storeUploadedDraft(contractId, delivId, f);
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("index", currentItems.size() + 1);
                item.put("url", storedUrl);
                item.put("originalName", f.getOriginalFilename() != null ? f.getOriginalFilename() : "upload");
                item.put("uploadedAt", LocalDateTime.now().toString());
                currentItems.add(item);
                addedCount++;
            }
        }
        if (draftUrls != null) {
            for (String raw : draftUrls) {
                for (String u : parseUrlLines(raw)) {
                    if (currentItems.size() >= reqCount && !replaceAll) break;
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("index", currentItems.size() + 1);
                    item.put("url", u);
                    item.put("originalName", "");
                    item.put("uploadedAt", LocalDateTime.now().toString());
                    currentItems.add(item);
                    addedCount++;
                }
            }
        }

        if (addedCount == 0) {
            if (currentItems.size() >= reqCount) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "All " + reqCount + " required item(s) are already uploaded. Remove one or choose Replace to resubmit.");
            }
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please upload media file(s) or paste preview link(s).");
        }

        for (int i = 0; i < currentItems.size(); i++) {
            currentItems.get(i).put("index", i + 1);
        }
        d.setSubmittedItemsJson(writeJsonList(currentItems));
        d.setDraftMediaUrl(String.valueOf(currentItems.get(0).get("url")));
        if (captionText != null) d.setCaptionText(captionText.trim());
        if (creatorNotes != null) d.setCreatorNotes(creatorNotes.trim());

        boolean complete = currentItems.size() >= reqCount;
        d.setStatus(complete ? STATUS_IN_REVIEW : STATUS_PARTIAL_UPLOAD);
        if (complete) {
            d.setSubmittedAt(LocalDateTime.now());
        }
        ContractDeliverable saved = deliverableRepo.save(d);

        if (complete) {
            String actor = user.getFullName() != null ? user.getFullName() : contract.getProfessionalName();
            notifyBrand(contract.getBrandId(), "DELIVERABLE_SUBMITTED",
                    actor + " submitted all " + reqCount + " item(s) for \"" + saved.getTitle() + "\" (" + contract.getTitle() + "). Ready for review.");
        }
        return toDto(saved);
    }

    @Transactional
    public Map<String, Object> removeSubmittedItem(UserAccount user, Long contractId, Long delivId, int itemIndex) {
        BrandProfessionalContract contract = requireProfessionalContract(user, contractId);
        if (isOfflineCampaign(resolveCampaignForContract(contract))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Deliverable uploads are disabled for offline campaigns.");
        }
        ContractDeliverable d = deliverableRepo.findByIdAndContractId(delivId, contractId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deliverable not found."));
        if (STATUS_APPROVED.equalsIgnoreCase(d.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot remove items from an approved deliverable.");
        }
        List<Map<String, Object>> currentItems = getNormalizedSubmittedItems(d);
        if (itemIndex < 1 || itemIndex > currentItems.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid item index.");
        }
        currentItems.remove(itemIndex - 1);
        for (int i = 0; i < currentItems.size(); i++) {
            currentItems.get(i).put("index", i + 1);
        }
        d.setSubmittedItemsJson(writeJsonList(currentItems));
        d.setDraftMediaUrl(currentItems.isEmpty() ? null : String.valueOf(currentItems.get(0).get("url")));
        int reqCount = Math.max(1, Math.max(d.getRequiredCount(), parseRequiredCount(d.getTitle())));
        if (currentItems.isEmpty()) {
            d.setStatus(d.getRevisionCount() > 0 ? STATUS_REVISION_REQUESTED : STATUS_PENDING_UPLOAD);
        } else if (currentItems.size() < reqCount) {
            d.setStatus(STATUS_PARTIAL_UPLOAD);
        } else {
            d.setStatus(STATUS_IN_REVIEW);
        }
        return toDto(deliverableRepo.save(d));
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.repository.BrandWorkspaceSopRuleRepository sopRuleRepo;

    @Transactional
    public Map<String, Object> reviewDeliverable(
            Long brandId, Long contractId, Long delivId, String reviewerName, Map<String, Object> body
    ) {
        return reviewDeliverableWithRole(brandId, contractId, delivId, reviewerName, "ADMIN", body);
    }

    @Transactional
    public Map<String, Object> reviewDeliverableWithRole(
            Long brandId, Long contractId, Long delivId, String reviewerName, String reviewerRole, Map<String, Object> body
    ) {
        BrandProfessionalContract contract = contractRepo.findByIdAndBrandId(contractId, brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found."));
        ContractDeliverable d = deliverableRepo.findByIdAndContractId(delivId, contractId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deliverable not found."));
        if (contract.isDisputeFrozen()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Deliverable approvals and payout unlocks are frozen while an active dispute is open.");
        }

        String action = str(body.get("action"));
        String comment = str(body.get("comment"));
        String marker = str(body.get("timestampMarker"));

        if (comment != null && !comment.isBlank()) {
            List<Map<String, Object>> comments = readJsonList(d.getFeedbackCommentsJson());
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("timestampMarker", marker == null ? "" : marker.trim());
            entry.put("comment", comment.trim());
            entry.put("authorName", reviewerName == null || reviewerName.isBlank() ? contract.getBrandName() : reviewerName);
            entry.put("createdAt", LocalDateTime.now().toString());
            comments.add(entry);
            d.setFeedbackCommentsJson(writeJsonList(comments));
        }

        if ("APPROVE".equalsIgnoreCase(action)) {
            boolean twoStep = sopRuleRepo != null
                    && sopRuleRepo.findByBrandId(brandId).map(r -> r.isRequireTwoStepContentSignOff()).orElse(false);
            if (twoStep) {
                if (d.getFirstApprovedBy() == null || d.getFirstApprovedBy().isBlank()) {
                    d.setFirstApprovedBy(reviewerName == null || reviewerName.isBlank() ? contract.getBrandName() : reviewerName);
                    d.setFirstApprovedRole(reviewerRole != null ? reviewerRole : "CAMPAIGN_MANAGER");
                    d.setFirstApprovedAt(LocalDateTime.now());
                    d.setStatus("STEP_1_APPROVED");
                    deliverableRepo.save(d);
                    notifyBrand(brandId, "SOP_APPROVAL_REQUIRED",
                            "2-Step Content Sign-Off: " + d.getFirstApprovedBy() + " (" + d.getFirstApprovedRole()
                                    + ") completed Step 1 approval for \"" + d.getTitle() + "\". Brand Admin final approval required.");
                    return listForContract(contract);
                } else if (!"ADMIN".equalsIgnoreCase(reviewerRole)) {
                    notifyBrand(brandId, "SOP_APPROVAL_REQUIRED",
                            "2-Step Content Sign-Off: \"" + d.getTitle() + "\" awaits final Brand Admin approval.");
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "SOP Rule: Step-2 final deliverable sign-off requires Brand Admin approval.");
                }
            }

            d.setStatus(STATUS_APPROVED);
            d.setApprovedAt(LocalDateTime.now());
            deliverableRepo.save(d);

            notifyProfessional(contract, "Deliverable Approved",
                    contract.getBrandName() + " approved \"" + d.getTitle() + "\" on \"" + contract.getTitle() + "\".",
                    "DELIVERABLE_APPROVED");

            List<ContractDeliverable> all = deliverableRepo.findByContractIdOrderByIdAsc(contractId);
            boolean allApproved = !all.isEmpty() && all.stream().allMatch(item -> STATUS_APPROVED.equals(item.getStatus()));
            if (allApproved) {
                notifyBrand(brandId, "CONTRACT_DELIVERABLES_COMPLETE",
                        "All deliverables for \"" + contract.getTitle() + "\" are approved! Proceed to Billing & GST Invoices or Creator Review.");
                notifyProfessional(contract, "All Deliverables Approved",
                        "All deliverables for \"" + contract.getTitle() + "\" with " + contract.getBrandName() + " are approved!",
                        "CONTRACT_DELIVERABLES_COMPLETE");
            }
        } else if ("REQUEST_REVISION".equalsIgnoreCase(action)) {
            if (d.getRevisionCount() >= d.getMaxRevisions()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Maximum revisions (" + d.getMaxRevisions() + ") reached for this deliverable.");
            }
            d.setRevisionCount(d.getRevisionCount() + 1);
            d.setStatus(STATUS_REVISION_REQUESTED);
            deliverableRepo.save(d);

            String note = (marker != null && !marker.isBlank() ? "[" + marker.trim() + "] " : "")
                    + (comment != null && !comment.isBlank() ? comment.trim() : "Please update draft per feedback.");
            notifyProfessional(contract, "Revision Requested",
                    contract.getBrandName() + " requested revision #" + d.getRevisionCount() + " on \"" + d.getTitle() + "\": " + note,
                    "DELIVERABLE_REVISION");
        } else if (comment != null && !comment.isBlank()) {
            deliverableRepo.save(d);
            notifyProfessional(contract, "New Feedback Comment",
                    contract.getBrandName() + " commented on \"" + d.getTitle() + "\": " + comment.trim(),
                    "DELIVERABLE_COMMENT");
        }
        return listForContract(contract);
    }

    private List<ContractDeliverable> seedDefaultDeliverables(BrandProfessionalContract contract) {
        String raw = contract.getDeliverables() == null ? "" : contract.getDeliverables().trim();
        List<String> parts = raw.isEmpty()
                ? List.of("Primary Campaign Deliverable")
                : Arrays.stream(raw.split("[,\\n]+")).map(String::trim).filter(s -> !s.isEmpty()).limit(8).toList();
        if (parts.isEmpty()) parts = List.of("Primary Campaign Deliverable");

        List<ContractDeliverable> created = new ArrayList<>();
        for (String title : parts) {
            ContractDeliverable d = new ContractDeliverable();
            d.setContractId(contract.getId());
            d.setBrandId(contract.getBrandId());
            d.setTalentId(contract.getTalentId());
            d.setTitle(title.length() > 175 ? title.substring(0, 175) : title);
            d.setDeliverableType(inferType(title));
            d.setRequiredCount(parseRequiredCount(title));
            d.setDueDate(contract.getEndDate());
            d.setStatus(STATUS_PENDING_UPLOAD);
            created.add(deliverableRepo.save(d));
        }
        return created;
    }

    private String storeUploadedDraft(Long contractId, Long delivId, MultipartFile file) {
        try {
            Path dir = Paths.get("uploads", "contract-drafts", String.valueOf(contractId));
            Files.createDirectories(dir);
            String original = file.getOriginalFilename() == null ? "draft.bin" : file.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_");
            String name = delivId + "_" + System.currentTimeMillis() + "_" + original;
            Path target = dir.resolve(name);
            Files.write(target, file.getBytes());
            return "/uploads/contract-drafts/" + contractId + "/" + name;
        } catch (Exception e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store draft file.");
        }
    }

    private BrandProfessionalContract requireProfessionalContract(UserAccount user, Long contractId) {
        BrandProfessionalContract c = contractRepo.findById(contractId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found."));
        boolean matchesId = user.getId() != null && user.getId().equals(c.getProfessionalUserId());
        boolean matchesEmail = user.getEmail() != null && c.getProfessionalEmail() != null
                && user.getEmail().trim().equalsIgnoreCase(c.getProfessionalEmail().trim());
        if (!matchesId && !matchesEmail) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        return c;
    }

    private void notifyBrand(Long brandId, String type, String message) {
        Notification n = new Notification();
        n.setBrandId(brandId);
        n.setType(type);
        n.setMessage(message);
        n.setRead(false);
        brandNotifRepo.save(n);
    }

    private void notifyProfessional(BrandProfessionalContract c, String title, String message, String type) {
        UserAccount recipient = null;
        if (c.getProfessionalUserId() != null) {
            recipient = userRepo.findById(c.getProfessionalUserId()).orElse(null);
        }
        if (recipient == null && c.getProfessionalEmail() != null && !c.getProfessionalEmail().isBlank()) {
            String em = c.getProfessionalEmail().trim();
            recipient = userRepo.findByEmailAndRole(em, com.example.demo.model.UserRole.ACTOR)
                    .or(() -> userRepo.findByEmailAndRole(em, com.example.demo.model.UserRole.INFLUENCER))
                    .or(() -> userRepo.findFirstByEmailIgnoreCase(em))
                    .orElse(null);
        }
        if (recipient != null) {
            userNotifRepo.save(new VendorNotification(recipient, title, message, type, c.getId()));
        }
    }

    private Map<String, Object> toDto(ContractDeliverable d) {
        int reqCount = Math.max(1, Math.max(d.getRequiredCount(), parseRequiredCount(d.getTitle())));
        List<Map<String, Object>> submittedItems = getNormalizedSubmittedItems(d);
        int submittedCount = submittedItems.size();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("contractId", d.getContractId());
        m.put("title", d.getTitle());
        m.put("deliverableType", d.getDeliverableType());
        m.put("dueDate", d.getDueDate());
        m.put("status", d.getStatus());
        m.put("requiredCount", reqCount);
        m.put("submittedCount", submittedCount);
        m.put("remainingCount", Math.max(0, reqCount - submittedCount));
        m.put("allItemsSubmitted", submittedCount >= reqCount);
        m.put("submittedItems", submittedItems);
        m.put("revisionCount", d.getRevisionCount());
        m.put("maxRevisions", d.getMaxRevisions());
        m.put("draftMediaUrl", d.getDraftMediaUrl());
        m.put("captionText", d.getCaptionText());
        m.put("creatorNotes", d.getCreatorNotes());
        m.put("feedbackComments", readJsonList(d.getFeedbackCommentsJson()));
        m.put("submittedAt", d.getSubmittedAt());
        m.put("approvedAt", d.getApprovedAt());
        m.put("firstApprovedBy", d.getFirstApprovedBy());
        m.put("firstApprovedRole", d.getFirstApprovedRole());
        m.put("firstApprovedAt", d.getFirstApprovedAt());
        return m;
    }

    private List<Map<String, Object>> getNormalizedSubmittedItems(ContractDeliverable d) {
        List<Map<String, Object>> items = readJsonList(d.getSubmittedItemsJson());
        if (items.isEmpty() && d.getDraftMediaUrl() != null && !d.getDraftMediaUrl().isBlank()) {
            Map<String, Object> legacy = new LinkedHashMap<>();
            legacy.put("index", 1);
            legacy.put("url", d.getDraftMediaUrl().trim());
            legacy.put("originalName", "");
            legacy.put("uploadedAt", d.getSubmittedAt() != null ? d.getSubmittedAt().toString() : "");
            items.add(legacy);
        }
        return items;
    }

    private Campaign resolveCampaignForContract(BrandProfessionalContract contract) {
        if (contract == null || campaignRepo == null) return null;
        String scope = contract.getScopeOfWork();
        if (scope == null || scope.isBlank()) return null;
        java.util.regex.Matcher m = CAMPAIGN_ID_PATTERN.matcher(scope);
        if (!m.find()) return null;
        try {
            Long campId = Long.parseLong(m.group(1));
            return campaignRepo.findById(campId).orElse(null);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public static boolean isOfflineCampaign(Campaign c) {
        if (c == null) return false;
        String mode = c.getExecutionMode() == null ? "" : c.getExecutionMode().trim().toLowerCase(Locale.ROOT);
        if (mode.contains("hybrid") || mode.contains("sends video") || mode.contains("remote") || mode.contains("ugc")) {
            return false;
        }
        if (mode.contains("on-site") || mode.contains("onsite") || mode.contains("offline")
                || mode.contains("live event") || mode.contains("appearance")) {
            return true;
        }
        if ("others".equals(mode)) {
            return !c.isRequireVideoSubmission();
        }
        return false;
    }

    public static int parseRequiredCount(String title) {
        if (title == null || title.isBlank()) return 1;
        java.util.regex.Matcher m = LEADING_COUNT_PATTERN.matcher(title.trim());
        if (m.find()) {
            try {
                int n = Integer.parseInt(m.group(1));
                return Math.max(1, Math.min(20, n));
            } catch (NumberFormatException ignored) {}
        }
        return 1;
    }

    private static List<String> parseUrlLines(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        return Arrays.stream(raw.split("[\\r\\n,]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private String inferType(String title) {
        String l = title.toLowerCase();
        if (l.contains("reel")) return "REEL";
        if (l.contains("story") || l.contains("stories")) return "STORY";
        if (l.contains("youtube") || l.contains("yt")) return "YOUTUBE_VIDEO";
        if (l.contains("static") || l.contains("still") || l.contains("photo") || l.contains("post")) return "STATIC_POST";
        return "OTHER";
    }

    private List<Map<String, Object>> readJsonList(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try { return objectMapper.readValue(json, LIST_MAP_TYPE); }
        catch (Exception e) { return new ArrayList<>(); }
    }

    private String writeJsonList(List<Map<String, Object>> list) {
        try { return objectMapper.writeValueAsString(list); }
        catch (Exception e) { return "[]"; }
    }

    private static String str(Object o) { return o == null ? null : String.valueOf(o); }
    private static LocalDate parseDate(Object o, LocalDate fallback) {
        if (o == null || String.valueOf(o).isBlank()) return fallback;
        return LocalDate.parse(String.valueOf(o).trim());
    }
}
