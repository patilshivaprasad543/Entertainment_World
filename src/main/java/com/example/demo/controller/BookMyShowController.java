package com.example.demo.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/public/bookmyshow")
public class BookMyShowController {

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static final Pattern BMS_MOVIE_PATH = Pattern.compile(
            "https?://in\\.bookmyshow\\.com/[a-z0-9-]+/movies/[a-z0-9-]+/ET[0-9A-Z]+",
            Pattern.CASE_INSENSITIVE
    );

    @GetMapping("/check")
    public Map<String, Object> checkMovieAvailability(
            @RequestParam("title") String title,
            @RequestParam(value = "city", required = false, defaultValue = "") String city,
            @RequestParam(value = "explicitUrl", required = false, defaultValue = "") String explicitUrl
    ) {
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

        if (directUrl.toLowerCase(Locale.ROOT).contains("bookmyshow.com") && directUrl.startsWith("http")) {
            out.put("available", true);
            out.put("status", "AVAILABLE");
            out.put("message", "Movie tickets are available on BookMyShow for \"" + cleanTitle + "\"!");
            out.put("bookMyShowUrl", directUrl);
            return out;
        }

        String fallbackSearchUrl = "https://www.google.com/search?q=" + URLEncoder.encode(
                "site:in.bookmyshow.com \"" + cleanTitle + "\"" + (cleanCity.isEmpty() ? "" : " " + cleanCity) + " movie tickets",
                StandardCharsets.UTF_8
        );

        try {
            String slug = toSlug(cleanTitle);
            String citySlug = cleanCity.isEmpty() ? "national-capital-region-ncr" : toSlug(cleanCity);
            String bmsLookupUrl = "https://in.bookmyshow.com/serv/getData?cmd=QUICKBOOK&type=MT&q="
                    + URLEncoder.encode(cleanTitle, StandardCharsets.UTF_8);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(bmsLookupUrl))
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36")
                    .header("Accept", "application/json, text/plain, */*")
                    .GET()
                    .build();

            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            int code = resp.statusCode();
            String body = resp.body() == null ? "" : resp.body();

            if (code >= 200 && code < 300 && !body.isBlank() && !body.contains("Attention Required") && !body.contains("Cloudflare")) {
                String lowerBody = body.toLowerCase(Locale.ROOT);
                String lowerTitle = cleanTitle.toLowerCase(Locale.ROOT);
                boolean matched = lowerBody.contains(lowerTitle) || (!slug.isEmpty() && lowerBody.contains(slug));
                if (matched) {
                    Matcher m = BMS_MOVIE_PATH.matcher(body);
                    String resolvedUrl = m.find()
                            ? m.group()
                            : "https://in.bookmyshow.com/explore/movies-" + citySlug;
                    out.put("available", true);
                    out.put("status", "AVAILABLE");
                    out.put("message", "Movie tickets are available on BookMyShow for \"" + cleanTitle + "\"!");
                    out.put("bookMyShowUrl", resolvedUrl);
                    return out;
                } else {
                    out.put("available", false);
                    out.put("status", "NOT_AVAILABLE");
                    out.put("message", "\"" + cleanTitle + "\" is not available in BookMyShow right now.");
                    out.put("bookMyShowUrl", fallbackSearchUrl);
                    return out;
                }
            }
        } catch (Exception ignored) {
            // Fall through to unverified response when external host blocks or times out
        }

        out.put("available", false);
        out.put("status", "UNVERIFIED");
        out.put("message", "Could not confirm BookMyShow ticket status automatically for \"" + cleanTitle + "\". Click below to check BookMyShow directly.");
        out.put("bookMyShowUrl", fallbackSearchUrl);
        return out;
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
