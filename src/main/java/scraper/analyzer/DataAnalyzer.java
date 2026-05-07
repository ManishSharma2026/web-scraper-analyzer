package scraper.analyzer;

import scraper.model.PageData;

import java.util.List;
import java.util.Map;

/**
 * Strategy interface for pluggable analysis modules.
 *
 * Each analyzer receives the full list of scraped pages and returns
 * a labelled map of results that the {@link AnalysisPipeline} merges.
 *
 * Adding a new analysis = implement this interface + register in the pipeline.
 */
@FunctionalInterface
public interface DataAnalyzer {

    /**
     * Run the analysis and return named results.
     * Values should be JSON-serialisable (primitives, collections, maps).
     */
    Map<String, Object> analyze(List<PageData> pages);

    /** Human-readable name used in logs and output keys. */
    default String name() {
        return getClass().getSimpleName();
    }
}
