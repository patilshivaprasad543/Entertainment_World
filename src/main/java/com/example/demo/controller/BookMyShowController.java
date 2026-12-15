package com.example.demo.controller;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/public/bookmyshow")
public class BookMyShowController {

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(6))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static final Pattern BMS_MOVIE_PATH = Pattern.compile(
            "https?://in\\.bookmyshow\\.com/[a-z0-9-]+/movies/[a-z0-9-]+/ET[0-9A-Z]+",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern ET_CODE_PATTERN = Pattern.compile("\\bET[0-9A-Z]{6,}\\b");

    private final ObjectMapper objectMapper;

    public BookMyShowController(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @GetMapping("/check")
    public Map<String, Object> checkMovieAvailability(
            @RequestParam("title") String title,
            @RequestParam(value = "city", required = false, defaultValue = "") String city,
            @RequestParam(value = "explicitUrl", required = false, defaultValue = "") String explicitUrl,
            HttpServletResponse response
    ) {
        if (response != null) {
            response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
            response.setHeader("Pragma", "no-cache");
        }
        String cleanTitle = cleanMovieTitle(title);
        String cleanCity = city == null ? "" : city.trim();
        String directUrl = explicitUrl == null ? "" : explicitUrl.trim();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("movieTitle", cleanTitle);

        if (cleanTitle.isEmpty()) {
            out.put("available", false);
            out.put("status", "NOT_AVAILABLE");
            out.put("message", "Movie title is missing.");
            return out;
        }

        String fallbackSearchUrl = "https://www.google.com/search?q=" + URLEncoder.encode(
                "site:in.bookmyshow.com \"" + cleanTitle + "\"" + (cleanCity.isEmpty() ? "" : " " + cleanCity) + " movie tickets",
                StandardCharsets.UTF_8
        );

        String citySlug = cleanCity.isEmpty() ? "national-capital-region-ncr" : toSlug(cleanCity);

        // Verify explicit BookMyShow URL live instead of blindly trusting it
        if (directUrl.toLowerCase(Locale.ROOT).contains("bookmyshow.com") && directUrl.startsWith("http")) {
            Map<String, Object> verifiedDirect = verifyDirectBookMyShowPage(directUrl, cleanTitle);
            if (verifiedDirect != null) {
                return verifiedDirect;
            }
        }

        try {
            String bmsLookupUrl = "https://in.bookmyshow.com/serv/getData?cmd=QUICKBOOK&type=MT&q="
                    + URLEncoder.encode(cleanTitle, StandardCharsets.UTF_8);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(bmsLookupUrl))
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36")
                    .header("Accept", "application/json, text/plain, */*")
                    .GET()
                    .build();

            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            int code = resp.statusCode();
            String body = resp.body() == null ? "" : resp.body();

            if (code >= 200 && code < 300 && !body.isBlank() && !isBlockedChallenge(body)) {
                String trimmed = body.trim();
                if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
                    MatchResult match = findMovieInQuickbookJson(trimmed, cleanTitle, citySlug);
                    if (match.matched()) {
                        if (match.comingSoon()) {
                            out.put("available", false);
                            out.put("status", "NOT_AVAILABLE");
                            out.put("message", "\"" + cleanTitle + "\" is listed as Coming Soon on BookMyShow — tickets are not released yet.");
                            out.put("bookMyShowUrl", match.resolvedUrl() != null ? match.resolvedUrl() : fallbackSearchUrl);
                            return out;
                        }
                        out.put("available", true);
                        out.put("status", "AVAILABLE");
                        out.put("message", "Movie tickets are released on BookMyShow for \"" + cleanTitle + "\"!");
                        out.put("bookMyShowUrl", match.resolvedUrl() != null ? match.resolvedUrl()
                                : "https://in.bookmyshow.com/explore/movies-" + citySlug);
                        return out;
                    }
                    out.put("available", false);
                    out.put("status", "NOT_AVAILABLE");
                    out.put("message", "Tickets for \"" + cleanTitle + "\" are not released on BookMyShow yet.");
                    out.put("bookMyShowUrl", fallbackSearchUrl);
                    return out;
                }
            }
        } catch (Exception ignored) {
            // Fall through to unverified response when external host blocks or times out
        }

        out.put("available", false);
        out.put("status", "UNVERIFIED");
        out.put("message", "Could not confirm live BookMyShow ticket release automatically for \"" + cleanTitle + "\". Click below to check BookMyShow directly.");
        out.put("bookMyShowUrl", directUrl.toLowerCase(Locale.ROOT).contains("bookmyshow.com") && directUrl.startsWith("http")
                ? directUrl : fallbackSearchUrl);
        return out;
    }

    private Map<String, Object> verifyDirectBookMyShowPage(String directUrl, String cleanTitle) {
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(directUrl))
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0.0.0 Safari/537.36")
                    .header("Accept", "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8")
                    .GET()
                    .build();
            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            int code = resp.statusCode();
            String body = resp.body() == null ? "" : resp.body();
            if (code == 404 || code == 410) {
                return Map.of(
                        "movieTitle", cleanTitle,
                        "available", false,
                        "status", "NOT_AVAILABLE",
                        "message", "Tickets for \"" + cleanTitle + "\" are not released on BookMyShow yet.",
                        "bookMyShowUrl", directUrl
                );
            }
            if (code >= 200 && code < 300 && !body.isBlank() && !isBlockedChallenge(body)) {
                String lower = body.toLowerCase(Locale.ROOT);
                boolean hasBookTickets = lower.contains("book tickets") || lower.contains("buytickets");
                boolean comingSoon = lower.contains("notify me") || lower.contains("coming soon")
                        || lower.contains("no shows available");
                if (comingSoon && !hasBookTickets) {
                    return Map.of(
                            "movieTitle", cleanTitle,
                            "available", false,
                            "status", "NOT_AVAILABLE",
                            "message", "\"" + cleanTitle + "\" is listed as Coming Soon on BookMyShow — tickets are not released yet.",
                            "bookMyShowUrl", directUrl
                    );
                }
                if (hasBookTickets && titleMatchesStrict(cleanTitle, cleanTitle)) {
                    return Map.of(
                            "movieTitle", cleanTitle,
                            "available", true,
                            "status", "AVAILABLE",
                            "message", "Movie tickets are released on BookMyShow for \"" + cleanTitle + "\"!",
                            "bookMyShowUrl", directUrl
                    );
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    public record MatchResult(boolean matched, boolean comingSoon, String resolvedUrl) {}

    public MatchResult findMovieInQuickbookJson(String jsonBody, String targetTitle, String citySlug) {
        try {
            JsonNode root = objectMapper.readTree(jsonBody);
            return walkJsonForMovie(root, targetTitle, citySlug);
        } catch (Exception ignored) {
            return new MatchResult(false, false, null);
        }
    }

    private MatchResult walkJsonForMovie(JsonNode node, String targetTitle, String citySlug) {
        if (node == null || node.isNull()) return new MatchResult(false, false, null);

        if (node.isObject()) {
            String candidateTitle = firstNonBlankText(node, List.of(
                    "EventTitle", "EventGroupTitle", "Title", "title", "EventName", "name", "movieName"
            ));
            if (candidateTitle != null && titleMatchesStrict(candidateTitle, targetTitle)) {
                String typeFlag = firstNonBlankText(node, List.of("EventType", "type", "Category", "category", "EventURL", "url"));
                if (typeFlag != null && typeFlag.toLowerCase(Locale.ROOT).contains("/stream")) {
                    // OTT stream listing is not theatre ticket release
                    return new MatchResult(true, true, extractMovieUrl(node, candidateTitle, citySlug));
                }
                String comingFlag = firstNonBlankText(node, List.of(
                        "EventIsComingSoon", "IsComingSoon", "isComingSoon", "comingSoon", "ComingSoon", "status"
                ));
                boolean isComingSoon = comingFlag != null && (
                        "Y".equalsIgnoreCase(comingFlag)
                                || "TRUE".equalsIgnoreCase(comingFlag)
                                || "COMING_SOON".equalsIgnoreCase(comingFlag)
                                || comingFlag.toLowerCase(Locale.ROOT).contains("coming soon")
                );
                return new MatchResult(true, isComingSoon, extractMovieUrl(node, candidateTitle, citySlug));
            }
            for (JsonNode childVal : node) {
                MatchResult child = walkJsonForMovie(childVal, targetTitle, citySlug);
                if (child.matched()) return child;
            }
        } else if (node.isArray()) {
            for (JsonNode item : node) {
                MatchResult child = walkJsonForMovie(item, targetTitle, citySlug);
                if (child.matched()) return child;
            }
        }
        return new MatchResult(false, false, null);
    }

    private String extractMovieUrl(JsonNode node, String movieTitle, String citySlug) {
        String rawUrl = firstNonBlankText(node, List.of("EventURL", "url", "bookMyShowUrl", "slugUrl"));
        if (rawUrl != null) {
            Matcher full = BMS_MOVIE_PATH.matcher(rawUrl);
            if (full.find()) return full.group();
            if (rawUrl.startsWith("/")) return "https://in.bookmyshow.com" + rawUrl;
            if (rawUrl.startsWith("http")) return rawUrl;
        }
        String code = firstNonBlankText(node, List.of("EventCode", "EventGroupCode", "eventCode", "code"));
        if (code != null && ET_CODE_PATTERN.matcher(code.toUpperCase(Locale.ROOT)).find()) {
            String mSlug = toSlug(movieTitle);
            if (!mSlug.isEmpty()) {
                return "https://in.bookmyshow.com/" + citySlug + "/movies/" + mSlug + "/" + code.toUpperCase(Locale.ROOT);
            }
        }
        return "https://in.bookmyshow.com/explore/movies-" + citySlug;
    }

    public static boolean titleMatchesStrict(String candidate, String target) {
        String nc = normalizeTitleForMatch(candidate);
        String nt = normalizeTitleForMatch(target);
        if (nc.isEmpty() || nt.isEmpty()) return false;
        if (nc.equals(nt)) return true;
        // Allow subtitle matches like "Pushpa 2" matching "Pushpa 2 The Rule", never inside another word
        if (nt.length() >= 3 && (nc.startsWith(nt + " ") || nc.contains(" " + nt + " ") || nc.endsWith(" " + nt))) {
            return true;
        }
        return false;
    }

    private static String normalizeTitleForMatch(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
    }

    private static String firstNonBlankText(JsonNode node, List<String> keys) {
        for (String k : keys) {
            if (node.has(k) && !node.get(k).isNull()) {
                String v = node.get(k).asString("").trim();
                if (!v.isEmpty()) return v;
            }
        }
        return null;
    }

    private static boolean isBlockedChallenge(String body) {
        return body.contains("Attention Required")
                || body.contains("Cloudflare")
                || body.contains("Just a moment...");
    }

    private String cleanMovieTitle(String raw) {
        if (raw == null) return "";
        String cleaned = raw.trim()
                .replaceAll("(?i)\\s*[—–-]\\s*(official\\s*)?(trailer|teaser|promo|poster|first\\s*look|casting\\s*call|release\\s*date).*$", "")
                .trim();
        return cleaned.isEmpty() ? raw.trim() : cleaned;
    }

    private String toSlug(String text) {
        if (text == null) return "";
        return text.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }
}
