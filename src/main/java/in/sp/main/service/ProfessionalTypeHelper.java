package in.sp.main.service;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.UserAccountRepository;
import in.sp.main.entity.ArtistProfile;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Resolves and filters professional account type (ACTOR vs INFLUENCER) and
 * specialized actor role types (Fresh Face, Senior Artist, Model, Villain, Comedian, Supporting, etc.)
 * uniformly across Casting Dashboard endpoints.
 */
@Component
public class ProfessionalTypeHelper {

    private static final Map<String, List<String>> ACTOR_TYPE_SYNONYMS = Map.ofEntries(
            Map.entry("FRESH_FACE", List.of("fresh", "fresher", "newcomer", "debut", "0-1", "0\u20131", "beginner")),
            Map.entry("SENIOR_ARTIST", List.of("senior", "veteran", "experienced", "expert", "5+", "10+")),
            Map.entry("LEAD_ACTOR", List.of("lead actor", "lead", "hero", "protagonist", "main lead")),
            Map.entry("LEAD_ACTRESS", List.of("lead actress", "actress", "heroine", "female lead")),
            Map.entry("MODEL", List.of("model", "fashion", "runway", "commercial model", "print model")),
            Map.entry("VILLAIN", List.of("villain", "antagonist", "negative role", "negative")),
            Map.entry("COMEDIAN", List.of("comedian", "comedy", "comic", "stand-up", "standup", "humor", "humour")),
            Map.entry("SUPPORTING_ACTOR", List.of("side actor", "side", "supporting", "co-actor", "second lead")),
            Map.entry("CHARACTER_ARTIST", List.of("character artist", "character", "elder", "parent", "mentor")),
            Map.entry("CHILD_ARTIST", List.of("child artist", "child", "kid", "teen", "young artist")),
            Map.entry("ACTION_ARTIST", List.of("action", "stunt", "martial", "fight")),
            Map.entry("ROMANTIC_ACTOR", List.of("romantic", "romance", "drama")),
            Map.entry("THEATRE_ARTIST", List.of("theatre", "theater", "stage")),
            Map.entry("CAMEO_ARTIST", List.of("cameo", "guest", "special appearance")),
            Map.entry("JUNIOR_ARTIST", List.of("junior artist", "junior", "background", "extra", "crowd")),
            Map.entry("VOICE_ARTIST", List.of("voice", "dubbing", "voice-over", "narrator")),
            Map.entry("DANCER", List.of("dancer", "dance", "choreograph"))
    );

    private final UserAccountRepository userAccountRepo;

    public ProfessionalTypeHelper(UserAccountRepository userAccountRepo) {
        this.userAccountRepo = userAccountRepo;
    }

    public Map<String, UserRole> loadRoleByEmail() {
        Map<String, UserRole> roleByEmail = new LinkedHashMap<>();
        for (UserAccount u : userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.ACTOR, UserRole.INFLUENCER))) {
            if (u.getEmail() != null && !u.getEmail().isBlank()) {
                roleByEmail.putIfAbsent(u.getEmail().trim().toLowerCase(Locale.ROOT), u.getRole());
            }
        }
        return roleByEmail;
    }

    public String resolveType(ArtistProfile a, Map<String, UserRole> roleByEmail) {
        if (a == null) return "ACTOR";
        String email = a.getEmail() != null ? a.getEmail().trim().toLowerCase(Locale.ROOT) : "";
        UserRole role = email.isEmpty() || roleByEmail == null ? null : roleByEmail.get(email);
        if (role == UserRole.INFLUENCER) {
            return "INFLUENCER";
        }
        String cat = a.getCategory() != null ? a.getCategory().toLowerCase(Locale.ROOT) : "";
        String sec = a.getSecondaryRoles() != null ? a.getSecondaryRoles().toLowerCase(Locale.ROOT) : "";
        if (cat.contains("influencer") || sec.contains("influencer")) {
            return "INFLUENCER";
        }
        return "ACTOR";
    }

    public boolean matchesFilter(ArtistProfile a, Map<String, UserRole> roleByEmail, String filterType) {
        if (filterType == null || filterType.isBlank() || "ALL".equalsIgnoreCase(filterType.trim())) {
            return true;
        }
        if (a == null) {
            return false;
        }
        String target = filterType.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        if ("INFLUENCERS".equals(target)) target = "INFLUENCER";
        if ("ACTORS".equals(target)) target = "ACTOR";
        if ("ACTOR".equals(target) || "INFLUENCER".equals(target)) {
            return target.equals(resolveType(a, roleByEmail));
        }

        // Specialized actor types apply to Actor profiles (or explicitly matching roles)
        String resolved = resolveType(a, roleByEmail);
        if (!"ACTOR".equals(resolved) && !"MODEL".equals(target) && !"DANCER".equals(target)) {
            return false;
        }

        String haystack = buildSearchableText(a);
        List<String> keywords = ACTOR_TYPE_SYNONYMS.get(target);
        if (keywords == null) {
            String normalized = filterType.trim().toLowerCase(Locale.ROOT);
            return haystack.contains(normalized);
        }

        if ("SENIOR_ARTIST".equals(target) && a.getAge() >= 40 && "ACTOR".equals(resolved)) {
            return true;
        }
        if ("CHILD_ARTIST".equals(target) && a.getAge() > 0 && a.getAge() <= 15 && "ACTOR".equals(resolved)) {
            return true;
        }
        if ("LEAD_ACTRESS".equals(target) && a.getGender() != null
                && a.getGender().equalsIgnoreCase("Female") && haystack.contains("lead")) {
            return true;
        }
        return keywords.stream().anyMatch(haystack::contains);
    }

    private static String buildSearchableText(ArtistProfile a) {
        return String.join(" ",
                safeLower(a.getCategory()),
                safeLower(a.getSecondaryRoles()),
                safeLower(a.getExpertise()),
                safeLower(a.getSkills()),
                safeLower(a.getKeywords()),
                safeLower(a.getBio())
        );
    }

    private static String safeLower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }
}
