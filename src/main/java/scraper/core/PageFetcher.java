package scraper.core;

import org.jsoup.Connection;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import scraper.config.ScraperConfig;
import scraper.model.PageData;
import scraper.util.AppLogger;

import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.util.stream.Collectors;

/**
 * Fetches a single URL, parses it with jsoup, and returns a {@link PageData}.
 *
 * <p>Rate limiting is enforced via a {@link Semaphore} — all threads share
 * one permit at a time, then sleep for {@code requestDelayMs} before
 * releasing, giving a global request-per-second cap.</p>
 */
public class PageFetcher {

    private static final String USER_AGENT =
            "Mozilla/5.0 (compatible; PortfolioBot/1.0)";
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    private static final int READ_TIMEOUT_MS    = 10_000;

    private final ScraperConfig config;
    private final Semaphore     rateLimiter;    // 1 permit = 1 request at a time
    private final RobotsParser  robotsParser;

    public PageFetcher(ScraperConfig config, RobotsParser robotsParser) {
        this.config       = config;
        this.robotsParser = robotsParser;
        this.rateLimiter  = new Semaphore(1, true); // fair
    }

    /**
     * Fetch {@code url} at the given crawl {@code depth}.
     * Retries up to {@link ScraperConfig#getMaxRetriesPerPage()} times on IO error.
     *
     * @return a populated {@link PageData}, or an error stub on repeated failure
     */
    public PageData fetch(String url, int depth) {
        if (config.isRespectRobotsTxt() && !robotsParser.isAllowed(url)) {
            AppLogger.info("robots.txt disallows: " + url);
            return errorStub(url, depth, 403, 0);
        }

        int attempts = 0;
        while (attempts <= config.getMaxRetriesPerPage()) {
            try {
                return doFetch(url, depth);
            } catch (IOException e) {
                attempts++;
                AppLogger.warn("Fetch failed (%d/%d) for %s: %s"
                        .formatted(attempts, config.getMaxRetriesPerPage(), url, e.getMessage()));
                if (attempts <= config.getMaxRetriesPerPage()) sleep(500L * attempts);
            }
        }
        return errorStub(url, depth, 0, 0);
    }

    // ── Private ────────────────────────────────────────────────────────────────

    private PageData doFetch(String url, int depth) throws IOException {
        rateLimiter.acquireUninterruptibly();
        long start = System.currentTimeMillis();
        try {
            Connection.Response response = Jsoup.connect(url)
                    .userAgent(USER_AGENT)
                    .timeout(CONNECT_TIMEOUT_MS)
                    .maxBodySize(2 * 1024 * 1024) // 2 MB cap
                    .ignoreHttpErrors(true)
                    .execute();

            Document doc    = response.parse();
            long duration   = System.currentTimeMillis() - start;
            int  statusCode = response.statusCode();

            List<String> links = doc.select("a[href]").stream()
                    .map(a -> a.absUrl("href"))
                    .filter(href -> !href.isBlank())
                    .filter(href -> href.startsWith("http"))
                    .distinct()
                    .collect(Collectors.toList());

            Map<String, String> metas = doc.select("meta[name][content]").stream()
                    .collect(Collectors.toMap(
                            el -> el.attr("name").toLowerCase(),
                            el -> el.attr("content"),
                            (a, b) -> a   // keep first on collision
                    ));

            AppLogger.info("[%d] %s  (%dms)".formatted(statusCode, url, duration));

            return new PageData(
                    url,
                    doc.title(),
                    doc.body() != null ? doc.body().text() : "",
                    links,
                    metas,
                    statusCode,
                    duration,
                    depth,
                    Instant.now()
            );
        } finally {
            sleep(config.getRequestDelayMs());
            rateLimiter.release();
        }
    }

    private static PageData errorStub(String url, int depth, int code, long ms) {
        return new PageData(url, "", "", List.of(), Map.of(), code, ms, depth, Instant.now());
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
