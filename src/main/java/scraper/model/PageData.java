package scraper.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Immutable snapshot of everything scraped from a single page.
 * Java 17 record — compact, no boilerplate.
 */
public record PageData(
        String       url,
        String       title,
        String       bodyText,       // visible text stripped of HTML
        List<String> outboundLinks,
        Map<String, String> metaTags,
        int          statusCode,
        long         fetchDurationMs,
        int          depth,
        Instant      fetchedAt
) {
    // Compact constructor for defensive copies
    public PageData {
        outboundLinks = List.copyOf(outboundLinks);
        metaTags      = Map.copyOf(metaTags);
    }

    /** Approximate word count of visible body text. */
    public int wordCount() {
        if (bodyText == null || bodyText.isBlank()) return 0;
        return bodyText.trim().split("\\s+").length;
    }

    /** True if the page was fetched successfully. */
    public boolean isSuccess() { return statusCode >= 200 && statusCode < 300; }

    @Override
    public String toString() {
        return "[%d] %s (%d words, %d links, %dms)"
                .formatted(statusCode, url, wordCount(), outboundLinks.size(), fetchDurationMs);
    }
}
