package scraper.analyzer;

import scraper.model.PageData;

import java.util.*;
import java.util.stream.*;

/**
 * Surfaces crawl-level performance and health metrics:
 * response time distribution, status code breakdown, and slowest pages.
 */
public class PerformanceAnalyzer implements DataAnalyzer {

    private static final int TOP_SLOW = 5;

    @Override
    public String name() { return "Performance"; }

    @Override
    public Map<String, Object> analyze(List<PageData> pages) {
        if (pages.isEmpty()) return Map.of("error", "no pages");

        LongSummaryStatistics fetchStats = pages.stream()
                .mapToLong(PageData::fetchDurationMs)
                .summaryStatistics();

        // Status code distribution, e.g. {"200": 82, "404": 3}
        Map<String, Long> statusCodes = pages.stream()
                .collect(Collectors.groupingBy(
                        p -> String.valueOf(p.statusCode()),
                        Collectors.counting()
                ));

        // Slowest N pages
        List<Map<String, Object>> slowest = pages.stream()
                .sorted(Comparator.comparingLong(PageData::fetchDurationMs).reversed())
                .limit(TOP_SLOW)
                .map(p -> Map.<String, Object>of(
                        "url", p.url(),
                        "ms",  p.fetchDurationMs(),
                        "status", p.statusCode()))
                .toList();

        // Error pages (non-2xx)
        List<String> errorUrls = pages.stream()
                .filter(p -> !p.isSuccess())
                .map(PageData::url)
                .toList();

        // Depth distribution
        Map<Integer, Long> byDepth = pages.stream()
                .collect(Collectors.groupingBy(PageData::depth, Collectors.counting()));

        return Map.of(
                "totalPages",      (long) pages.size(),
                "successPages",    pages.stream().filter(PageData::isSuccess).count(),
                "errorPages",      (long) errorUrls.size(),
                "errorUrls",       errorUrls,
                "avgFetchMs",      fetchStats.getAverage(),
                "minFetchMs",      fetchStats.getMin(),
                "maxFetchMs",      fetchStats.getMax(),
                "statusCodes",     statusCodes,
                "slowestPages",    slowest,
                "pagesByDepth",    byDepth
        );
    }
}
