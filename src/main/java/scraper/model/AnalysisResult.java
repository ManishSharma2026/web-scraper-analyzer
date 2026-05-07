package scraper.model;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Aggregated result produced by the analysis pipeline over all scraped pages.
 */
public record AnalysisResult(
        int                       totalPages,
        int                       totalWords,
        long                      totalFetchMs,
        Map<String, Long>         topWords,          // word → frequency (top-N)
        Map<String, Integer>      linkInDegree,      // url → # of pages linking to it
        Map<String, Double>       tfidfTopTerms,     // term → avg TF-IDF score
        List<String>              hubPages,          // highest in-degree URLs
        List<PageData>            slowestPages,      // top-N by fetch duration
        List<PageData>            errorPages,        // non-2xx
        Map<String, Long>         statusCodeCounts,
        Instant                   analyzedAt
) {
    public double avgFetchMs() {
        return totalPages == 0 ? 0 : (double) totalFetchMs / totalPages;
    }

    public double avgWordsPerPage() {
        return totalPages == 0 ? 0 : (double) totalWords / totalPages;
    }
}
