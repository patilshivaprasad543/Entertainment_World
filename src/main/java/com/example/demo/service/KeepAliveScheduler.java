package com.example.demo.service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class KeepAliveScheduler {

	private static final Logger log = LoggerFactory.getLogger(KeepAliveScheduler.class);

	private final HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(10))
			.build();

	@Value("${app.keepalive.url:${RENDER_EXTERNAL_URL:}}")
	private String externalBaseUrl;

	@Value("${app.keepalive.enabled:true}")
	private boolean enabled;

	@Scheduled(
			fixedDelayString = "${app.keepalive.interval-ms:840000}",
			initialDelayString = "${app.keepalive.initial-delay-ms:120000}"
	)
	public void pingHealth() {
		if (!enabled || externalBaseUrl == null || externalBaseUrl.isBlank()) {
			return;
		}
		String normalized = externalBaseUrl.endsWith("/")
				? externalBaseUrl.substring(0, externalBaseUrl.length() - 1)
				: externalBaseUrl;
		String targetUrl = normalized.endsWith("/health") ? normalized : normalized + "/health";
		try {
			HttpRequest request = HttpRequest.newBuilder()
					.uri(URI.create(targetUrl))
					.timeout(Duration.ofSeconds(15))
					.GET()
					.build();
			HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
			log.debug("Keep-alive ping to {} returned status {}", targetUrl, response.statusCode());
		} catch (Exception ex) {
			log.warn("Keep-alive ping to {} failed: {}", targetUrl, ex.getMessage());
		}
	}
}
