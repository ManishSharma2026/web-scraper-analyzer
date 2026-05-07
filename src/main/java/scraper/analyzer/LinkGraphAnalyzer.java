package scraper.analyzer;

import scraper.model.PageData;

import java.util.*;
import java.util.stream.*;

/**
 * Builds a directed link graph from the crawled pages and surfaces
 * high-value structural insights: hub pages, orphan pages, and
 * the full in-degree distribution.
 */
public class LinkGraphAnalyzer implements DataAnalyzer {

    private static final int TOP_HUBS = 10;

    @Override
    public String name() { return "LinkGraph"; }

    @Override
    public Map<String, Object> analyze(List<PageData> pages) {
        Set<String> crawledUrls = pages.stream()
                .map(PageData::url)
                .collect(Collectors.toSet());

        // ── In-degree map ─────────────────────────────────────────────────────
        // Count how many crawled pages link TO each URL
        Map<String, Long> inDegree = pages.stream()
                .flatMap(p -> p.outboundLinks().stream())
                .collect(Collectors.groupingBy(url -> url, Collectors.counting()));

        // ── Hub pages (highest in-degree among crawled set) ───────────────────
        List<String> hubs = inDegree.entrySet().stream()
                .filter(e -> crawledUrls.contains(e.getKey()))
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(TOP_HUBS)
                .map(Map.Entry::getKey)
                .toList();

        // ── Orphan pages (crawled but no other page links to them) ────────────
        List<String> orphans = crawledUrls.stream()
                .filter(url -> !inDegree.containsKey(url))
                .toList();

        // ── External links (pointing outside the crawled set) ─────────────────
        long externalLinkCount = pages.stream()
                .flatMap(p -> p.outboundLinks().stream())
                .filter(url -> !crawledUrls.contains(url))
                .distinct()
                .count();

        // ── Avg outbound links per page ───────────────────────────────────────
        OptionalDouble avgOutbound = pages.stream()
                .mapToInt(p -> p.outboundLinks().size())
                .average();

        // Top-N in-degree (sorted)
        Map<String, Long> topInDegree = inDegree.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(TOP_HUBS)
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));

        return Map.of(
                "hubPages",          hubs,
                "orphanPages",       orphans,
                "topInDegree",       topInDegree,
                "externalLinkCount", externalLinkCount,
                "avgOutboundLinks",  avgOutbound.orElse(0.0),
                "totalEdges",        pages.stream().mapToLong(p -> p.outboundLinks().size()).sum()
        );
    }
}
