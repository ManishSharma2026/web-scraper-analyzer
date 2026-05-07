package scraper.core;

import scraper.util.AppLogger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URL;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fetches and caches robots.txt for each host, then answers
 * "is this URL crawlable by our user-agent?" queries.
 *
 * Thread-safe: one instance is shared across all crawler threads.
 */
public class RobotsParser {

    private static final String USER_AGENT = "PortfolioBot/1.0";
    private static final int    FETCH_TIMEOUT_MS = 5_000;

    // host → list of disallowed path prefixes (for our agent or *)
    private final Map<String, List<String>> disallowCache = new ConcurrentHashMap<>();

    /**
     * Returns true if the given URL is allowed to be crawled.
     * On any fetch error the URL is conservatively allowed (fail-open).
     */
    public boolean isAllowed(String url) {
        try {
            URI uri  = URI.create(url);
            String host = uri.getScheme() + "://" + uri.getHost();
            List<String> disallowed = disallowCache.computeIfAbsent(host, this::fetchDisallowed);
            String path = uri.getPath();
            return disallowed.stream().noneMatch(prefix -> path.startsWith(prefix));
        } catch (Exception e) {
            AppLogger.warn("robots.txt check failed for " + url + " — allowing: " + e.getMessage());
            return true;
        }
    }

    // ── Private helpers ────────────────────────────────────────────────────────

    private List<String> fetchDisallowed(String host) {
        List<String> disallowed = new ArrayList<>();
        try {
            URL robotsUrl = URI.create(host + "/robots.txt").toURL();
            var conn = robotsUrl.openConnection();
            conn.setConnectTimeout(FETCH_TIMEOUT_MS);
            conn.setReadTimeout(FETCH_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", USER_AGENT);

            boolean inOurSection = false;

            try (var reader = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.startsWith("#") || line.isEmpty()) continue;

                    if (line.toLowerCase().startsWith("user-agent:")) {
                        String agent = line.substring("user-agent:".length()).trim();
                        inOurSection = agent.equals("*") || agent.equalsIgnoreCase("PortfolioBot");
                    } else if (inOurSection && line.toLowerCase().startsWith("disallow:")) {
                        String path = line.substring("disallow:".length()).trim();
                        if (!path.isEmpty()) disallowed.add(path);
                    }
                }
            }
            AppLogger.info("Fetched robots.txt for " + host + " — " + disallowed.size() + " rules");
        } catch (IOException e) {
            AppLogger.warn("No robots.txt found at " + host);
        }
        return Collections.unmodifiableList(disallowed);
    }
}
