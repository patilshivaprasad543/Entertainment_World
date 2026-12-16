package com.example.demo.performance;

import com.example.demo.EntertainmentWorldApplication;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VerificationStatus;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.UserSubscriptionRepository;
import com.example.demo.repository.VendorNotificationRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        classes = EntertainmentWorldApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
class PerformanceLoadTest {

    @LocalServerPort
    private int port;

    @Autowired
    private UserAccountRepository userRepo;

    @Autowired
    private UserSubscriptionRepository subscriptionRepo;

    @Autowired
    private VendorNotificationRepository notificationRepo;

    private UserAccount createdLoadUser;

    @AfterEach
    void cleanup() {
        if (createdLoadUser != null && createdLoadUser.getId() != null) {
            userRepo.findById(createdLoadUser.getId()).ifPresent(u -> {
                notificationRepo.deleteAll(notificationRepo.findByRecipientOrderByCreatedAtDesc(u));
                subscriptionRepo.deleteAll(subscriptionRepo.findByUserOrderByIdDesc(u));
                userRepo.delete(u);
            });
            createdLoadUser = null;
        }
    }

    @Test
    void sustainsConcurrentPublicAndAuthenticatedTrafficWithinLatencyBudgets() throws Exception {
        String baseUrl = "http://localhost:" + port;
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        // Warmup JIT, MySQL pool, and Jasper JSP compilation cleanly before steady-state load
        long warmT0 = System.nanoTime();
        HttpResponse<String> warmJsp = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(200, warmJsp.statusCode());
        HttpResponse<String> warm = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/public/platform-status")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(200, warm.statusCode());
        long warmMs = (System.nanoTime() - warmT0) / 1_000_000L;
        System.out.printf("[LOAD-WARMUP] homeJspAndStatus=%dms%n", warmMs);

        // Seed dedicated user for authenticated concurrent dashboard load
        String sfx = UUID.randomUUID().toString().substring(0, 8);
        UserAccount u = new UserAccount("Load Tester", "load-" + sfx + "@example.org", "Secret123!", UserRole.USER);
        u.setVerificationStatus(VerificationStatus.APPROVED);
        u.setEmailVerified(true);
        createdLoadUser = userRepo.save(u);

        HttpResponse<String> loginRes = client.send(
                HttpRequest.newBuilder(URI.create(baseUrl + "/api/auth/users/login"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(
                                "{\"email\":\"" + u.getEmail() + "\",\"password\":\"Secret123!\"}"))
                        .build(),
                HttpResponse.BodyHandlers.ofString()
        );
        assertEquals(200, loginRes.statusCode());
        String sessionCookie = loginRes.headers().allValues("Set-Cookie").stream()
                .filter(c -> c.startsWith("JSESSIONID="))
                .map(c -> c.split(";", 2)[0])
                .findFirst()
                .orElseThrow();

        // Phase A: 120 concurrent public/static/API reads across 20 worker threads
        String[] publicPaths = {
                "/",
                "/pricing.html",
                "/images/ew-logo.png",
                "/js/ew-logo-lightbox.js",
                "/api/subscriptions/plans?role=USER",
                "/api/public/platform-status"
        };
        LoadSummary publicSummary = executeConcurrentRequests(client, baseUrl, publicPaths, null, 20, 120);

        // Phase B: 60 concurrent authenticated dashboard & profile API reads across 10 threads
        String[] authPaths = {
                "/api/users/dashboard/overview",
                "/api/platform/profile",
                "/api/subscriptions/my"
        };
        LoadSummary authSummary = executeConcurrentRequests(client, baseUrl, authPaths, sessionCookie, 10, 60);

        System.out.printf(
                "[LOAD-PUBLIC] total=%d ok=%d errors=%d throughput=%.1f req/s p50=%dms p95=%dms max=%dms heapDelta=%.2fMB%n",
                publicSummary.total, publicSummary.okCount, publicSummary.errorCount,
                publicSummary.rps, publicSummary.p50Ms, publicSummary.p95Ms, publicSummary.maxMs, publicSummary.heapDeltaMb
        );
        System.out.printf(
                "[LOAD-AUTH]   total=%d ok=%d errors=%d throughput=%.1f req/s p50=%dms p95=%dms max=%dms heapDelta=%.2fMB%n",
                authSummary.total, authSummary.okCount, authSummary.errorCount,
                authSummary.rps, authSummary.p50Ms, authSummary.p95Ms, authSummary.maxMs, authSummary.heapDeltaMb
        );

        assertEquals(120, publicSummary.okCount, "All concurrent public requests must return 200 OK");
        assertEquals(0, publicSummary.errorCount, "Zero failures allowed in concurrent public load");
        assertTrue(publicSummary.p95Ms < 2000, "Public p95 latency exceeded 2000ms: " + publicSummary.p95Ms);

        assertEquals(60, authSummary.okCount, "All concurrent authenticated requests must return 200 OK");
        assertEquals(0, authSummary.errorCount, "Zero failures allowed in concurrent authenticated load");
        assertTrue(authSummary.p95Ms < 3000, "Authenticated p95 latency exceeded 3000ms: " + authSummary.p95Ms);
    }

    private LoadSummary executeConcurrentRequests(
            HttpClient client,
            String baseUrl,
            String[] paths,
            String cookie,
            int threads,
            int totalRequests
    ) throws Exception {
        Runtime rt = Runtime.getRuntime();
        long heapBefore = rt.totalMemory() - rt.freeMemory();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Long> latencies = Collections.synchronizedList(new ArrayList<>(totalRequests));
        AtomicInteger ok = new AtomicInteger(0);
        AtomicInteger err = new AtomicInteger(0);

        long startWall = System.nanoTime();
        List<Callable<Void>> tasks = new ArrayList<>(totalRequests);
        for (int i = 0; i < totalRequests; i++) {
            final String path = paths[i % paths.length];
            tasks.add(() -> {
                long t0 = System.nanoTime();
                try {
                    HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(baseUrl + path))
                            .timeout(Duration.ofSeconds(10))
                            .GET();
                    if (cookie != null) req.header("Cookie", cookie);
                    HttpResponse<byte[]> res = client.send(req.build(), HttpResponse.BodyHandlers.ofByteArray());
                    long ms = (System.nanoTime() - t0) / 1_000_000L;
                    latencies.add(ms);
                    if (res.statusCode() == 200) ok.incrementAndGet();
                    else err.incrementAndGet();
                } catch (Exception ex) {
                    long ms = (System.nanoTime() - t0) / 1_000_000L;
                    latencies.add(ms);
                    err.incrementAndGet();
                }
                return null;
            });
        }
        List<Future<Void>> futures = pool.invokeAll(tasks);
        for (Future<Void> f : futures) f.get();
        pool.shutdown();

        long wallMs = Math.max(1L, (System.nanoTime() - startWall) / 1_000_000L);
        long heapAfter = rt.totalMemory() - rt.freeMemory();
        List<Long> sorted = new ArrayList<>(latencies);
        Collections.sort(sorted);

        long p50 = sorted.get((int) Math.floor(0.50 * (sorted.size() - 1)));
        long p95 = sorted.get((int) Math.floor(0.95 * (sorted.size() - 1)));
        long max = sorted.get(sorted.size() - 1);
        double rps = (totalRequests * 1000.0) / wallMs;
        double heapDeltaMb = (heapAfter - heapBefore) / (1024.0 * 1024.0);
        return new LoadSummary(totalRequests, ok.get(), err.get(), rps, p50, p95, max, heapDeltaMb);
    }

    private record LoadSummary(
            int total, int okCount, int errorCount, double rps,
            long p50Ms, long p95Ms, long maxMs, double heapDeltaMb
    ) {}
}
