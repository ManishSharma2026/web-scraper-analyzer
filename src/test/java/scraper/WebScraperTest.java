package scraper;

import org.junit.jupiter.api.*;
import scraper.analyzer.WordFrequencyAnalyzer;
import scraper.analyzer.LinkGraphAnalyzer;
import scraper.config.ScraperConfig;
import scraper.model.PageData;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class WebScraperTest {

    // ── PageData helpers ───────────────────────────────────────────────────────

    private static PageData page(String url, String body, List<String> links, int status) {
        return new PageData(url, "Title", body, links, Map.of(), status, 100L, 0, Instant.now());
    }

    // ── ScraperConfig builder tests ────────────────────────────────────────────

    @Test
    void configBuilder_defaults() {
        ScraperConfig cfg = ScraperConfig.builder("https://example.com").build();
        assertEquals("https://example.com", cfg.getSeedUrl());
        assertEquals(3,    cfg.getMaxDepth());
        assertEquals(100,  cfg.getMaxPages());
        assertEquals(500L, cfg.getRequestDelayMs());
        assertTrue(cfg.isRespectRobotsTxt());
        assertTrue(cfg.getAllowedDomains().isEmpty());
    }

    @Test
    void configBuilder_overrides() {
        ScraperConfig cfg = ScraperConfig.builder("https://example.com")
                .maxDepth(5).maxPages(200).requestDelayMs(1000)
                .allowedDomains("example.com")
                .build();
        assertEquals(5,    cfg.getMaxDepth());
        assertEquals(200,  cfg.getMaxPages());
        assertEquals(1000, cfg.getRequestDelayMs());
        assertTrue(cfg.getAllowedDomains().contains("example.com"));
    }

    @Test
    void configBuilder_blankSeedThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> ScraperConfig.builder("").build());
    }

    // ── WordFrequencyAnalyzer tests ────────────────────────────────────────────

    @Test
    void wordFrequency_countsCorrectly() {
        var analyzer = new WordFrequencyAnalyzer();
        var pages = List.of(
                page("http://a.com", "java streams functional java", List.of(), 200),
                page("http://b.com", "java concurrency threads",     List.of(), 200)
        );

        @SuppressWarnings("unchecked")
        var topWords = (Map<String, Long>) analyzer.analyze(pages).get("topWords");

        assertNotNull(topWords);
        assertTrue(topWords.containsKey("java"), "Expected 'java' in top words");
        assertEquals(3L, topWords.get("java"), "java appears 3 times across pages");
    }

    @Test
    void wordFrequency_ignoresErrorPages() {
        var analyzer = new WordFrequencyAnalyzer();
        var pages = List.of(
                page("http://ok.com",  "hello world programming", List.of(), 200),
                page("http://err.com", "secret hidden content",   List.of(), 404)
        );

        @SuppressWarnings("unchecked")
        var topWords = (Map<String, Long>) analyzer.analyze(pages).get("topWords");

        assertFalse(topWords.containsKey("secret"), "Error page content should be excluded");
        assertTrue(topWords.containsKey("hello") || topWords.containsKey("programming"));
    }

    @Test
    void wordFrequency_emptyPages() {
        var analyzer = new WordFrequencyAnalyzer();
        var result = analyzer.analyze(List.of());
        assertTrue(result.containsKey("error"));
    }

    // ── LinkGraphAnalyzer tests ────────────────────────────────────────────────

    @Test
    void linkGraph_inDegreeCorrect() {
        var a = page("http://a.com", "", List.of("http://b.com", "http://c.com"), 200);
        var b = page("http://b.com", "", List.of("http://c.com"),                200);
        var c = page("http://c.com", "", List.of(),                              200);

        var analyzer = new LinkGraphAnalyzer();

        @SuppressWarnings("unchecked")
        var inDegree = (Map<String, Long>) analyzer.analyze(List.of(a, b, c)).get("topInDegree");

        // c is linked by both a and b → in-degree 2
        assertEquals(2L, inDegree.get("http://c.com"));
        // b is linked only by a → in-degree 1
        assertEquals(1L, inDegree.get("http://b.com"));
    }

    @Test
    void linkGraph_orphanDetection() {
        var standalone = page("http://alone.com", "", List.of(), 200);
        var linksToIt  = page("http://linker.com", "", List.of(), 200); // doesn't link to alone

        var analyzer = new LinkGraphAnalyzer();

        @SuppressWarnings("unchecked")
        var orphans = (List<String>) analyzer.analyze(List.of(standalone, linksToIt)).get("orphanPages");

        assertTrue(orphans.contains("http://alone.com"));
        assertTrue(orphans.contains("http://linker.com"));
    }

    // ── PageData record tests ──────────────────────────────────────────────────

    @Test
    void pageData_wordCount() {
        var p = page("http://x.com", "one two three four five", List.of(), 200);
        assertEquals(5, p.wordCount());
    }

    @Test
    void pageData_isSuccess() {
        assertTrue(page("u", "", List.of(), 200).isSuccess());
        assertTrue(page("u", "", List.of(), 201).isSuccess());
        assertFalse(page("u", "", List.of(), 404).isSuccess());
        assertFalse(page("u", "", List.of(), 500).isSuccess());
        assertFalse(page("u", "", List.of(),   0).isSuccess());
    }

    @Test
    void pageData_immutableCollections() {
        var p = page("http://x.com", "text", List.of("http://y.com"), 200);
        assertThrows(UnsupportedOperationException.class,
                () -> p.outboundLinks().add("http://z.com"));
        assertThrows(UnsupportedOperationException.class,
                () -> p.metaTags().put("key", "val"));
    }
}
