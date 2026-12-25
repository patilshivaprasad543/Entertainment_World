package com.talentplatform.brand.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.model.BrandFollow;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.repository.BrandFollowRepository;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.service.BrandFollowerNotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/brand-network")
public class BrandFollowController {

    private final BrandFollowRepository followRepository;
    private final BrandProfileRepository brandProfileRepository;
    private final SessionAuthService sessionAuthService;
    private final BrandFollowerNotificationService followerNotificationService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.service.UserDashboardFlowService userDashboardFlowService;

    public BrandFollowController(
            BrandFollowRepository followRepository,
            BrandProfileRepository brandProfileRepository,
            SessionAuthService sessionAuthService,
            BrandFollowerNotificationService followerNotificationService
    ) {
        this.followRepository = followRepository;
        this.brandProfileRepository = brandProfileRepository;
        this.sessionAuthService = sessionAuthService;
        this.followerNotificationService = followerNotificationService;
    }

    @PostMapping("/follow")
    @Transactional
    public Map<String, Object> followBrand(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount user = sessionAuthService.getCurrentUser(request)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in to follow brands."));

        String brandCompanyName = str(body != null ? body.get("brand_company_name") : null);
        String brandEmail = str(body != null ? body.get("brand_email") : null);
        if (brandCompanyName.isBlank()) {
            brandCompanyName = str(body != null ? body.get("brandName") : null);
        }
        if (brandEmail.isBlank() && !brandCompanyName.isBlank()) {
            brandEmail = resolveBrandEmailByName(brandCompanyName);
        }
        if (brandCompanyName.isBlank() || brandEmail.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "brand_company_name and brand_email are required.");
        }

        String followerEmail = user.getEmail() != null ? user.getEmail().trim() : "";
        String followerName = firstNonBlank(user.getOrganizationName(), user.getFullName(), followerEmail, "Member");
        String followerRole = normalizeFollowerRole(user.getRole());

        Optional<BrandFollow> existing = followRepository.findByBrandEmailIgnoreCaseAndFollowerEmailIgnoreCase(brandEmail, followerEmail);
        BrandFollow saved;
        if (existing.isPresent()) {
            saved = existing.get();
        } else {
            BrandFollow follow = new BrandFollow();
            follow.setBrandCompanyName(brandCompanyName);
            follow.setBrandEmail(brandEmail.toLowerCase(Locale.ROOT));
            follow.setFollowerName(followerName);
            follow.setFollowerEmail(followerEmail.toLowerCase(Locale.ROOT));
            follow.setFollowerRole(followerRole);
            follow.setFollowedAt(LocalDateTime.now());
            saved = followRepository.save(follow);
            if (userDashboardFlowService != null) {
                userDashboardFlowService.notifyBrandOfFollower(saved.getBrandEmail(), saved.getBrandCompanyName(), user);
            }
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("following", true);
        res.put("brand_company_name", saved.getBrandCompanyName());
        res.put("brand_email", saved.getBrandEmail());
        res.put("follower_name", saved.getFollowerName());
        res.put("follower_email", saved.getFollowerEmail());
        res.put("follower_role", saved.getFollowerRole());
        res.put("followerCount", followRepository.countByBrandEmailIgnoreCase(saved.getBrandEmail()));
        return res;
    }

    @DeleteMapping("/follow")
    @Transactional
    public Map<String, Object> unfollowBrand(
            @RequestParam(value = "brand_email", required = false) String brandEmailParam,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.getCurrentUser(request)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in to unfollow brands."));

        String brandEmail = str(brandEmailParam);
        if (brandEmail.isBlank() && body != null) {
            brandEmail = str(body.get("brand_email"));
        }
        if (brandEmail.isBlank() && body != null && body.get("brand_company_name") != null) {
            brandEmail = resolveBrandEmailByName(str(body.get("brand_company_name")));
        }
        if (brandEmail.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "brand_email is required.");
        }

        String followerEmail = user.getEmail() != null ? user.getEmail().trim() : "";
        followRepository.findByBrandEmailIgnoreCaseAndFollowerEmailIgnoreCase(brandEmail, followerEmail)
                .ifPresent(followRepository::delete);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("following", false);
        res.put("brand_email", brandEmail.toLowerCase(Locale.ROOT));
        res.put("followerCount", followRepository.countByBrandEmailIgnoreCase(brandEmail));
        return res;
    }

    @GetMapping("/following")
    public List<Map<String, Object>> listMyFollowedBrands(HttpServletRequest request) {
        Optional<UserAccount> userOpt = sessionAuthService.getCurrentUser(request);
        if (userOpt.isEmpty() || userOpt.get().getEmail() == null) {
            return List.of();
        }
        String followerEmail = userOpt.get().getEmail().trim();
        return followRepository.findByFollowerEmailIgnoreCaseOrderByFollowedAtDesc(followerEmail).stream()
                .map(f -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("brand_company_name", f.getBrandCompanyName());
                    m.put("brand_email", f.getBrandEmail());
                    m.put("follower_name", f.getFollowerName());
                    m.put("follower_email", f.getFollowerEmail());
                    m.put("follower_role", f.getFollowerRole());
                    m.put("followedAt", f.getFollowedAt() != null ? f.getFollowedAt().toString() : "");
                    return m;
                })
                .toList();
    }

    @GetMapping("/brand-followers")
    public Map<String, Object> getLoggedInBrandFollowers(HttpServletRequest request) {
        UserAccount brandUser = sessionAuthService.requireUser(request, UserRole.BRAND);
        String brandEmail = brandUser.getEmail() != null ? brandUser.getEmail().trim() : "";
        BrandProfile profile = brandProfileRepository.findByAccountEmailIgnoreCase(brandEmail).orElse(null);
        String brandCompanyName = firstNonBlank(
                profile != null ? profile.getBrandName() : null,
                brandUser.getOrganizationName(),
                brandUser.getFullName(),
                "Brand Partner"
        );

        List<BrandFollow> followers = followRepository.findByBrandEmailIgnoreCaseOrderByFollowedAtDesc(brandEmail);
        long usersCount = followers.stream().filter(f -> "USER".equalsIgnoreCase(f.getFollowerRole())).count();
        long professionalsCount = followers.stream().filter(f -> "PROFESSIONAL".equalsIgnoreCase(f.getFollowerRole())).count();
        long eventCompaniesCount = followers.stream().filter(f -> "EVENT_MANAGEMENT".equalsIgnoreCase(f.getFollowerRole())).count();
        long vendorsCount = followers.stream().filter(f -> "VENDOR".equalsIgnoreCase(f.getFollowerRole())).count();

        Map<String, Long> breakdown = new LinkedHashMap<>();
        breakdown.put("Users", usersCount);
        breakdown.put("Professionals", professionalsCount);
        breakdown.put("Event Companies", eventCompaniesCount);
        breakdown.put("Vendors", vendorsCount);

        List<Map<String, Object>> followerRows = followers.stream()
                .map(f -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("follower_name", f.getFollowerName());
                    m.put("follower_email", f.getFollowerEmail());
                    m.put("follower_role", f.getFollowerRole());
                    m.put("followedAt", f.getFollowedAt() != null ? f.getFollowedAt().toString() : "");
                    return m;
                })
                .toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("brand_company_name", brandCompanyName);
        out.put("brand_email", brandEmail.toLowerCase(Locale.ROOT));
        out.put("totalFollowers", followers.size());
        out.put("breakdown", breakdown);
        out.put("followers", followerRows);
        return out;
    }

    @PostMapping("/announce-perk")
    public Map<String, Object> announceFollowerPerk(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        UserAccount brandUser = sessionAuthService.requireUser(request, UserRole.BRAND);
        String brandEmail = brandUser.getEmail() != null ? brandUser.getEmail().trim() : "";
        BrandProfile profile = brandProfileRepository.findByAccountEmailIgnoreCase(brandEmail).orElse(null);
        String brandCompanyName = firstNonBlank(
                profile != null ? profile.getBrandName() : null,
                brandUser.getOrganizationName(),
                brandUser.getFullName(),
                "Brand Partner"
        );

        String title = str(body != null ? body.get("title") : null);
        String promoCode = str(body != null ? body.get("promoCode") : null);
        String message = str(body != null ? body.get("message") : null);
        if (title.isBlank() && message.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please provide a perk title or message.");
        }
        String fullMsg = brandCompanyName + " shared a follower-only perk"
                + (promoCode.isBlank() ? "" : " (Code: " + promoCode + ")")
                + (message.isBlank() ? "" : ": " + message);

        int notified = followerNotificationService.notifyFollowers(
                brandCompanyName,
                brandEmail,
                title.isBlank() ? (brandCompanyName + " — Follower Exclusive Perk") : title,
                fullMsg,
                "BRAND_FOLLOWER_PERK"
        );

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("sent", true);
        out.put("notifiedFollowers", notified);
        out.put("brand_company_name", brandCompanyName);
        return out;
    }

    private String resolveBrandEmailByName(String brandCompanyName) {
        return brandProfileRepository.findAll().stream()
                .filter(b -> b.getBrandName() != null && b.getBrandName().trim().equalsIgnoreCase(brandCompanyName.trim()))
                .map(BrandProfile::getAccountEmail)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse("");
    }

    private String normalizeFollowerRole(UserRole role) {
        if (role == null) return "USER";
        return switch (role) {
            case ACTOR -> "PROFESSIONAL";
            case EVENT_MANAGEMENT -> "EVENT_MANAGEMENT";
            case VENDOR -> "VENDOR";
            case USER -> "USER";
            default -> role.name();
        };
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v).trim();
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v.trim();
        }
        return "";
    }
}
