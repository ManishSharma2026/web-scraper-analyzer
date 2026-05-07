package scraper.core;

import scraper.config.ScraperConfig;
import scraper.model.PageData;
import scraper.util.AppLogger;

import java.net.URI;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Breadth-first crawler that fans out with {@link CompletableFuture} across
 * a fixed thread pool.  Visited-URL deduplication is done with a
 * {@link ConcurrentHashMap} for lock-free O(1) checks.
 *
 * <p>Crawl terminates when either the page cap or the depth limit is reached,
 * or the frontier is exhausted.</p>
 */
public class WebCrawler {

    private final ScraperConfig       config;
    private final PageFetcher         fetcher;
    private final Set<String>         visited   = ConcurrentHashMap.newKeySet();
    private final AtomicInteger       pageCount = new AtomicInteger(0);
    private final List<PageData>      results   = Collections.synchronizedList(new ArrayList<>());
    private final ExecutorService     pool;

    public WebCrawler(ScraperConfig config) {
        this.config  = config;
        RobotsParser robots = new RobotsParser();
        this.fetcher = new PageFetcher(config, robots);
        this.pool    = Executors.newFixedThreadPool(config.getThreadPoolSize(),
                r -> {
                    Thread t = new Thread(r, "crawler-worker");
                    t.setDaemon(true);
                    return t;
                });
    }

    /**
     * Starts crawling from the seed URL and blocks until done.
     *
     * @return an unmodifiable list of all {@link PageData} collected
     */
    public List<PageData> crawl() {
        AppLogger.info("Starting crawl: " + config.getSeedUrl());
        AppLogger.info(config.toString());

        // BFS queue: (url, depth)
        Queue<Map.Entry<String, Integer>> frontier = new ConcurrentLinkedQueue<>();
        frontier.add(Map.entry(config.getSeedUrl(), 0));

        while (!frontier.isEmpty() && pageCount.get() < config.getMaxPages()) {
            List<CompletableFuture<Void>> wave = new ArrayList<>();

            // Drain the current BFS level into async tasks
            while (!frontier.isEmpty() && pageCount.get() < config.getMaxPages()) {
                var entry = frontier.poll();
                if (entry == null) break;

                String url   = entry.getKey();
                int    depth = entry.getValue();

                if (!visited.add(url)) continue;                // already seen
                if (!isAllowedDomain(url))   continue;         // out of scope
                if (depth > config.getMaxDepth()) continue;    // too deep

                pageCount.incrementAndGet();

                CompletableFuture<Void> task = CompletableFuture
                        .supplyAsync(() -> fetcher.fetch(url, depth), pool)
                        .thenAccept(page -> {
                            results.add(page);
                            // Enqueue child links for next BFS wave
                            if (depth < config.getMaxDepth()) {
                                page.outboundLinks().forEach(link ->
                                        frontier.offer(Map.entry(link, depth + 1)));
                            }
                        })
                        .exceptionally(ex -> {
                            AppLogger.warn("Unhandled error fetching page: " + ex.getMessage());
                            return null;
                        });

                wave.add(task);
            }

            // Wait for the whole BFS wave to finish before processing its children
            CompletableFuture.allOf(wave.toArray(new CompletableFuture[0])).join();
        }

        pool.shutdown();
        AppLogger.info("Crawl complete — " + results.size() + " pages collected.");
        return Collections.unmodifiableList(results);
    }

    // ── Helpers ────────────────────────────────────────────────────────────────

    private boolean isAllowedDomain(String url) {
        Set<String> allowed = config.getAllowedDomains();
        if (allowed.isEmpty()) return true;
        try {
            String host = URI.create(url).getHost();
            return allowed.stream().anyMatch(host::endsWith);
        } catch (Exception e) {
            return false;
        }
    }
}
