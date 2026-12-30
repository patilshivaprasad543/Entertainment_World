package com.talentplatform.brand.adpipeline.service;

import com.talentplatform.brand.adpipeline.model.AdCampaignRequest;
import com.talentplatform.brand.adpipeline.model.AdRateCard;
import com.talentplatform.brand.adpipeline.repository.AdCampaignRequestRepository;
import com.talentplatform.brand.adpipeline.repository.AdRateCardRepository;
import com.talentplatform.brand.model.BrandProfile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class AdPipelineService {

    private static final Set<String> VALID_BILLING_MODELS = Set.of(
            "RUN_TIME_DAYS", "TIME_SHIFT", "VIEWS_CPM", "CLICKS_CPC",
            "FULL_DAY_RUN", "TIME_SHIFT_SLOT", "IMPRESSION_CPM", "WEEKLY_MONTHLY", "CUSTOM_QUOTE"
    );
    private static final Set<String> VALID_TIME_SHIFTS = Set.of(
            "MORNING", "AFTERNOON", "EVENING_PRIME", "NIGHT"
    );
    private static final BigDecimal GST_RATE = new BigDecimal("0.18");

    private final AdRateCardRepository rateCardRepository;
    private final AdCampaignRequestRepository requestRepository;

    public AdPipelineService(AdRateCardRepository rateCardRepository,
                             AdCampaignRequestRepository requestRepository) {
        this.rateCardRepository = rateCardRepository;
        this.requestRepository = requestRepository;
    }

    @Transactional
    public AdRateCard getOrCreateRateCard() {
        List<AdRateCard> all = rateCardRepository.findAll();
        if (!all.isEmpty()) {
            return all.get(0);
        }
        // Empty rate card — zero hardcoded default prices
        AdRateCard empty = new AdRateCard();
        return rateCardRepository.save(empty);
    }

    @Transactional
    public Map<String, Object> toRateCardResponse(AdRateCard c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        // Hero Top Banner (5)
        m.put("heroTopDaily", c.getHeroTopPerDay());
        m.put("heroTopStdShift", c.getHeroTopStdShift());
        m.put("heroTopPrimeShift", c.getHeroTopPrimeShift());
        m.put("heroTopCpm", c.getHeroTopPer1kViews());
        m.put("heroTopCpc", c.getHeroTopPerClick());
        // Mid-Page Spotlight (5)
        m.put("midPageDaily", c.getMidPagePerDay());
        m.put("midPageStdShift", c.getMidPageStdShift());
        m.put("midPagePrimeShift", c.getMidPagePrimeShift());
        m.put("midPageCpm", c.getMidPagePer1kViews());
        m.put("midPageCpc", c.getMidPagePerClick());
        // OTT Pre-Roll (3)
        m.put("ottPreRollDaily", c.getOttPreRollPerDay());
        m.put("ottPreRollCpm", c.getOttPreRollPer1kViews());
        m.put("ottPreRollCpc", c.getOttPreRollPerClick());
        // OTT Mid-Roll (3)
        m.put("ottMidRollDaily", c.getOttMidRollPerDay());
        m.put("ottMidRollCpm", c.getOttMidRollPer1kViews());
        m.put("ottMidRollCpc", c.getOttMidRollPerClick());
        // Legacy aliases
        m.put("heroTopPerDay", c.getHeroTopPerDay());
        m.put("midPagePerDay", c.getMidPagePerDay());
        m.put("ottPreRollPerDay", c.getOttPreRollPerDay());
        m.put("ottPreRollPer1kViews", c.getOttPreRollPer1kViews());
        m.put("ottPreRollPerClick", c.getOttPreRollPerClick());
        m.put("ottMidRollPerDay", c.getOttMidRollPerDay());
        m.put("ottMidRollPer1kViews", c.getOttMidRollPer1kViews());
        m.put("ottMidRollPerClick", c.getOttMidRollPerClick());
        m.put("updatedBy", c.getUpdatedBy());
        m.put("updatedAt", c.getUpdatedAt() != null ? c.getUpdatedAt().toString() : null);
        return m;
    }

    @Transactional
    public AdRateCard updateRateCard(Map<String, Object> body, String adminName) {
        AdRateCard card = getOrCreateRateCard();
        if (body == null) return card;

        // Hero Top Banner (5)
        card.setHeroTopPerDay(parseOptionalDecimal(firstPresent(body, "heroTopDaily", "heroTopPerDay"), "Hero Top Banner Daily ₹/day"));
        card.setHeroTopStdShift(parseOptionalDecimal(body.get("heroTopStdShift"), "Hero Top Banner Standard Shift ₹/shift"));
        card.setHeroTopPrimeShift(parseOptionalDecimal(body.get("heroTopPrimeShift"), "Hero Top Banner Evening Prime Shift ₹/shift"));
        card.setHeroTopPer1kViews(parseOptionalDecimal(firstPresent(body, "heroTopCpm", "heroTopPer1kViews"), "Hero Top Banner CPM ₹/1,000 views"));
        card.setHeroTopPerClick(parseOptionalDecimal(firstPresent(body, "heroTopCpc", "heroTopPerClick"), "Hero Top Banner CPC ₹/click"));

        // Mid-Page Spotlight (5)
        card.setMidPagePerDay(parseOptionalDecimal(firstPresent(body, "midPageDaily", "midPagePerDay"), "Mid-Page Spotlight Daily ₹/day"));
        card.setMidPageStdShift(parseOptionalDecimal(body.get("midPageStdShift"), "Mid-Page Spotlight Standard Shift ₹/shift"));
        card.setMidPagePrimeShift(parseOptionalDecimal(body.get("midPagePrimeShift"), "Mid-Page Spotlight Evening Prime Shift ₹/shift"));
        card.setMidPagePer1kViews(parseOptionalDecimal(firstPresent(body, "midPageCpm", "midPagePer1kViews"), "Mid-Page Spotlight CPM ₹/1,000 views"));
        card.setMidPagePerClick(parseOptionalDecimal(firstPresent(body, "midPageCpc", "midPagePerClick"), "Mid-Page Spotlight CPC ₹/click"));

        // OTT Pre-Roll (3)
        card.setOttPreRollPerDay(parseOptionalDecimal(firstPresent(body, "ottPreRollDaily", "ottPreRollPerDay"), "OTT Pre-Roll ₹/day"));
        card.setOttPreRollPer1kViews(parseOptionalDecimal(firstPresent(body, "ottPreRollCpm", "ottPreRollPer1kViews"), "OTT Pre-Roll ₹/1,000 views"));
        card.setOttPreRollPerClick(parseOptionalDecimal(firstPresent(body, "ottPreRollCpc", "ottPreRollPerClick"), "OTT Pre-Roll ₹/click"));

        // OTT Mid-Roll (3)
        card.setOttMidRollPerDay(parseOptionalDecimal(firstPresent(body, "ottMidRollDaily", "ottMidRollPerDay"), "OTT Mid-Roll ₹/day"));
        card.setOttMidRollPer1kViews(parseOptionalDecimal(firstPresent(body, "ottMidRollCpm", "ottMidRollPer1kViews"), "OTT Mid-Roll ₹/1,000 views"));
        card.setOttMidRollPerClick(parseOptionalDecimal(firstPresent(body, "ottMidRollCpc", "ottMidRollPerClick"), "OTT Mid-Roll ₹/click"));

        card.setUpdatedBy(adminName != null && !adminName.isBlank() ? adminName : "Admin");
        card.setUpdatedAt(LocalDateTime.now());
        return rateCardRepository.save(card);
    }

    private Object firstPresent(Map<String, Object> body, String k1, String k2) {
        if (body.containsKey(k1)) return body.get(k1);
        return body.get(k2);
    }

    @Transactional
    public AdCampaignRequest submitRequest(BrandProfile brand, Map<String, Object> body) {
        if (body == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request payload is required.");
        }
        String title = str(body.get("campaignTitle")).trim();
        String channel = str(body.get("adChannel")).trim().toUpperCase();
        String slot = str(body.get("placementSlot")).trim().toUpperCase();
        String billingModel = str(body.get("billingModel")).trim().toUpperCase();
        String shiftsRaw = str(body.get("preferredTimeShift")).trim().toUpperCase();
        String mediaUrl = str(body.get("mediaUrl")).trim();
        String destUrl = str(body.get("destinationUrl")).trim();
        String ctaText = str(body.get("ctaText")).trim();

        if (title.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Campaign title is required.");
        }
        if (!Set.of("HOMEPAGE", "OTT").contains(channel)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ad channel must be HOMEPAGE or OTT.");
        }
        if ("HOMEPAGE".equals(channel) && !Set.of("HERO_TOP_BANNER", "MID_PAGE_SPOTLIGHT").contains(slot)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Homepage placement slot.");
        }
        if ("OTT".equals(channel) && !Set.of("PRE_ROLL", "MID_ROLL").contains(slot)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid OTT placement slot.");
        }
        if (!VALID_BILLING_MODELS.contains(billingModel)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid billing model.");
        }
        if (mediaUrl.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Media URL or uploaded creative is required.");
        }
        if (destUrl.isEmpty() || (!destUrl.startsWith("http://") && !destUrl.startsWith("https://"))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Destination URL must start with http:// or https://");
        }
        if (ctaText.isEmpty()) {
            ctaText = "Visit Brand / Shop Now";
        }

        AdRateCard card = getOrCreateRateCard();
        LocalDate startDate = parseDate(body.get("startDate"));
        LocalDate endDate = parseDate(body.get("endDate"));
        long targetImpressions = parseLong(body.get("targetImpressions"), 0L);
        long quantity = parseLong(body.get("quantity"), 0L);

        BigDecimal unitRate;
        BigDecimal totalFee;
        String savedShifts = null;

        if ("TIME_SHIFT".equals(billingModel) || "TIME_SHIFT_SLOT".equals(billingModel)) {
            if (startDate == null) startDate = LocalDate.now();
            if (endDate == null) endDate = startDate;
            if (endDate.isBefore(startDate)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End date cannot be before start date.");
            }
            long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
            quantity = days;

            List<String> selected = Arrays.stream(shiftsRaw.split(","))
                    .map(String::trim)
                    .filter(VALID_TIME_SHIFTS::contains)
                    .distinct()
                    .toList();
            if (selected.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select at least one time shift.");
            }
            BigDecimal stdRate = "HERO_TOP_BANNER".equals(slot) ? card.getHeroTopStdShift() : card.getMidPageStdShift();
            BigDecimal primeRate = "HERO_TOP_BANNER".equals(slot) ? card.getHeroTopPrimeShift() : card.getMidPagePrimeShift();

            BigDecimal shiftSum = BigDecimal.ZERO;
            for (String sh : selected) {
                BigDecimal r = "EVENING_PRIME".equals(sh) ? primeRate : stdRate;
                if (r == null || r.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rate not configured by Admin yet for " + sh + " shift.");
                }
                shiftSum = shiftSum.add(r);
            }
            unitRate = shiftSum.setScale(2, RoundingMode.HALF_UP);
            totalFee = shiftSum.multiply(BigDecimal.valueOf(days)).setScale(2, RoundingMode.HALF_UP);
            savedShifts = String.join(",", selected);
        } else if ("VIEWS_CPM".equals(billingModel) || "IMPRESSION_CPM".equals(billingModel)) {
            long views = Math.max(targetImpressions, quantity);
            if (views < 100) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Minimum target views is 100.");
            }
            if (startDate == null || endDate == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Both Start Date and End Date are required.");
            }
            if (endDate.isBefore(startDate)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End Date cannot be before Start Date.");
            }
            BigDecimal cpm = resolveCpmRate(card, channel, slot);
            if (cpm == null || cpm.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rate not configured by Admin yet for Views (CPM).");
            }
            quantity = views;
            targetImpressions = views;
            unitRate = cpm.setScale(2, RoundingMode.HALF_UP);
            totalFee = cpm.multiply(BigDecimal.valueOf(views))
                    .divide(BigDecimal.valueOf(1000), 2, RoundingMode.HALF_UP);
        } else if ("CLICKS_CPC".equals(billingModel)) {
            if (quantity < 1) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Minimum target clicks is 1.");
            }
            if (startDate == null || endDate == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Both Start Date and End Date are required.");
            }
            if (endDate.isBefore(startDate)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End Date cannot be before Start Date.");
            }
            BigDecimal cpc = resolveCpcRate(card, channel, slot);
            if (cpc == null || cpc.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rate not configured by Admin yet for Clicks (CPC).");
            }
            unitRate = cpc.setScale(2, RoundingMode.HALF_UP);
            totalFee = cpc.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
        } else {
            // RUN_TIME_DAYS / FULL_DAY_RUN / WEEKLY_MONTHLY / CUSTOM_QUOTE
            if (startDate == null) startDate = LocalDate.now();
            if (endDate == null) endDate = startDate;
            if (endDate.isBefore(startDate)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End date cannot be before start date.");
            }
            long days = ChronoUnit.DAYS.between(startDate, endDate) + 1;
            BigDecimal daily = resolveDailyRate(card, channel, slot);
            if (daily == null || daily.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rate not configured by Admin yet for Run-Time (₹/day).");
            }
            quantity = days;
            unitRate = daily.setScale(2, RoundingMode.HALF_UP);
            totalFee = daily.multiply(BigDecimal.valueOf(days)).setScale(2, RoundingMode.HALF_UP);
        }

        Integer durationSeconds = null;
        if ("OTT".equals(channel)) {
            int dur = (int) parseLong(body.get("durationSeconds"), 15L);
            durationSeconds = (dur == 30) ? 30 : 15;
        }

        BigDecimal baseAmount = totalFee.setScale(2, RoundingMode.HALF_UP);
        BigDecimal gstAmount = baseAmount.multiply(GST_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalPayable = baseAmount.add(gstAmount).setScale(2, RoundingMode.HALF_UP);
        String gstin = str(body.get("brandGstin")).trim();
        if (gstin.isEmpty() && brand.getGstin() != null) {
            gstin = brand.getGstin().trim();
        }

        AdCampaignRequest req = new AdCampaignRequest();
        req.setRequestCode("EW-AD-" + (1000 + requestRepository.count() + 1) + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase());
        req.setBrandId(brand.getId());
        req.setBrandCompanyName(brand.getBrandName() != null && !brand.getBrandName().isBlank() ? brand.getBrandName() : "Brand #" + brand.getId());
        req.setBrandEmail(brand.getAccountEmail() != null ? brand.getAccountEmail() : "");
        req.setBrandGstin(gstin.isEmpty() ? null : gstin);
        req.setCampaignTitle(title);
        req.setAdChannel(channel);
        req.setPlacementSlot(slot);
        req.setBillingModel(billingModel);
        req.setPreferredTimeShift(savedShifts);
        req.setTargetImpressions(targetImpressions > 0 ? targetImpressions : null);
        req.setQuantity(Math.max(1L, quantity));
        req.setStartDate(startDate);
        req.setEndDate(endDate);
        req.setDurationSeconds(durationSeconds);
        req.setUnitRateInr(unitRate);
        req.setBaseAmountInr(baseAmount);
        req.setAdminQuotedPriceInr(baseAmount);
        req.setIncludeGst(true);
        req.setGstAmountInr(gstAmount);
        req.setTotalFeeInr(totalPayable);
        req.setMediaUrl(mediaUrl);
        req.setCtaText(ctaText);
        req.setDestinationUrl(destUrl);
        req.setStatus("PENDING_APPROVAL");
        req.setCreatedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        return requestRepository.save(req);
    }

    private BigDecimal resolveDailyRate(AdRateCard card, String channel, String slot) {
        if ("HOMEPAGE".equals(channel)) {
            return "HERO_TOP_BANNER".equals(slot) ? card.getHeroTopPerDay() : card.getMidPagePerDay();
        }
        return "PRE_ROLL".equals(slot) ? card.getOttPreRollPerDay() : card.getOttMidRollPerDay();
    }

    private BigDecimal resolveCpmRate(AdRateCard card, String channel, String slot) {
        if ("HOMEPAGE".equals(channel)) {
            return "HERO_TOP_BANNER".equals(slot) ? card.getHeroTopPer1kViews() : card.getMidPagePer1kViews();
        }
        return "PRE_ROLL".equals(slot) ? card.getOttPreRollPer1kViews() : card.getOttMidRollPer1kViews();
    }

    private BigDecimal resolveCpcRate(AdRateCard card, String channel, String slot) {
        if ("HOMEPAGE".equals(channel)) {
            return "HERO_TOP_BANNER".equals(slot) ? card.getHeroTopPerClick() : card.getMidPagePerClick();
        }
        return "PRE_ROLL".equals(slot) ? card.getOttPreRollPerClick() : card.getOttMidRollPerClick();
    }

    @Transactional
    public List<AdCampaignRequest> listBrandRequests(Long brandId) {
        List<AdCampaignRequest> list = requestRepository.findByBrandIdOrderByCreatedAtDescIdDesc(brandId);
        list.forEach(this::autoExpireIfNeeded);
        return list;
    }

    @Transactional
    public Map<String, Object> getBrandKpis(Long brandId) {
        List<AdCampaignRequest> list = listBrandRequests(brandId);
        long totalImpressions = 0, totalCompletedViews = 0, ottImpressions = 0, totalClicks = 0;
        int liveCount = 0, pendingCount = 0, quoteSentCount = 0, pausedCount = 0, rejectedCount = 0, completedCount = 0;
        long activeQuotaTotal = 0, activeQuotaRemaining = 0;

        for (AdCampaignRequest r : list) {
            totalImpressions += r.getImpressions();
            totalCompletedViews += r.getCompletedViews();
            totalClicks += r.getClicks();
            if ("OTT".equals(r.getAdChannel())) ottImpressions += r.getImpressions();
            switch (r.getStatus()) {
                case "LIVE", "PAID_AND_LIVE" -> liveCount++;
                case "PENDING_APPROVAL", "PENDING_ADMIN_APPROVAL" -> pendingCount++;
                case "APPROVED_AWAITING_PAYMENT", "QUOTE_SENT" -> quoteSentCount++;
                case "PAUSED" -> pausedCount++;
                case "REJECTED" -> rejectedCount++;
                case "COMPLETED" -> completedCount++;
            }
            if ("LIVE".equals(r.getStatus()) || "PAID_AND_LIVE".equals(r.getStatus()) || "PAUSED".equals(r.getStatus())) {
                if ("IMPRESSION_CPM".equals(r.getBillingModel()) || "VIEWS_CPM".equals(r.getBillingModel())) {
                    long target = r.getTargetImpressions() != null ? r.getTargetImpressions() : r.getQuantity();
                    activeQuotaTotal += target;
                    activeQuotaRemaining += Math.max(0L, target - r.getImpressions());
                } else if ("CLICKS_CPC".equals(r.getBillingModel())) {
                    activeQuotaTotal += r.getQuantity();
                    activeQuotaRemaining += Math.max(0L, r.getQuantity() - r.getClicks());
                } else {
                    long totalDays = Math.max(1L, r.getQuantity());
                    long remDays = 0L;
                    if (r.getEndDate() != null) {
                        LocalDate today = LocalDate.now();
                        if (!today.isAfter(r.getEndDate())) {
                            LocalDate effStart = (r.getStartDate() != null && today.isBefore(r.getStartDate())) ? r.getStartDate() : today;
                            remDays = Math.min(totalDays, ChronoUnit.DAYS.between(effStart, r.getEndDate()) + 1);
                        }
                    }
                    activeQuotaTotal += totalDays;
                    activeQuotaRemaining += remDays;
                }
            }
        }

        double watchRate = ottImpressions > 0 ? round1((totalCompletedViews * 100.0) / ottImpressions) : 0.0;
        double ctr = totalImpressions > 0 ? round1((totalClicks * 100.0) / totalImpressions) : 0.0;
        double remPct = activeQuotaTotal > 0 ? round1((activeQuotaRemaining * 100.0) / activeQuotaTotal) : 0.0;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalImpressions", totalImpressions);
        out.put("totalCompletedViews", totalCompletedViews);
        out.put("ottImpressions", ottImpressions);
        out.put("watchRatePercent", watchRate);
        out.put("totalClicks", totalClicks);
        out.put("ctrPercent", ctr);
        out.put("activeQuotaTotal", activeQuotaTotal);
        out.put("activeQuotaRemaining", activeQuotaRemaining);
        out.put("remainingQuotaPercent", remPct);
        out.put("totalRequests", list.size());
        out.put("liveCount", liveCount);
        out.put("pendingCount", pendingCount);
        out.put("quoteSentCount", quoteSentCount);
        out.put("pausedCount", pausedCount);
        out.put("rejectedCount", rejectedCount);
        out.put("completedCount", completedCount);
        return out;
    }

    @Transactional
    public AdCampaignRequest payAndGoLive(Long brandId, Long requestId) {
        return confirmRazorpayPayment(brandId, requestId, Map.of());
    }

    @Transactional
    public AdCampaignRequest confirmRazorpayPayment(Long brandId, Long requestId, Map<String, Object> body) {
        AdCampaignRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ad request not found."));
        if (!Objects.equals(req.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this ad campaign.");
        }
        String st = req.getStatus();
        if (!"APPROVED_AWAITING_PAYMENT".equals(st) && !"QUOTE_SENT".equals(st)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only approved campaigns awaiting payment can be paid.");
        }
        String paymentId = body == null ? "" : str(body.get("razorpay_payment_id")).trim();
        if (paymentId.isEmpty() && body != null) paymentId = str(body.get("razorpayPaymentId")).trim();
        String orderId = body == null ? "" : str(body.get("razorpay_order_id")).trim();
        if (orderId.isEmpty() && body != null) orderId = str(body.get("razorpayOrderId")).trim();
        if (paymentId.isEmpty()) {
            paymentId = "pay_local_" + UUID.randomUUID().toString().substring(0, 10);
        }

        req.setRazorpayPaymentId(paymentId);
        if (!orderId.isEmpty()) req.setRazorpayOrderId(orderId);
        req.setStatus("PAID_AND_LIVE");
        req.setPaidAt(LocalDateTime.now());
        req.setApprovedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        return requestRepository.save(req);
    }

    @Transactional
    public AdCampaignRequest setPausedByBrand(Long brandId, Long requestId, boolean pause) {
        AdCampaignRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ad request not found."));
        if (!Objects.equals(req.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this ad campaign.");
        }
        autoExpireIfNeeded(req);
        if (pause) {
            if (!"LIVE".equals(req.getStatus()) && !"PAID_AND_LIVE".equals(req.getStatus())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only LIVE campaigns can be paused.");
            }
            req.setStatus("PAUSED");
        } else {
            if (!"PAUSED".equals(req.getStatus())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only PAUSED campaigns can be resumed.");
            }
            req.setStatus("PAID_AND_LIVE");
            autoExpireIfNeeded(req);
        }
        req.setUpdatedAt(LocalDateTime.now());
        return requestRepository.save(req);
    }

    @Transactional
    public List<AdCampaignRequest> listAdminRequests(String statusFilter) {
        List<AdCampaignRequest> list = (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter))
                ? requestRepository.findByStatusOrderByCreatedAtDescIdDesc(statusFilter.trim().toUpperCase())
                : requestRepository.findAllByOrderByCreatedAtDescIdDesc();
        list.forEach(this::autoExpireIfNeeded);
        return list;
    }

    @Transactional
    public Map<String, Object> getAdminOverview() {
        List<AdCampaignRequest> list = listAdminRequests("ALL");
        long pending = 0, quoteSent = 0, live = 0, paused = 0, rejected = 0, completed = 0;
        long totalImpressions = 0, totalCompletedViews = 0, totalClicks = 0;
        BigDecimal totalRevenue = BigDecimal.ZERO;

        for (AdCampaignRequest r : list) {
            totalImpressions += r.getImpressions();
            totalCompletedViews += r.getCompletedViews();
            totalClicks += r.getClicks();
            switch (r.getStatus()) {
                case "PENDING_APPROVAL", "PENDING_ADMIN_APPROVAL" -> pending++;
                case "APPROVED_AWAITING_PAYMENT", "QUOTE_SENT" -> {
                    quoteSent++;
                    totalRevenue = totalRevenue.add(r.getTotalFeeInr() == null ? BigDecimal.ZERO : r.getTotalFeeInr());
                }
                case "LIVE", "PAID_AND_LIVE" -> {
                    live++;
                    totalRevenue = totalRevenue.add(r.getTotalFeeInr() == null ? BigDecimal.ZERO : r.getTotalFeeInr());
                }
                case "PAUSED" -> {
                    paused++;
                    totalRevenue = totalRevenue.add(r.getTotalFeeInr() == null ? BigDecimal.ZERO : r.getTotalFeeInr());
                }
                case "REJECTED" -> rejected++;
                case "COMPLETED" -> {
                    completed++;
                    totalRevenue = totalRevenue.add(r.getTotalFeeInr() == null ? BigDecimal.ZERO : r.getTotalFeeInr());
                }
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalRequests", list.size());
        out.put("pendingCount", pending);
        out.put("quoteSentCount", quoteSent);
        out.put("liveCount", live);
        out.put("pausedCount", paused);
        out.put("rejectedCount", rejected);
        out.put("completedCount", completed);
        out.put("totalImpressions", totalImpressions);
        out.put("totalCompletedViews", totalCompletedViews);
        out.put("totalClicks", totalClicks);
        out.put("estimatedRevenueInr", totalRevenue.setScale(2, RoundingMode.HALF_UP));
        return out;
    }

    @Transactional
    public AdCampaignRequest approveAndSendQuote(Long requestId, Map<String, Object> body) {
        AdCampaignRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ad request not found."));
        Object rawPrice = body == null ? null : body.get("quotedPriceInr");
        BigDecimal basePrice = parseOptionalDecimal(rawPrice, "Approved Campaign Price (₹)");
        if (basePrice == null || basePrice.compareTo(BigDecimal.ZERO) <= 0) {
            basePrice = req.getBaseAmountInr() != null ? req.getBaseAmountInr() : req.getAdminQuotedPriceInr();
        }
        if (basePrice == null || basePrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Approved Campaign Price (₹) is required and must be greater than 0.");
        }
        // Always include 18% GST for ad campaigns approved for Razorpay payment
        BigDecimal gstAmount = basePrice.multiply(GST_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalPayable = basePrice.add(gstAmount).setScale(2, RoundingMode.HALF_UP);

        req.setBaseAmountInr(basePrice);
        req.setAdminQuotedPriceInr(basePrice);
        req.setIncludeGst(true);
        req.setGstAmountInr(gstAmount);
        req.setTotalFeeInr(totalPayable);
        req.setStatus("APPROVED_AWAITING_PAYMENT");
        req.setRejectionReason(null);
        req.setQuotedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        return requestRepository.save(req);
    }

    @Transactional
    public AdCampaignRequest rejectRequest(Long requestId, String reason) {
        AdCampaignRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ad request not found."));
        String cleanReason = reason == null ? "" : reason.trim();
        if (cleanReason.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rejection reason is required.");
        }
        req.setStatus("REJECTED");
        req.setRejectionReason(cleanReason);
        req.setUpdatedAt(LocalDateTime.now());
        return requestRepository.save(req);
    }

    @Transactional
    public List<Map<String, Object>> serveActiveAds(String channel, String slot, int limit) {
        String ch = channel == null ? "" : channel.trim().toUpperCase();
        String sl = slot == null ? "" : slot.trim().toUpperCase();

        List<AdCampaignRequest> candidates = new ArrayList<>();
        if (!ch.isEmpty() && !sl.isEmpty()) {
            candidates.addAll(requestRepository.findByAdChannelAndPlacementSlotAndStatus(ch, sl, "PAID_AND_LIVE"));
            candidates.addAll(requestRepository.findByAdChannelAndPlacementSlotAndStatus(ch, sl, "LIVE"));
        } else if (!ch.isEmpty()) {
            candidates.addAll(requestRepository.findByAdChannelAndStatus(ch, "PAID_AND_LIVE"));
            candidates.addAll(requestRepository.findByAdChannelAndStatus(ch, "LIVE"));
        } else {
            candidates.addAll(requestRepository.findByStatusOrderByCreatedAtDescIdDesc("PAID_AND_LIVE"));
            candidates.addAll(requestRepository.findByStatusOrderByCreatedAtDescIdDesc("LIVE"));
        }

        LocalDate today = LocalDate.now();
        List<AdCampaignRequest> eligible = new ArrayList<>();
        for (AdCampaignRequest r : candidates) {
            if (autoExpireIfNeeded(r)) continue;
            if (!"LIVE".equals(r.getStatus()) && !"PAID_AND_LIVE".equals(r.getStatus())) continue;
            if (r.getStartDate() != null && today.isBefore(r.getStartDate())) continue;
            if (r.getEndDate() != null && today.isAfter(r.getEndDate())) continue;
            eligible.add(r);
        }

        eligible.sort(Comparator.comparing(AdCampaignRequest::getLastServedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(AdCampaignRequest::getId));

        int max = limit <= 0 ? 10 : Math.min(limit, 20);
        List<Map<String, Object>> out = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (int i = 0; i < Math.min(eligible.size(), max); i++) {
            AdCampaignRequest r = eligible.get(i);
            r.setLastServedAt(now);
            requestRepository.save(r);

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("requestCode", r.getRequestCode());
            m.put("brandCompanyName", r.getBrandCompanyName());
            m.put("campaignTitle", r.getCampaignTitle());
            m.put("adChannel", r.getAdChannel());
            m.put("placementSlot", r.getPlacementSlot());
            m.put("durationSeconds", r.getDurationSeconds() == null ? 15 : r.getDurationSeconds());
            m.put("mediaUrl", r.getMediaUrl());
            m.put("ctaText", r.getCtaText() == null || r.getCtaText().isBlank() ? "Visit Brand / Shop Now" : r.getCtaText());
            m.put("destinationUrl", r.getDestinationUrl());
            out.add(m);
        }
        return out;
    }

    @Transactional
    public Map<String, Object> trackEvent(Long requestId, String rawEvent) {
        AdCampaignRequest req = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ad campaign not found."));
        String event = rawEvent == null ? "" : rawEvent.trim().toUpperCase();
        switch (event) {
            case "IMPRESSION" -> req.setImpressions(req.getImpressions() + 1);
            case "COMPLETED_VIEW" -> req.setCompletedViews(req.getCompletedViews() + 1);
            case "CLICK" -> req.setClicks(req.getClicks() + 1);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event must be IMPRESSION, COMPLETED_VIEW, or CLICK.");
        }
        req.setUpdatedAt(LocalDateTime.now());
        boolean expired = autoExpireIfNeeded(req);
        requestRepository.save(req);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("id", req.getId());
        res.put("status", req.getStatus());
        res.put("expired", expired);
        res.put("impressions", req.getImpressions());
        res.put("completedViews", req.getCompletedViews());
        res.put("clicks", req.getClicks());
        return res;
    }

    private boolean isDateScheduled(String billingModel) {
        return Set.of("RUN_TIME_DAYS", "TIME_SHIFT", "FULL_DAY_RUN", "TIME_SHIFT_SLOT", "WEEKLY_MONTHLY", "CUSTOM_QUOTE").contains(billingModel);
    }

    @Transactional
    public AdCampaignRequest renewRequest(BrandProfile brand, Long requestId, Map<String, Object> body) {
        AdCampaignRequest src = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Original ad request not found."));
        if (!Objects.equals(src.getBrandId(), brand.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this ad campaign.");
        }
        String bm = str(body.get("billingModel")).trim().toUpperCase();
        if (bm.isEmpty()) bm = src.getBillingModel();
        if (!"VIEWS_CPM".equals(bm) && !"CLICKS_CPC".equals(bm)) bm = "VIEWS_CPM";

        Map<String, Object> clonePayload = new LinkedHashMap<>();
        clonePayload.put("campaignTitle", src.getCampaignTitle());
        clonePayload.put("adChannel", src.getAdChannel());
        clonePayload.put("placementSlot", src.getPlacementSlot());
        clonePayload.put("billingModel", bm);
        clonePayload.put("startDate", body.get("startDate"));
        clonePayload.put("endDate", body.get("endDate"));
        clonePayload.put("quantity", body.get("quantity"));
        clonePayload.put("targetImpressions", "VIEWS_CPM".equals(bm) ? body.get("quantity") : null);
        clonePayload.put("durationSeconds", src.getDurationSeconds() != null ? src.getDurationSeconds() : 15);
        clonePayload.put("mediaUrl", src.getMediaUrl());
        clonePayload.put("ctaText", src.getCtaText());
        clonePayload.put("destinationUrl", src.getDestinationUrl());
        clonePayload.put("brandGstin", src.getBrandGstin());

        AdCampaignRequest renewed = submitRequest(brand, clonePayload);
        renewed.setStatus("PENDING_ADMIN_APPROVAL");
        return requestRepository.save(renewed);
    }

    private boolean autoExpireIfNeeded(AdCampaignRequest r) {
        if (!"LIVE".equals(r.getStatus()) && !"PAID_AND_LIVE".equals(r.getStatus())) return false;
        // Rule 1: End Date passed -> EXPIRED
        if (r.getEndDate() != null && LocalDate.now().isAfter(r.getEndDate())) {
            r.setStatus("EXPIRED");
            r.setUpdatedAt(LocalDateTime.now());
            requestRepository.save(r);
            return true;
        }
        // Rule 2: Target Views or Clicks reached -> COMPLETED
        boolean quotaReached = false;
        if ("IMPRESSION_CPM".equals(r.getBillingModel()) || "VIEWS_CPM".equals(r.getBillingModel())) {
            long target = r.getTargetImpressions() != null ? r.getTargetImpressions() : r.getQuantity();
            if (target > 0 && r.getImpressions() >= target) quotaReached = true;
        } else if ("CLICKS_CPC".equals(r.getBillingModel())) {
            if (r.getClicks() >= Math.max(1L, r.getQuantity())) quotaReached = true;
        }
        if (quotaReached) {
            r.setStatus("COMPLETED");
            r.setUpdatedAt(LocalDateTime.now());
            requestRepository.save(r);
            return true;
        }
        return false;
    }

    private BigDecimal parseOptionalDecimal(Object raw, String label) {
        if (raw == null || String.valueOf(raw).trim().isEmpty()) return null;
        try {
            BigDecimal val = new BigDecimal(String.valueOf(raw).trim());
            if (val.compareTo(BigDecimal.ZERO) < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " cannot be negative.");
            }
            return val.setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid number for " + label);
        }
    }

    private long parseLong(Object raw, long fallback) {
        if (raw == null || String.valueOf(raw).isBlank()) return fallback;
        try {
            return Long.parseLong(String.valueOf(raw).trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private LocalDate parseDate(Object raw) {
        if (raw == null) return null;
        String s = String.valueOf(raw).trim();
        if (s.isEmpty()) return null;
        try {
            return LocalDate.parse(s);
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid date format (use YYYY-MM-DD): " + s);
        }
    }

    private String str(Object raw) {
        return raw == null ? "" : String.valueOf(raw);
    }

    private double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}
