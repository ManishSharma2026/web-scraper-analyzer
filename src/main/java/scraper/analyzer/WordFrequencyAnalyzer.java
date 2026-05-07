package scraper.analyzer;

import scraper.model.PageData;

import java.util.*;
import java.util.function.Function;
import java.util.stream.*;

/**
 * Computes word frequency and TF-IDF scores across all crawled pages.
 *
 * <p>Demonstrates heavy use of Java Streams, Collectors, and functional
 * composition — no explicit loops anywhere in the core logic.</p>
 */
public class WordFrequencyAnalyzer implements DataAnalyzer {

    private static final int TOP_N = 25;
    private static final Set<String> STOP_WORDS = Set.of(
            "the","a","an","and","or","but","in","on","at","to","for","of",
            "with","by","from","is","are","was","were","be","been","been",
            "have","has","had","do","does","did","will","would","could","should",
            "may","might","shall","this","that","these","those","it","its",
            "not","no","so","as","if","than","then","when","where","who","which"
    );

    @Override
    public String name() { return "WordFrequency"; }

    @Override
    public Map<String, Object> analyze(List<PageData> pages) {
        List<PageData> successful = pages.stream()
                .filter(PageData::isSuccess)
                .toList();

        if (successful.isEmpty()) return Map.of("error", "no successful pages");

        // ── Global word frequency ──────────────────────────────────────────────
        Map<String, Long> globalFreq = successful.stream()
                .flatMap(p -> tokenize(p.bodyText()))
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        Map<String, Long> topWords = globalFreq.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(TOP_N)
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));

        // ── TF-IDF ────────────────────────────────────────────────────────────
        int N = successful.size();

        // document frequency: how many pages contain each term?
        Map<String, Long> docFreq = successful.stream()
                .flatMap(p -> tokenize(p.bodyText()).distinct())
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

        // average TF-IDF per term across all pages
        Map<String, Double> avgTfIdf = globalFreq.keySet().stream()
                .filter(term -> docFreq.getOrDefault(term, 0L) > 0)
                .collect(Collectors.toMap(
                        Function.identity(),
                        term -> {
                            double df  = docFreq.get(term);
                            double idf = Math.log((double) N / df + 1);
                            double tf  = (double) globalFreq.get(term) / globalFreq.values()
                                    .stream().mapToLong(Long::longValue).sum();
                            return tf * idf;
                        }
                ));

        Map<String, Double> topTfIdf = avgTfIdf.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(TOP_N)
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        Map.Entry::getValue,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));

        // ── Per-page word counts ──────────────────────────────────────────────
        Map<String, Integer> wordCounts = successful.stream()
                .collect(Collectors.toMap(
                        PageData::url,
                        PageData::wordCount,
                        (a, b) -> a,
                        LinkedHashMap::new
                ));

        return Map.of(
                "topWords",     topWords,
                "topTfIdf",     topTfIdf,
                "totalTokens",  globalFreq.values().stream().mapToLong(Long::longValue).sum(),
                "uniqueTokens", (long) globalFreq.size(),
                "wordCountByPage", wordCounts
        );
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    /** Tokenize text to lowercase alpha-only words, filtering stop words. */
    private Stream<String> tokenize(String text) {
        if (text == null || text.isBlank()) return Stream.empty();
        return Arrays.stream(text.toLowerCase().split("[^a-z]+"))
                .filter(w -> w.length() > 2)
                .filter(w -> !STOP_WORDS.contains(w));
    }
}
