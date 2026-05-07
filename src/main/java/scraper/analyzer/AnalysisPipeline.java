package scraper.analyzer;

import scraper.model.PageData;
import scraper.util.AppLogger;

import java.util.*;

/**
 * Composite runner that executes every registered {@link DataAnalyzer} in
 * sequence and merges their result maps into one unified report.
 *
 * Extend the pipeline simply by adding more analyzers in {@link #defaultPipeline()}.
 */
public class AnalysisPipeline {

    private final List<DataAnalyzer> analyzers;

    public AnalysisPipeline(List<DataAnalyzer> analyzers) {
        this.analyzers = List.copyOf(analyzers);
    }

    /** Factory for the standard three-analyzer pipeline. */
    public static AnalysisPipeline defaultPipeline() {
        return new AnalysisPipeline(List.of(
                new WordFrequencyAnalyzer(),
                new LinkGraphAnalyzer(),
                new PerformanceAnalyzer()
        ));
    }

    /**
     * Run all analyzers and return a merged result map.
     * Each analyzer's results are nested under its {@link DataAnalyzer#name()}.
     */
    public Map<String, Object> run(List<PageData> pages) {
        Map<String, Object> merged = new LinkedHashMap<>();
        merged.put("totalPagesCrawled", pages.size());
        merged.put("analyzedAt", java.time.Instant.now().toString());

        for (DataAnalyzer analyzer : analyzers) {
            AppLogger.info("Running analyzer: " + analyzer.name());
            try {
                Map<String, Object> result = analyzer.analyze(pages);
                merged.put(analyzer.name(), result);
            } catch (Exception e) {
                AppLogger.warn("Analyzer " + analyzer.name() + " failed: " + e.getMessage());
                merged.put(analyzer.name(), Map.of("error", e.getMessage()));
            }
        }
        return Collections.unmodifiableMap(merged);
    }
}
